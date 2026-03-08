# Audit / Event Ledger Table Design

## Purpose

This artifact defines the PostgreSQL table design for the `Audit / Event Ledger` module in the v1 encounter-centered modular monolith.

It is aligned to:

- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)
- [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md)
- [event-catalog-with-payload-schemas.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-catalog-with-payload-schemas.md)
- [java-event-class-map-by-module.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/java-event-class-map-by-module.md)
- [event-to-task-generation-policy-spec.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-to-task-generation-policy-spec.md)
- [event-to-notification-routing-matrix.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-to-notification-routing-matrix.md)

It is intended to feed:

- PostgreSQL schema and migration design
- Spring `EventAppendService`, `AuditQueryService`, `AuditReportService`, and `ReconciliationAuditService`
- append-only audit controls
- event query and reporting interfaces
- retention and export workflows

## 1. Scope and Design Stance

1. `Audit / Event Ledger` owns immutable event storage and audit query/report views, but never becomes the transactional owner of patient, encounter, order, task, or safety state.
2. All business-significant domain events append into one authoritative ledger table.
3. Additional audit tables are projections or support tables that exist to make review, reporting, access audit, reconciliation review, and retention management practical.
4. The core ledger is append-only. Corrections happen by new events, never by updating or deleting prior ledger rows.
5. Store both queryable scalar envelope columns and the original event JSON so the ledger is practical for reporting and faithful to the event contract.
6. Keep the physical design portable to plain PostgreSQL without requiring vendor-specific managed-service features.

## 2. Normalized Vocabulary

Use the approved event catalog as the source of truth for stored event names and classifications.

Important normalizations:

- `DegradedModeReconciled` is obsolete and must not appear in the ledger schema or registry.
  Use `DegradedModeCleared` and `ReconciliationCompleted`.

- Earlier cross-module drafts mention `EncounterStateChanged` and `TaskReassigned`, but they are not part of the approved v1 event catalog.
  The ledger table design should not create registry rows or special columns for non-cataloged events.

## 3. Recommended Database Schema

Use a dedicated PostgreSQL schema:

```text
audit
```

Recommended v1 tables:

| Table | Purpose | Entity Mapping |
|---|---|---|
| `audit.retention_policy` | static retention and legal-hold metadata | `RetentionPolicy` |
| `audit.event_type_registry` | static event metadata from the approved catalog | support table |
| `audit.domain_event_ledger` | authoritative append-only event store | `DomainEventRecord` |
| `audit.audit_event_record` | denormalized audit/report projection for review and export workflows | `AuditEventRecord` |
| `audit.access_audit_entry` | security/compliance projection for break-glass and future access events | `AccessAuditEntry` |
| `audit.reconciliation_record` | reconciliation job projection and evidence summary | `ReconciliationRecord` |
| `audit.audit_export_batch` | tamper-evident audit export manifest | support table |

## 4. Pilot-First Physical Strategy

### V1 Default

Use a single unpartitioned `audit.domain_event_ledger` table in the pilot.

Reasons:

1. It preserves a simple global unique constraint on `event_id`.
2. It preserves a simple global unique constraint on the natural dedupe hash.
3. It keeps operational complexity low for the pilot stack.
4. Expected v1 pilot volume is better served by strong indexes and append-only controls than by early partition management.

### Scale Path

If event volume grows beyond pilot expectations, move to quarterly range partitions on `occurred_at`.

When that happens, introduce:

- an `audit.event_identity_registry` table with global uniqueness for `event_id` and natural dedupe hash
- partitioned `audit.domain_event_ledger_*` child tables
- partition lifecycle jobs for archive/export workflows

This scale path is intentionally not the v1 default.

## 5. Support Tables

## 5.1 `audit.retention_policy`

Purpose:

- defines retention behavior by retention significance
- centralizes legal-hold and export-signature rules

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `policy_code` | `varchar(64)` | no | primary key; example `CLINICAL_AUDIT_7Y_PLUS` |
| `minimum_retention_days` | `integer` | no | `2555` for 7 years plus leap allowance, `366` for 1 year |
| `hard_delete_allowed` | `boolean` | no | false for clinical, security, and operational safety policies |
| `signed_export_required` | `boolean` | no | true for all audit-significant policies |
| `legal_hold_supported` | `boolean` | no | true for all policies |
| `description` | `text` | no | policy description |
| `created_at` | `timestamptz` | no | default `now()` |

