# Event-to-Notification Routing Matrix

## Purpose

This artifact defines how approved v1 domain events should route notifications and alerts in the encounter-centered modular monolith.

It is aligned to:

- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)
- [event-catalog-with-payload-schemas.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-catalog-with-payload-schemas.md)
- [java-event-class-map-by-module.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/java-event-class-map-by-module.md)
- [event-to-task-generation-policy-spec.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-to-task-generation-policy-spec.md)

It is intended to feed:

- `NotificationRoutingPolicy`
- notification template keys and channel policy
- Spring event listeners that derive notification routes from domain events
- in-app inbox, banner, and alert behavior
- delivery dedupe and acknowledgment rules

## 1. Routing Stance

1. Not every domain event should produce a user-facing notification.
2. Only actionable, safety-critical, escalation, security, or operational-status events should fan out into alerts.
3. Routine workflow transitions should update read models, dashboards, or inbox state without creating noisy notifications.
4. Notification routing is derived from committed domain events only.
5. In-app delivery is the default channel. Email, ops alerting, and SMS are escalation channels, not the primary delivery mechanism.
6. Optional SMS is reserved for patient-critical emergency cases only.
7. Notification routing must remain portable across the pilot stack, so channel selection should be abstracted behind interfaces rather than tied to Cloudflare, Fly.io, or Supabase services.

## 2. Channel Taxonomy

Recommended v1 channels:

- `IN_APP_INBOX`
  Actionable inbox item that remains visible until read or resolved.

- `IN_APP_TOAST`
  Short-lived foreground signal for the current session.

- `IN_APP_BANNER`
  Persistent global banner for system-wide operational state such as degraded mode.

- `EMAIL`
  Out-of-band delivery for supervisor, admin, compliance, and escalation cases.

- `SMS_OPTIONAL`
  Optional emergency escalation channel for critical abnormal results or equivalent patient-critical events.

- `OPS_ALERT`
  Operational pager or incident channel for admin, ops, and DevOps/operator.

- `AUDIT_QUEUE`
  Review queue intake for compliance and audit workflows.

## 3. Recipient Resolution Rules

Use relationship- and role-based selectors instead of hard-coded users:

- current responsible doctor
- current responsible nurse
- assigned nurse
- assigned pharmacist
- assigned lab technician
- receiving user or receiving role queue
- requesting user
- supervising doctor
- department supervisor
- required approver role
- current task owner
- escalated target role
- admin
- compliance reviewer
- DevOps/operator
- ops lead
- all active clinical users

General rules:

1. If an event has a direct user target such as `targetUserId` or `assignedUserId`, route to that user first.
2. If a direct user is absent, route to the role queue and add supervisor visibility where the baseline requires escalation.
3. When a task is generated from an event, the notification should reference the task if it already exists by the time routing runs.
4. If multiple channels are defined, `IN_APP_INBOX` is the canonical action surface and the other channels are reinforcement.

## 4. Routing Matrix

## 4.1 Clinical and Safety Workflow Events

