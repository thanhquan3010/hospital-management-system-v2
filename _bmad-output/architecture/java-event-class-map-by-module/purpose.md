# Purpose

This artifact maps the current v1 event catalog into Java event classes for a Spring-based modular monolith.

It is aligned to:

- [v1-architecture-synthesis.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/v1-architecture-synthesis.md)
- [modular-monolith-module-breakdown.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/modular-monolith-module-breakdown.md)
- [encounter-command-service-api-contract.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/encounter-command-service-api-contract.md)
- [event-catalog-with-payload-schemas.md](D:/projects/hospital-management-system-v2/_bmad-output/architecture/event-catalog-with-payload-schemas.md)

It is intended to feed:

- Spring application event classes
- `ApplicationEventPublisher` usage from module application services
- `@TransactionalEventListener` handler design
- package and dependency boundaries inside the modular monolith