Seed rows:

- `CLINICAL_AUDIT_7Y_PLUS`
- `SECURITY_AUDIT_7Y_PLUS`
- `OPERATIONAL_SAFETY_7Y_PLUS`
- `STANDARD_OPERATIONAL_1Y`

## 5.2 `audit.event_type_registry`

Purpose:

- maps cataloged `eventType` values to stable metadata
- lets append logic validate event names and classify rows consistently
- avoids hard-coding reporting metadata in many query paths

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `event_type` | `varchar(128)` | no | primary key; exact event catalog value |
| `owning_module` | `varchar(32)` | no | `encounter`, `order`, `task`, `safety` |
| `event_family` | `varchar(32)` | no | encounter, order, safety, task |
| `action_class` | `varchar(32)` | no | `IMMEDIATE_ACTION` or `OBSERVATIONAL` |
| `audit_sensitivity` | `varchar(32)` | no | `HIGH` or `MEDIUM` |
| `retention_policy_code` | `varchar(64)` | no | FK to `audit.retention_policy(policy_code)` |
| `schema_version_current` | `integer` | no | current supported schema version |
| `active` | `boolean` | no | default true |
| `created_at` | `timestamptz` | no | default `now()` |

Rules:

1. The append service should reject unknown or inactive `event_type` values.
2. Historical rows in the ledger must keep their stored classification even if registry metadata changes later.

## 6. Authoritative Ledger Table

## 6.1 `audit.domain_event_ledger`

Purpose:

- authoritative append-only record of all approved domain events
- primary source for encounter timelines, patient audit history, reconciliation evidence, and compliance exports

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `ledger_seq` | `bigserial` | no | surrogate primary key for stable ordering |
| `event_id` | `varchar(64)` | no | globally unique event identifier |
| `event_type` | `varchar(128)` | no | FK-style validated against registry |
| `schema_version` | `integer` | no | from event envelope |
| `occurred_at` | `timestamptz` | no | business event time |
| `emitted_at` | `timestamptz` | no | publication time |
| `appended_at` | `timestamptz` | no | append time inside the ledger |
| `source_module` | `varchar(32)` | no | `patient`, `encounter`, `order`, `task`, `safety`, `audit` |
| `event_family` | `varchar(32)` | no | denormalized from registry |
| `action_class` | `varchar(32)` | no | denormalized from registry |
| `audit_sensitivity` | `varchar(32)` | no | denormalized from registry |
| `retention_policy_code` | `varchar(64)` | no | FK to retention policy |
| `actor_source_type` | `varchar(16)` | no | `HUMAN`, `SYSTEM`, `INTEGRATION` |
| `actor_id` | `varchar(128)` | no | actor identifier or system token |
| `actor_role` | `varchar(64)` | no | role at emission time |
| `department_id` | `varchar(64)` | yes | nullable by event type |
| `correlation_id` | `varchar(128)` | no | trace across command/event chain |
| `causation_command_id` | `varchar(128)` | yes | nullable for non-command-derived events |
| `causation_event_id` | `varchar(64)` | yes | nullable for root events |
| `operational_mode` | `varchar(16)` | no | `NORMAL` or `DEGRADED` |
| `reconciliation_required` | `boolean` | no | from envelope |
| `encounter_id` | `varchar(64)` | yes | denormalized from refs |
| `patient_id` | `varchar(64)` | yes | denormalized from refs |
| `order_id` | `varchar(64)` | yes | denormalized from refs |
| `task_id` | `varchar(64)` | yes | denormalized from refs |
| `handoff_id` | `varchar(64)` | yes | denormalized from refs |
| `override_request_id` | `varchar(64)` | yes | denormalized from refs |
| `degraded_session_id` | `varchar(64)` | yes | denormalized from refs |
| `reconciliation_job_id` | `varchar(64)` | yes | denormalized from refs |
| `natural_dedupe_key` | `text` | yes | canonical business dedupe key string |
| `natural_dedupe_key_hash` | `char(64)` | yes | SHA-256 or equivalent of dedupe key |
| `refs_json` | `jsonb` | no | exact refs object from the event envelope |
| `payload_json` | `jsonb` | no | exact payload object |
| `event_json` | `jsonb` | no | full canonical event envelope |
| `content_hash` | `char(64)` | no | content hash of canonical event JSON |
| `previous_content_hash` | `char(64)` | yes | previous ledger row hash for tamper evidence |
| `legal_hold` | `boolean` | no | default false |
| `append_source` | `varchar(32)` | no | `APPLICATION_EVENT`, `BACKFILL`, `RECONCILIATION_IMPORT` |