| Event | Primary recipients | Secondary recipients | Channels | Urgency | Acknowledgment | Dedupe / Coalescing |
|---|---|---|---|---|---|---|
| `HandoffPending` | receiving user or `targetRole` queue | requesting user as confirmation only | `IN_APP_INBOX`, `IN_APP_TOAST` | `HIGH` | no | dedupe by `handoffId + recipient + channel`; collapse repeated reminders into the same inbox thread |
| `HandoffAcknowledgmentMissing` | receiving user or role queue, department supervisor | requesting user | `IN_APP_INBOX`, `EMAIL` | `CRITICAL` | yes | dedupe by `handoffId + escalationLevel + recipient`; one open timeout alert per escalation level |
| `HandoffAccepted` | requesting user, prior responsible clinician | none | `IN_APP_INBOX` | `MEDIUM` | no | dedupe by `handoffId + eventType + recipient`; complete or archive prior handoff timeout alerts |
| `DischargeBlocked` | current responsible doctor | assigned nurse, pharmacist or lab queue when blocker domain matches | `IN_APP_INBOX`, `IN_APP_TOAST` | `HIGH` | yes for forced override or supervisor-escalated cases | dedupe by `encounterId + encounterVersion + gateIdsHash + recipient`; coalesce blocker details into one encounter-level alert |
| `DischargeBlockCleared` | current responsible doctor | assigned nurse if previously blocked workflow is restored | `IN_APP_INBOX` | `MEDIUM` | no | dedupe by `encounterId + clearedGateIdsHash + recipient`; close the matching block alert when possible |
| `EncounterReopenRequested` | approving doctor, supervisor, or admin according to workflow | none | `IN_APP_INBOX`, `EMAIL` | `HIGH` | yes | dedupe by `encounterId + targetState + requestedAt + recipientRole` |
| `EncounterReopened` | current responsible doctor and nurse | relevant order or task owners if scoped | `IN_APP_INBOX`, `IN_APP_TOAST` | `HIGH` | no | dedupe by `encounterId + encounterVersion + recipient` |
| `CriticalOrderCreated` | assigned fulfillment user or role queue | responsible doctor for visibility in emergency cases | `IN_APP_INBOX`, `IN_APP_TOAST` | `HIGH` or `CRITICAL` from order criticality | no | dedupe by `orderId + orderVersion + recipient`; if a task exists, point to the task rather than sending a separate duplicate card |
| `AbnormalLabResultReceived` | current responsible doctor | assigned nurse, supervising doctor when emergency-critical | `IN_APP_INBOX`, `IN_APP_TOAST`, `SMS_OPTIONAL` | `CRITICAL` | yes | dedupe by `orderId + resultReference + abnormalClass + recipient`; optional SMS only once per result |
| `MedicationConflictDetected` | current responsible doctor, assigned pharmacist | assigned nurse | `IN_APP_INBOX`, `IN_APP_TOAST` | severity-driven, minimum `HIGH` | yes | dedupe by `conflictId + recipient`; repeated evaluation updates should refresh the same alert |
| `AllergyConflictDetected` | current responsible doctor, assigned pharmacist | assigned nurse | `IN_APP_INBOX`, `IN_APP_TOAST` | severity-driven, minimum `HIGH` | yes | dedupe by `conflictId + recipient` |
| `OrderConflictDetected` | current responsible doctor | order-owning fulfillment queue | `IN_APP_INBOX`, `IN_APP_TOAST` | severity-driven, minimum `HIGH` | yes when blocker remains open | dedupe by `conflictId + recipient` |
| `OverrideRequested` | each required approver role or targeted approver user | department supervisor when request is overdue or dual-approval sensitive | `IN_APP_INBOX`, `EMAIL` | `CRITICAL` | yes | dedupe by `overrideRequestId + requiredRole + recipient`; one actionable approval alert per approver lane |
| `OverrideGranted` | original requester, blocked workflow owner | none | `IN_APP_INBOX`, `IN_APP_TOAST` | `HIGH` | no | dedupe by `overrideRequestId + recipient`; complete open approval alerts |
| `OverrideDenied` | original requester, blocked workflow owner | department supervisor if denial leaves a safety-critical workflow blocked | `IN_APP_INBOX`, `EMAIL` | `HIGH` | no | dedupe by `overrideRequestId + recipient`; complete open approval alerts |

## 4.2 Operational and Security Events

