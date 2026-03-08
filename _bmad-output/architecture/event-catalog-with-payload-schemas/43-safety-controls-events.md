# 4.3 Safety Controls Events

## `MedicationConflictDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: a medication-related safety conflict has been detected
- Emitted when: medication order validation fails or post-order evaluation identifies risk
- Required payload fields: `conflictId`, `conflictCode`, `severity`, `detectedAt`
- Optional payload fields: `conflictingMedicationIds`, `details`, `overrideEligible`
- Actor/system source rules: usually system-derived from order evaluation
- Correlation/causation fields: requires `correlationId`; should include `causationEventId` such as `OrderCreated` or `OrderUpdated`
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, pharmacist UI, assigned nurse UI, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `conflictId + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `AllergyConflictDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: an allergy-based safety conflict has been detected
- Emitted when: medication or order validation contradicts known allergies
- Required payload fields: `conflictId`, `conflictCode`, `severity`, `detectedAt`
- Optional payload fields: `allergyCode`, `details`, `overrideEligible`
- Actor/system source rules: system-derived from evaluation
- Correlation/causation fields: requires `correlationId`; typically caused by order events
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, pharmacist UI, nurse UI, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `conflictId + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `OrderConflictDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: a non-medication/non-allergy order conflict has been detected, such as contraindication or duplicate risk
- Emitted when: order rule engine detects policy violation
- Required payload fields: `conflictId`, `conflictCode`, `severity`, `detectedAt`
- Optional payload fields: `details`, `overrideEligible`, `relatedOrderIds`
- Actor/system source rules: system-derived from order evaluation
- Correlation/causation fields: requires `correlationId`; typically caused by order events
- Operational mode fields: required
- Related entity references: `encounterId`, `patientId`, `orderId` required; `orderId` list optional
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: doctor UI, `Order Management`, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `conflictId + eventType`
- Retention significance: `CLINICAL_AUDIT_7Y_PLUS`

## `OverrideRequested`

- Owning/emitting module: `Safety Controls`
- Business meaning: a blocked or protected action has entered override/approval workflow
- Emitted when: transition or order action requires override or dual approval
- Required payload fields: `overrideRequestId`, `overrideType`, `requestedAt`, `requiredRoles`, `requestedAction`
- Optional payload fields: `reason`, `blockingCodes`, `expiresAt`
- Actor/system source rules: human actor initiates; system may create follow-on request from blocked action
- Correlation/causation fields: requires `correlationId`; command-caused or derived from blocked event
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId`, `orderId`, `taskId` as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: approval UI, notifications, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `overrideRequestId + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

## `OverrideGranted`

- Owning/emitting module: `Safety Controls`
- Business meaning: an override request has been approved and downstream action may proceed
- Emitted when: required override or dual approval succeeds
- Required payload fields: `overrideRequestId`, `grantedAt`, `approvalMode`
- Optional payload fields: `approverIds`, `approvalNotes`
- Actor/system source rules: human approver workflow
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=OverrideRequested`
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId`, `orderId`, `taskId` as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: original blocked workflow, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `overrideRequestId + approvalMode + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

## `OverrideDenied`

- Owning/emitting module: `Safety Controls`
- Business meaning: an override request has been rejected
- Emitted when: approver denies the request or it expires under policy
- Required payload fields: `overrideRequestId`, `deniedAt`, `denialReason`
- Optional payload fields: `approverIds`, `expiryCause`
- Actor/system source rules: human approver or system expiry job
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=OverrideRequested`
- Operational mode fields: required
- Related entity references: `encounterId` required; `patientId`, `orderId`, `taskId` as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: original requester UI, notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `overrideRequestId + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`

## `BreakGlassAccessUsed`

- Owning/emitting module: `Safety Controls`
- Business meaning: emergency elevated access has been used outside normal least-privilege scope
- Emitted when: break-glass session is activated
- Required payload fields: `breakGlassSessionId`, `reasonText`, `activatedAt`, `dataScope`
- Optional payload fields: `expiresAt`, `justificationCode`
- Actor/system source rules: human actor with elevated privileges
- Correlation/causation fields: requires `correlationId`, usually command-caused by access request
- Operational mode fields: required
- Related entity references: `patientId` recommended when patient-scoped; `encounterId` optional if encounter-scoped
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: compliance review queue, admin notifications, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `breakGlassSessionId + eventType`
- Retention significance: `SECURITY_AUDIT_7Y_PLUS`
