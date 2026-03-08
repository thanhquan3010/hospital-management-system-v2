# Java Event Class Map by Module

## Table of Contents

- [Java Event Class Map by Module](#table-of-contents)
  - [Purpose](./purpose.md)
  - [1. Spring Event Design Stance](./1-spring-event-design-stance.md)
  - [2. Shared Envelope Contract](./2-shared-envelope-contract.md)
    - [Required on Every Event Class](./2-shared-envelope-contract.md#required-on-every-event-class)
    - [Conditionally Required but Always Modeled](./2-shared-envelope-contract.md#conditionally-required-but-always-modeled)
  - [3. Recommended Base Type Hierarchy](./3-recommended-base-type-hierarchy.md)
    - [Base Type Responsibilities](./3-recommended-base-type-hierarchy.md#base-type-responsibilities)
    - [Shared Java Skeleton](./3-recommended-base-type-hierarchy.md#shared-java-skeleton)
  - [4. Source Module Values](./4-source-module-values.md)
  - [5. Module-by-Module Event Class Map](./5-module-by-module-event-class-map.md)
  - [5.1 Patient Identity](./51-patient-identity.md)
  - [5.2 Encounter Lifecycle](./52-encounter-lifecycle.md)
  - [5.3 Order Management](./53-order-management.md)
  - [5.4 Task Escalation](./54-task-escalation.md)
  - [5.5 Safety Controls](./55-safety-controls.md)
  - [5.6 Audit / Event Ledger](./56-audit-event-ledger.md)
  - [6. Recommended Package Structure](./6-recommended-package-structure.md)
  - [7. Implementation Notes](./7-implementation-notes.md)