Recommended keys and constraints:

- primary key: `ledger_seq`
- unique: `event_id`
- unique partial: `natural_dedupe_key_hash` where not null
- check: `appended_at >= emitted_at`
- check: `occurred_at <= emitted_at + interval '5 minutes'` only if operationally acceptable; otherwise enforce in application layer, not DB
- check: `jsonb_typeof(refs_json) = 'object'`
- check: `jsonb_typeof(payload_json) = 'object'`

Design notes:

1. Keep scalar ref columns even though they duplicate `refs_json`; they are needed for query performance and index clarity.
2. Keep `event_json` for forensic fidelity and export simplicity.
3. Do not declare a physical foreign key from `causation_event_id` back to `event_id`; it adds write-path fragility and complicates backfills.
4. Use `previous_content_hash` plus signed export manifests to provide tamper-evident history.

## 6.2 Example DDL Skeleton

```sql
create table audit.domain_event_ledger (
    ledger_seq bigint generated by default as identity primary key,
    event_id varchar(64) not null unique,
    event_type varchar(128) not null,
    schema_version integer not null,
    occurred_at timestamptz not null,
    emitted_at timestamptz not null,
    appended_at timestamptz not null default now(),
    source_module varchar(32) not null,
    event_family varchar(32) not null,
    action_class varchar(32) not null,
    audit_sensitivity varchar(32) not null,
    retention_policy_code varchar(64) not null,
    actor_source_type varchar(16) not null,
    actor_id varchar(128) not null,
    actor_role varchar(64) not null,
    department_id varchar(64),
    correlation_id varchar(128) not null,
    causation_command_id varchar(128),
    causation_event_id varchar(64),
    operational_mode varchar(16) not null,
    reconciliation_required boolean not null,
    encounter_id varchar(64),
    patient_id varchar(64),
    order_id varchar(64),
    task_id varchar(64),
    handoff_id varchar(64),
    override_request_id varchar(64),
    degraded_session_id varchar(64),
    reconciliation_job_id varchar(64),
    natural_dedupe_key text,
    natural_dedupe_key_hash char(64),
    refs_json jsonb not null,
    payload_json jsonb not null,
    event_json jsonb not null,
    content_hash char(64) not null,
    previous_content_hash char(64),
    legal_hold boolean not null default false,
    append_source varchar(32) not null,
    constraint fk_domain_event_retention_policy
        foreign key (retention_policy_code)
        references audit.retention_policy(policy_code)
);

create unique index uq_domain_event_dedupe_hash
    on audit.domain_event_ledger(natural_dedupe_key_hash)
    where natural_dedupe_key_hash is not null;
```

## 7. Audit Projection Tables

## 7.1 `audit.audit_event_record`

Purpose:

