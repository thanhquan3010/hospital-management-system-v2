# 1. Core Domain Types

## EncounterArchetype

```java
public enum EncounterArchetype {
    OUTPATIENT_CONSULTATION,
    EMERGENCY_VISIT,
    INPATIENT_ADMISSION
}
```

## Shared EncounterState

```java
public enum EncounterState {
    REGISTERED,
    CHECKED_IN,
    UNDER_ASSESSMENT,
    UNDER_CONSULTATION,
    ORDERS_ACTIVE,
    TREATMENT_IN_PROGRESS,
    HANDOFF_PENDING,
    READY_FOR_DISCHARGE,
    CLOSED
}
```

## TransitionPolicyOutcome

```java
public enum TransitionPolicyOutcome {
    ALLOW,
    BLOCK,
    REQUIRE_OVERRIDE,
    REQUIRE_DUAL_APPROVAL
}
```

## OperationalMode

`OperationalMode` is not an encounter state. It is a cross-cutting safety context evaluated during transitions.

```java
public enum OperationalMode {
    NORMAL,
    DEGRADED
}
```

## Recommended Aggregate Root Shape

```java
public final class Encounter {
    private EncounterId id;
    private PatientId patientId;
    private EncounterArchetype archetype;
    private EncounterState state;
    private OperationalModeSnapshot operationalModeSnapshot;
    private boolean closed;
}
```
