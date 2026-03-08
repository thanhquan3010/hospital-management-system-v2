# 12. API Contract Implications

These rules imply that later APIs should expose:

- explicit transition commands rather than generic `PATCH state`
- transition failure responses with gate IDs and blocking reasons
- override and dual-approval workflows as explicit commands/resources
- event IDs and audit references in success responses for protected transitions

## Recommended Response Shape

```json
{
  "encounterId": "enc_123",
  "fromState": "TREATMENT_IN_PROGRESS",
  "toState": "READY_FOR_DISCHARGE",
  "outcome": "REQUIRE_OVERRIDE",
  "gateIds": ["GATE-DISCHARGE-SAFETY", "GATE-NO-BLOCKING-TASKS"],
  "emittedEvents": ["OverrideRequested", "DischargeBlocked"]
}
```