- denormalized projection for review queues, report generation, and export selection
- keeps review workflow metadata out of the immutable core ledger row

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `audit_record_id` | `bigserial` | no | primary key |
| `event_id` | `varchar(64)` | no | unique FK-style reference to ledger |
| `event_type` | `varchar(128)` | no | copied for simpler reporting |
| `occurred_at` | `timestamptz` | no | copied from ledger |
| `report_bucket` | `varchar(32)` | no | `CLINICAL`, `SECURITY`, `OPERATIONAL` |
| `review_required` | `boolean` | no | whether human review is needed |
| `review_queue` | `varchar(32)` | yes | `COMPLIANCE`, `SECURITY`, `OPS_RECONCILIATION`, etc. |
| `review_status` | `varchar(32)` | no | `NOT_REQUIRED`, `OPEN`, `IN_REVIEW`, `CLOSED` |
| `reviewer_id` | `varchar(128)` | yes | assigned reviewer |
| `reviewed_at` | `timestamptz` | yes | closure time |
| `review_outcome` | `varchar(32)` | yes | `CONFIRMED`, `FALSE_POSITIVE`, `APPROVED`, `ESCALATED` |
| `case_key` | `varchar(128)` | yes | groups related records under one review case |
| `summary_json` | `jsonb` | yes | denormalized report summary |
| `legal_hold` | `boolean` | no | copied or overridden from ledger policy |
| `export_batch_id` | `bigint` | yes | latest export batch if exported |
| `created_at` | `timestamptz` | no | default `now()` |
| `updated_at` | `timestamptz` | no | managed by projection updater |

Rules:

1. `audit_event_record` is mutable because it is a review projection, not the immutable ledger itself.
2. One `audit_event_record` should usually exist per domain event, but only high-value events need review metadata populated.

## 7.2 `audit.access_audit_entry`

Purpose:

- dedicated access and break-glass review table
- supports compliance review without scanning every event payload

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `access_audit_id` | `bigserial` | no | primary key |
| `event_id` | `varchar(64)` | no | unique reference to `BreakGlassAccessUsed` or future access events |
| `occurred_at` | `timestamptz` | no | copied from ledger |
| `actor_id` | `varchar(128)` | no | copied from ledger |
| `actor_role` | `varchar(64)` | no | copied from ledger |
| `patient_id` | `varchar(64)` | yes | nullable when not patient-scoped |
| `encounter_id` | `varchar(64)` | yes | nullable when not encounter-scoped |
| `access_type` | `varchar(32)` | no | `BREAK_GLASS`, future-proof for more access types |
| `reason_text` | `text` | yes | from payload |
| `data_scope_json` | `jsonb` | yes | copied from payload |
| `review_status` | `varchar(32)` | no | `OPEN`, `IN_REVIEW`, `CLOSED` |
| `reviewer_id` | `varchar(128)` | yes | compliance reviewer |
| `reviewed_at` | `timestamptz` | yes | review completion |
| `review_outcome` | `varchar(32)` | yes | `JUSTIFIED`, `UNJUSTIFIED`, `ESCALATED` |
| `notes` | `text` | yes | review notes |
| `created_at` | `timestamptz` | no | default `now()` |
| `updated_at` | `timestamptz` | no | managed by review workflow |

## 7.3 `audit.reconciliation_record`

Purpose:

- tracks the lifecycle and evidence summary of reconciliation jobs opened by `ReconciliationRequired`
- gives operations and audit a stable projection for reconciliation review

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `reconciliation_job_id` | `varchar(64)` | no | primary key; from event refs |
| `opened_event_id` | `varchar(64)` | no | the `ReconciliationRequired` event |
| `degraded_session_id` | `varchar(64)` | yes | nullable for non-degraded reconciliation cases |
| `opened_at` | `timestamptz` | no | copied from event payload |
| `status` | `varchar(32)` | no | `OPEN`, `IN_PROGRESS`, `COMPLETED`, `BLOCKED` |
| `owner_role` | `varchar(64)` | yes | operational owner |
| `owner_user_id` | `varchar(128)` | yes | direct assignee if any |
| `scope_json` | `jsonb` | no | copied from payload |
| `related_refs_json` | `jsonb` | yes | encounter/order/task refs when present |
| `last_gap_code` | `varchar(64)` | yes | most recent unresolved gap |
| `last_gap_detected_at` | `timestamptz` | yes | gap detection time |
| `unresolved_gap_count` | `integer` | no | default 0 |
| `completed_event_id` | `varchar(64)` | yes | `ReconciliationCompleted` event |
| `completed_at` | `timestamptz` | yes | copied from completion event |
| `outcome` | `varchar(32)` | yes | from `ReconciliationCompleted` payload |
| `summary_json` | `jsonb` | yes | evidence summary |
| `created_at` | `timestamptz` | no | default `now()` |
| `updated_at` | `timestamptz` | no | projection update time |

