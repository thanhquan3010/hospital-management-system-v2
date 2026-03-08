# 10. Core Query Shapes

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
