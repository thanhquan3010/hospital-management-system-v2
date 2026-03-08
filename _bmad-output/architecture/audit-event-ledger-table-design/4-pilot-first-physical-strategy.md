# 4. Pilot-First Physical Strategy

## V1 Default

Use a single unpartitioned `audit.domain_event_ledger` table in the pilot.

Reasons:

1. It preserves a simple global unique constraint on `event_id`.
2. It preserves a simple global unique constraint on the natural dedupe hash.
3. It keeps operational complexity low for the pilot stack.
4. Expected v1 pilot volume is better served by strong indexes and append-only controls than by early partition management.

## Scale Path

If event volume grows beyond pilot expectations, move to quarterly range partitions on `occurred_at`.

When that happens, introduce:

- an `audit.event_identity_registry` table with global uniqueness for `event_id` and natural dedupe hash
- partitioned `audit.domain_event_ledger_*` child tables
- partition lifecycle jobs for archive/export workflows

This scale path is intentionally not the v1 default.