## 7.4 `audit.audit_export_batch`

Purpose:

- tracks signed or otherwise tamper-evident audit exports
- satisfies the requirement that audit exports be signed or tamper-evident

Suggested columns:

| Column | Type | Null | Notes |
|---|---|---|---|
| `export_batch_id` | `bigserial` | no | primary key |
| `export_type` | `varchar(32)` | no | `CLINICAL_AUDIT`, `SECURITY_REVIEW`, `RECONCILIATION_REVIEW` |
| `from_occurred_at` | `timestamptz` | no | inclusive range |
| `to_occurred_at` | `timestamptz` | no | inclusive range |
| `record_count` | `integer` | no | exported row count |
| `manifest_hash` | `char(64)` | no | hash of ordered exported record set |
| `signature_ref` | `text` | yes | detached signature or key reference |
| `exported_by` | `varchar(128)` | no | actor or system job |
| `exported_at` | `timestamptz` | no | default `now()` |
| `storage_ref` | `text` | yes | portable object storage or file reference |
| `notes` | `text` | yes | optional notes |

## 8. Append-Only and Integrity Controls

### Database Controls

1. Do not grant `UPDATE` or `DELETE` privileges on `audit.domain_event_ledger` to the application role.
2. Add a trigger that raises on any update or delete attempt.
3. Only `INSERT` is allowed through the `EventAppendService`.
4. Review tables may be updated, but must keep `created_at` and `updated_at` audit fields.

### Recommended Trigger Skeleton

```sql
create function audit.reject_domain_event_mutation()
returns trigger language plpgsql as $$
begin
    raise exception 'domain_event_ledger is append-only';
end;
$$;

create trigger trg_reject_domain_event_update
before update or delete on audit.domain_event_ledger
for each row execute function audit.reject_domain_event_mutation();
```

### Integrity Controls

1. Compute `content_hash` from canonical event JSON before insert.
2. Populate `previous_content_hash` from the most recently appended ledger row.
3. Include ordered event hashes in `audit_export_batch.manifest_hash`.
4. Use `legal_hold` to block purge or archive jobs from touching protected records.

## 9. Index Strategy

### Primary Indexes on `audit.domain_event_ledger`

Create BTREE indexes for the most important query paths:

- `(event_type, occurred_at desc)`
- `(correlation_id, emitted_at asc)`
- `(causation_command_id, emitted_at asc)` where `causation_command_id is not null`
- `(causation_event_id, emitted_at asc)` where `causation_event_id is not null`
- `(encounter_id, occurred_at desc, ledger_seq desc)` where `encounter_id is not null`
- `(patient_id, occurred_at desc, ledger_seq desc)` where `patient_id is not null`
- `(order_id, occurred_at desc, ledger_seq desc)` where `order_id is not null`
- `(task_id, occurred_at desc, ledger_seq desc)` where `task_id is not null`
- `(handoff_id, occurred_at desc, ledger_seq desc)` where `handoff_id is not null`
- `(override_request_id, occurred_at desc, ledger_seq desc)` where `override_request_id is not null`
- `(degraded_session_id, occurred_at desc, ledger_seq desc)` where `degraded_session_id is not null`
- `(reconciliation_job_id, occurred_at desc, ledger_seq desc)` where `reconciliation_job_id is not null`
- `(retention_policy_code, occurred_at asc)`

Create one BRIN index for large-range time scans:

- `brin(occurred_at)`

JSONB guidance:

1. Do not create a blanket GIN index on `payload_json` in v1.
2. Add targeted GIN or expression indexes later only when a stable query pattern proves necessary.

### Projection Table Indexes

- `audit.audit_event_record`
  `(review_queue, review_status, occurred_at desc)`
  `(case_key, occurred_at asc)` where `case_key is not null`
  `(export_batch_id)` where `export_batch_id is not null`

- `audit.access_audit_entry`
  `(review_status, occurred_at desc)`
  `(patient_id, occurred_at desc)` where `patient_id is not null`
  `(actor_id, occurred_at desc)`

- `audit.reconciliation_record`
  `(status, opened_at desc)`
  `(degraded_session_id)` where `degraded_session_id is not null`
  `(owner_role, status)` where `owner_role is not null`

