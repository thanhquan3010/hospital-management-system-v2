# Purpose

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
