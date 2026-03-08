# 8. Append-Only and Integrity Controls

## Database Controls

1. Do not grant `UPDATE` or `DELETE` privileges on `audit.domain_event_ledger` to the application role.
2. Add a trigger that raises on any update or delete attempt.
3. Only `INSERT` is allowed through the `EventAppendService`.
4. Review tables may be updated, but must keep `created_at` and `updated_at` audit fields.

## Recommended Trigger Skeleton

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

## Integrity Controls

1. Compute `content_hash` from canonical event JSON before insert.
2. Populate `previous_content_hash` from the most recently appended ledger row.
3. Include ordered event hashes in `audit_export_batch.manifest_hash`.
4. Use `legal_hold` to block purge or archive jobs from touching protected records.