| Event | Primary recipients | Secondary recipients | Channels | Urgency | Acknowledgment | Dedupe / Coalescing |
|---|---|---|---|---|---|---|
| `BreakGlassAccessUsed` | admin, compliance reviewer | security reviewer when local policy requires it | `EMAIL`, `AUDIT_QUEUE` | `CRITICAL` | yes in review workflow | dedupe by `eventId` for email and `breakGlassSessionId` for review queue intake |
| `DegradedModeEntered` | all active clinical users, admin, DevOps/operator | ops lead | `IN_APP_BANNER`, `OPS_ALERT`, `EMAIL` | `CRITICAL` | no for banner audience, yes for ops owner | dedupe by `degradedSessionId + channel`; keep one global banner per active degraded session |
| `DegradedModeCleared` | admin, DevOps/operator, ops lead | active clinical users through banner change only | `IN_APP_BANNER`, `EMAIL` | `HIGH` | yes for ops owner clearance workflow, no for general banner audience | dedupe by `degradedSessionId + eventType + recipient`; replace degraded banner rather than stacking |
| `ReconciliationRequired` | admin or ops owner queue | affected encounter, order, or task owners as watchers when scoped | `IN_APP_INBOX`, `EMAIL`, `OPS_ALERT` | `CRITICAL` | yes | dedupe by `reconciliationJobId + recipient`; route one primary alert to the owner queue and watcher-only routes for scoped owners |
| `UnresolvedReconciliationGapDetected` | ops lead, admin, affected module owner | audit review visibility | `IN_APP_INBOX`, `EMAIL`, `OPS_ALERT` | severity-driven, minimum `HIGH` | yes | dedupe by `reconciliationJobId + gapCode + recipient`; repeated detections refresh the same open gap alert |

## 4.3 Task Lifecycle Events

| Event | Primary recipients | Secondary recipients | Channels | Urgency | Acknowledgment | Dedupe / Coalescing |
|---|---|---|---|---|---|---|
| `CriticalTaskCreated` | assigned user or assigned role queue | requester or source workflow owner when relevant | `IN_APP_INBOX`, `IN_APP_TOAST` | from task priority | no | dedupe by `taskId + taskVersion + recipient`; if the source event already notified the same actor, merge into the task notification view |
| `CriticalTaskOverdue` | current task owner, department supervisor | supervising doctor or ops owner if task type is operational | `IN_APP_INBOX`, `EMAIL` | `CRITICAL` | yes for supervisor-escalated tasks | dedupe by `taskId + escalationLevel + recipient`; do not emit a second overdue alert for the same escalation level |
| `TaskEscalated` | escalated target user or role | prior owner, department supervisor | `IN_APP_INBOX`, `EMAIL` for supervisor or admin targets | `HIGH` | yes when target is supervisor/admin | dedupe by `taskId + newEscalationLevel + recipient`; replace the prior escalation alert for the same target |

## 5. Projection-Only or No Direct Notification Events

These events should normally update views, dashboards, or workflow state without emitting standalone notifications:

- `EncounterOpened`
- `EncounterCheckedIn`
- `EncounterAssessmentStarted`
- `EncounterConsultationStarted`
- `EncounterOrdersActivated`
- `EncounterTreatmentStarted`
- `EncounterReadyForDischarge`
- `EncounterClosed`
- `TransitionBlocked`
- `OrderCreated`
- `OrderUpdated`
- `OrderCancelled`
- `LabResultReceived`
- `ReconciliationCompleted`
- `TaskCompleted`

Notes:

1. `TransitionBlocked` should remain a synchronous UI error projection, not an asynchronous alert, unless a future repeated-failure policy is added.
2. `LabResultReceived` only becomes alert-worthy when abnormality policy emits `AbnormalLabResultReceived`.
3. `TaskCompleted` usually resolves prior alerts rather than producing a new one.
4. `EncounterClosed` should update dashboards and subscriptions, but routine closure should not page users.

## 6. Acknowledgment Policy

Recommended v1 acknowledgment modes:

- `NONE`
  informational or workflow-restoration notice

- `USER_ACK`
  recipient must acknowledge the alert in inbox or UI

- `REVIEW_WORKFLOW_ACK`
  closure happens through a governed review process such as break-glass review

