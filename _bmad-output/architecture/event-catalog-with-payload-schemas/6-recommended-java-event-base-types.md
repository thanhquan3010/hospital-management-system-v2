# 6. Recommended Java Event Base Types

```java
public interface DomainEvent {
    String eventId();
    String eventType();
    int schemaVersion();
    Instant occurredAt();
    Instant emittedAt();
    String sourceModule();
    ActorSourceType actorSourceType();
    String actorId();
    String actorRole();
    String correlationId();
    String causationCommandId();
    String causationEventId();
    OperationalMode operationalMode();
    boolean reconciliationRequired();
    EntityRefs refs();
}
```

```java
public record EntityRefs(
    String encounterId,
    String patientId,
    String orderId,
    String taskId,
    String handoffId,
    String overrideRequestId,
    String degradedSessionId,
    String reconciliationJobId
) {}
```
