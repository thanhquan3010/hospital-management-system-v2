# 1. Base Event Envelope

Every event should follow a stable envelope.

```json
{
  "eventId": "evt_123",
  "eventType": "EncounterCheckedIn",
  "schemaVersion": 1,
  "occurredAt": "2026-03-09T01:00:00Z",
  "emittedAt": "2026-03-09T01:00:00Z",
  "sourceModule": "encounter",
  "actorSourceType": "HUMAN",
  "actorId": "usr_123",
  "actorRole": "NURSE",
  "departmentId": "dep_er",
  "correlationId": "corr_123",
  "causationCommandId": "cmd_123",
  "causationEventId": null,
  "operationalMode": "NORMAL",
  "reconciliationRequired": false,
  "refs": {
    "encounterId": "enc_123",
    "patientId": "pat_123",
    "orderId": null,
    "taskId": null,
    "handoffId": null,
    "overrideRequestId": null,
    "degradedSessionId": null,
    "reconciliationJobId": null
  },
  "payload": {}
}
```
