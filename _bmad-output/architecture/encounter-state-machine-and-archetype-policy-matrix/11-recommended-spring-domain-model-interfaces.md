# 11. Recommended Spring Domain Model Interfaces

## Encounter Aggregate

```java
public interface EncounterTransitionPolicy {
    TransitionDecision evaluate(Encounter encounter, TransitionRequest request, TransitionContext context);
}
```

```java
public record TransitionRequest(
    TransitionType type,
    EncounterState from,
    EncounterState to,
    EncounterArchetype archetype,
    ActorId actorId,
    String reason
) {}
```

```java
public record TransitionContext(
    OperationalMode operationalMode,
    boolean hasBlockingSafetyIssues,
    boolean hasBlockingCriticalTasks,
    boolean hasPendingHandoff,
    boolean hasRequiredDualApproval,
    boolean auditAppendAvailable
) {}
```

```java
public record TransitionDecision(
    TransitionPolicyOutcome outcome,
    List<String> gateIds,
    List<String> emittedEvents
) {}
```

## Application Service Shape

```java
public interface EncounterCommandService {
    TransitionResult checkIn(CheckInEncounterCommand command);
    TransitionResult startAssessment(StartAssessmentCommand command);
    TransitionResult startConsultation(StartConsultationCommand command);
    TransitionResult activateOrders(ActivateOrdersCommand command);
    TransitionResult startTreatment(StartTreatmentCommand command);
    TransitionResult requestHandoff(RequestHandoffCommand command);
    TransitionResult acceptHandoff(AcceptHandoffCommand command);
    TransitionResult markReadyForDischarge(MarkReadyForDischargeCommand command);
    TransitionResult closeEncounter(CloseEncounterCommand command);
    TransitionResult reopenEncounter(ReopenEncounterCommand command);
}
```
