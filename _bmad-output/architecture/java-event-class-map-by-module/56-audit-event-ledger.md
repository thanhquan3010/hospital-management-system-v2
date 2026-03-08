# 5.6 Audit / Event Ledger

Emitting module: `Audit / Event Ledger`
Suggested `sourceModule`: `audit`

- No public v1 Spring application events are defined in the current baseline event catalog.
  Package: `<root>.modules.audit.ledger.events.api`
  Consumer note: this module is the sink for every `DomainEvent` and should persist `DomainEventRecord` and related audit projections from listeners.
  Design rule: do not add secondary ledger-emitted events such as `DomainEventAppendedEvent` in v1 unless a concrete downstream use case appears. That would create a duplicate event stream with little architectural value.