## 10. Core Query Shapes

The table design should support these query shapes directly:

1. encounter timeline
   filter by `encounter_id`
   order by `occurred_at asc`, `ledger_seq asc`

2. patient clinical audit history
   filter by `patient_id`
   optionally by time range and `audit_sensitivity`

3. order investigation trail
   filter by `order_id`
   join task or safety records by shared refs when needed

4. task escalation review
   filter by `task_id`
   inspect `CriticalTaskCreated`, `CriticalTaskOverdue`, `TaskEscalated`, `TaskCompleted`

5. handoff timeline
   filter by `handoff_id`
   inspect pending, timeout, acceptance chain

6. override approval review
   filter by `override_request_id`
   inspect request, grant, deny sequence

7. degraded incident timeline
   filter by `degraded_session_id`
   inspect entry, cleared, transition-marked, reconciliation-open sequence

8. reconciliation review
   query `audit.reconciliation_record`
   join back to `audit.domain_event_ledger` by `reconciliation_job_id`

9. break-glass compliance queue
   query `audit.access_audit_entry`
   filter by `review_status='OPEN'`

10. correlation trace
    filter by `correlation_id`
    reconstruct command-to-event chain across modules

## 11. Insert and Projection Flow

Recommended write flow:

1. emitting module publishes a `DomainEvent`
2. `EventAppendService` validates `event_type` against `audit.event_type_registry`
3. append service computes classification, natural dedupe hash, and content hash
4. append service inserts one row into `audit.domain_event_ledger`
5. projection updaters derive:
   `audit.audit_event_record`
   `audit.access_audit_entry` when applicable
   `audit.reconciliation_record` when applicable

Rules:

1. Projection updates may be retried safely.
2. Projection updates must be idempotent by `event_id`.
3. Projection tables may be rebuilt from the core ledger if needed.

## 12. Retention and Purge Strategy

### Required Retention Rules

- `CLINICAL_AUDIT_7Y_PLUS`
  no hard delete
  retain at least 7 years

- `SECURITY_AUDIT_7Y_PLUS`
  no hard delete
  retain at least 7 years

- `OPERATIONAL_SAFETY_7Y_PLUS`
  no hard delete
  retain at least 7 years

- `STANDARD_OPERATIONAL_1Y`
  purge is allowed only after minimum retention, export if required, and no legal hold

### Purge / Archive Job Rules

1. Purge jobs operate only on retention-policy-approved records.
2. Purge jobs must skip any row with `legal_hold=true`.
3. Purge jobs must write an export manifest before deletion when `signed_export_required=true`.
4. Projection tables should purge only after their source ledger data is safely exported or retained as policy requires.

## 13. Spring Alignment

Recommended package alignment:

```text
com.hms.audit
  .api
  .application
  .domain
  .infrastructure
    .persistence
      .ledger
      .reporting
      .reconciliation
```

Recommended repository split:

- `DomainEventLedgerRepository`
- `AuditEventRecordRepository`
- `AccessAuditEntryRepository`
- `ReconciliationRecordRepository`
- `RetentionPolicyRepository`
- `AuditExportBatchRepository`

Recommended service responsibilities:

- `EventAppendService`
  validate and append immutable domain events

- `AuditQueryService`
  timeline, trace, and compliance query APIs

- `AuditReportService`
  export and summarization workflows

- `ReconciliationAuditService`
  reconciliation evidence and review reporting

## 14. Open Baseline Gaps

1. The current event catalog does not define all future access-control events mentioned in synthesis-level alerting, so `audit.access_audit_entry` is seeded primarily from `BreakGlassAccessUsed` in v1.
2. Some older design notes mention non-cataloged events such as `EncounterStateChanged`, `TaskReassigned`, and `DegradedModeReconciled`; those should not be inserted into the registry unless the catalog is formally expanded.
3. The baseline does not yet define a full export signing mechanism, so `signature_ref` is intentionally abstract and should be finalized when the export workflow is implemented.
4. If volume grows enough to require partitioning, introduce a global event identity registry before repartitioning the authoritative ledger.