- `OPS_OWNER_ACK`
  operational or degraded-mode owner must acknowledge

Mapping guidance:

- safety conflict alerts -> `USER_ACK`
- abnormal lab result alerts -> `USER_ACK`
- handoff timeout alerts -> `USER_ACK`
- approval request alerts -> `USER_ACK`
- break-glass review alerts -> `REVIEW_WORKFLOW_ACK`
- degraded mode and reconciliation ops alerts -> `OPS_OWNER_ACK`

## 7. Suppression and Noise Control

1. If a task notification and a source-event notification target the same recipient for the same action, prefer one inbox item with linked event context instead of two separate alerts.
2. Do not send email for routine in-app-only events unless the alert has crossed an escalation threshold or the user is in a supervisory or ops role.
3. Do not send SMS unless the event is patient-critical, emergency-scoped, and the workflow policy explicitly allows it.
4. Banner notifications are singleton by incident. Use update/replace semantics, not stack semantics.
5. Completion or clearance events should resolve or archive the matching open alert where possible.

## 8. Delivery Failure Behavior

This artifact routes approved domain events. It does not add new domain events beyond the current baseline.

Delivery behavior should still honor the synthesis-level failure policy:

1. If email delivery fails, keep the in-app route and log or alert ops according to delivery criticality.
2. If notification infrastructure is unavailable, degrade to `IN_APP_INBOX` or `IN_APP_BANNER` when possible.
3. If the failed route was the only out-of-band path for a patient-critical event, raise an ops alert immediately.

## 9. Spring Design Guidance

Keep notification routing as shared infrastructure, not a new bounded module.

Recommended package structure:

- `<root>.shared.notifications.api`
  `NotificationRoute`, `NotificationChannel`, `NotificationUrgency`, `AcknowledgmentMode`

- `<root>.shared.notifications.application`
  `NotificationRoutingPolicy`, `NotificationRoutingService`

- `<root>.shared.notifications.application.handlers`
  event listeners that translate `DomainEvent` into notification routes

- `<root>.shared.notifications.infrastructure.delivery`
  channel adapters for in-app, email, SMS, and ops alert delivery

- `<root>.shared.notifications.infrastructure.templates`
  template keys and payload mappers

Recommended policy contract:

```java
public interface NotificationRoutingPolicy {
    List<NotificationRoute> routesFor(DomainEvent event);
}
```

Recommended route shape:

```java
public record NotificationRoute(
    String templateKey,
    NotificationChannel channel,
    NotificationUrgency urgency,
    AcknowledgmentMode acknowledgmentMode,
    RecipientSelector recipientSelector,
    String dedupeKey,
    Instant expiresAt
) {}
```

## 10. Template Key Suggestions

Recommended v1 template keys:

- `handoff.pending`
- `handoff.timeout`
- `handoff.accepted`
- `discharge.blocked`
- `discharge.block.cleared`
- `encounter.reopen.requested`
- `encounter.reopened`
- `order.critical.created`
- `lab.abnormal.result`
- `safety.medication.conflict`
- `safety.allergy.conflict`
- `safety.order.conflict`
- `override.requested`
- `override.granted`
- `override.denied`
- `security.breakglass.used`
- `ops.degraded.entered`
- `ops.degraded.cleared`
- `ops.reconciliation.required`
- `ops.reconciliation.gap`
- `task.critical.created`
- `task.critical.overdue`
- `task.escalated`

## 11. Open Baseline Gaps

1. The current approved event catalog does not yet include dedicated notification-delivery failure events such as `NOTIFICATION_DELIVERY_FAILED`; those remain synthesis-level operational guidance rather than cataloged domain events.
2. `HandoffReassigned` is still referenced in synthesis but not cataloged; until it exists, handoff notification updates should mutate the existing handoff alert thread.
3. The catalog does not yet define presence or user-preference events, so recipient availability and channel preferences are an infrastructure concern in v1 rather than part of the event model.
