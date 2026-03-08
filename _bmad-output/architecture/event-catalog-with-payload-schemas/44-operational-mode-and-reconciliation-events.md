# 4.4 Operational Mode and Reconciliation Events

## `DegradedModeEntered`

- Owning/emitting module: `Safety Controls`
- Business meaning: system has entered degraded operational mode
- Emitted when: health rule triggers or operator/admin declares degradation
- Required payload fields: `degradedSessionId`, `enteredAt`, `triggerType`, `affectedModules`
- Optional payload fields: `triggerDetails`, `declaredBy`
- Actor/system source rules: system or human operator/admin
- Correlation/causation fields: requires `correlationId`; command-caused only for manual declaration
- Operational mode fields: `operationalMode=DEGRADED`, `reconciliationRequired=true`
- Related entity references: `degradedSessionId` required; encounter/patient/order/task refs absent unless scoped incident
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: all active clinical UIs, ops/notifications, `Audit/Event Ledger`, reconciliation planning
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `degradedSessionId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `DegradedModeCleared`

- Owning/emitting module: `Safety Controls`
- Business meaning: degraded operational status has been lifted, but reconciliation may still be pending
- Emitted when: ops and admin confirmation clear degraded mode
- Required payload fields: `degradedSessionId`, `clearedAt`, `clearedBy`
- Optional payload fields: `clearReason`, `remainingGapCount`
- Actor/system source rules: human operator/admin combination or system-assisted workflow
- Correlation/causation fields: requires `correlationId`; may reference `causationEventId=DegradedModeEntered`
- Operational mode fields: `operationalMode=NORMAL`, `reconciliationRequired` usually still true until completion
- Related entity references: `degradedSessionId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: ops dashboards, reconciliation workflow, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `degradedSessionId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `TransitionMarkedForReconciliation`

- Owning/emitting module: `Safety Controls`
- Business meaning: a workflow action was allowed during degraded mode and must be reconciled later
- Emitted when: protected transitions proceed under degraded mode
- Required payload fields: `degradedSessionId`, `transitionType`, `markedAt`
- Optional payload fields: `reconciliationHint`, `affectedFieldSet`
- Actor/system source rules: system-derived in response to a degraded transition
- Correlation/causation fields: requires `correlationId`; should include `causationEventId` for the underlying transition event
- Operational mode fields: `operationalMode=DEGRADED`, `reconciliationRequired=true`
- Related entity references: `encounterId` required; `patientId` recommended; `degradedSessionId` required
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: reconciliation workflow, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `encounterId + degradedSessionId + transitionType + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `ReconciliationRequired`

- Owning/emitting module: `Safety Controls`
- Business meaning: post-degraded reconciliation work has been formally opened
- Emitted when: degraded mode clears or a specific transition/order requires later reconciliation
- Required payload fields: `reconciliationJobId`, `degradedSessionId`, `openedAt`, `scope`
- Optional payload fields: `affectedEntityRefs`, `priority`, `ownerHints`
- Actor/system source rules: system-derived
- Correlation/causation fields: requires `correlationId`; should reference degraded-mode or reconciliation-triggering event
- Operational mode fields: `operationalMode` reflects current system state; `reconciliationRequired=true`
- Related entity references: `reconciliationJobId` required; `encounterId`, `patientId`, `orderId`, `taskId` optional by scope
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: ops/admin workflow, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `reconciliationJobId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `ReconciliationCompleted`

- Owning/emitting module: `Safety Controls`
- Business meaning: required reconciliation work has completed and discrepancies are resolved or recorded
- Emitted when: reconciliation job closes successfully
- Required payload fields: `reconciliationJobId`, `completedAt`, `outcome`
- Optional payload fields: `resolvedGapCount`, `remainingGapCount`, `summary`
- Actor/system source rules: human or system-assisted completion workflow
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=ReconciliationRequired`
- Operational mode fields: required; usually `NORMAL`
- Related entity references: `reconciliationJobId` required; related refs optional by scope
- Immediate-action or observational: `OBSERVATIONAL`
- Which modules typically consume it: ops dashboards, `Audit/Event Ledger`, encounter/order/task projections if scoped
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `reconciliationJobId + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`

## `UnresolvedReconciliationGapDetected`

- Owning/emitting module: `Safety Controls`
- Business meaning: reconciliation found or retained a gap that blocks safe workflow progression
- Emitted when: reconciliation processing identifies unresolved discrepancy
- Required payload fields: `reconciliationJobId`, `gapCode`, `detectedAt`, `severity`
- Optional payload fields: `affectedEntityRefs`, `details`
- Actor/system source rules: system or reconciliation operator
- Correlation/causation fields: requires `correlationId`; should reference `causationEventId=ReconciliationRequired`
- Operational mode fields: required; `reconciliationRequired=true`
- Related entity references: `reconciliationJobId` required; encounter/order/task refs as applicable
- Immediate-action or observational: `IMMEDIATE_ACTION`
- Which modules typically consume it: ops/admin workflow, `Encounter Lifecycle`, `Task Escalation`, `Audit/Event Ledger`
- Audit sensitivity: `HIGH`
- Idempotency / deduplication expectations: `reconciliationJobId + gapCode + eventType`
- Retention significance: `OPERATIONAL_SAFETY_7Y_PLUS`
