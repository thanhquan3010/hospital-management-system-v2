package com.hms.tasks.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.shared.domain.event.DomainEvent;
import com.hms.shared.domain.event.StoredDomainEventNotification;
import com.hms.tasks.domain.TaskEntity;
import com.hms.tasks.domain.TaskPriority;
import com.hms.tasks.domain.TaskStatus;
import com.hms.tasks.domain.TaskType;
import com.hms.tasks.infrastructure.TaskRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class TaskPolicyListener {
    private final TaskRepository taskRepository;
    private final Clock clock;

    public TaskPolicyListener(TaskRepository taskRepository, Clock clock) {
        this.taskRepository = taskRepository;
        this.clock = clock;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onDomainEvent(StoredDomainEventNotification notification) {
        DomainEvent domainEvent = notification.domainEvent();
        switch (domainEvent.eventType()) {
            case "HandoffPending" -> createHandoffAcceptanceTask(domainEvent);
            case "HandoffAccepted" -> completeHandoffAcceptanceTask(domainEvent);
            case "DischargeBlocked" -> createDischargeBlockerTask(domainEvent);
            case "EncounterReadyForDischarge" -> completeDischargeBlockerTasks(domainEvent);
            case "EncounterClosed" -> cancelOpenEncounterTasks(domainEvent);
            default -> {
            }
        }
    }

    private void createHandoffAcceptanceTask(DomainEvent domainEvent) {
        String handoffId = stringValue(domainEvent.payload().get("handoffId"));
        if (handoffId == null) {
            return;
        }

        String dedupeKey = "handoff-acceptance|" + handoffId;
        if (taskRepository.findByDedupeKey(dedupeKey).isPresent()) {
            return;
        }

        String urgency = stringValue(domainEvent.payload().get("urgency"));
        Instant now = clock.instant();
        taskRepository.save(new TaskEntity(
                UUID.randomUUID(),
                UUID.fromString(domainEvent.encounterId()),
                UUID.fromString(handoffId),
                TaskType.HANDOFF_ACCEPTANCE.name(),
                TaskStatus.OPEN.name(),
                ("CRITICAL".equals(urgency) ? TaskPriority.CRITICAL : TaskPriority.HIGH).name(),
                stringValue(domainEvent.payload().get("targetRole")),
                stringValue(domainEvent.payload().get("targetUserId")),
                "Accept clinical handoff",
                stringValue(domainEvent.payload().get("clinicalSummary")),
                null,
                null,
                dedupeKey,
                now,
                now,
                null,
                null
        ));
    }

    private void completeHandoffAcceptanceTask(DomainEvent domainEvent) {
        String handoffId = stringValue(domainEvent.payload().get("handoffId"));
        if (handoffId == null) {
            return;
        }

        taskRepository.findByHandoffIdAndTypeAndStatus(
                        UUID.fromString(handoffId),
                        TaskType.HANDOFF_ACCEPTANCE.name(),
                        TaskStatus.OPEN.name()
                )
                .ifPresent(task -> {
                    task.complete(clock.instant());
                    taskRepository.save(task);
                });
    }

    private void createDischargeBlockerTask(DomainEvent domainEvent) {
        List<String> gateIds = stringList(domainEvent.payload().get("gateIds"));
        if (gateIds.isEmpty()) {
            return;
        }

        String dedupeKey = "discharge-block|" + domainEvent.encounterId()
                + "|" + stringValue(domainEvent.payload().get("encounterVersion"))
                + "|" + String.join("|", gateIds.stream().sorted(Comparator.naturalOrder()).toList());
        if (taskRepository.findByDedupeKey(dedupeKey).isPresent()) {
            return;
        }

        List<String> blockingCodes = stringList(domainEvent.payload().get("blockingCodes"));
        Instant now = clock.instant();
        taskRepository.save(new TaskEntity(
                UUID.randomUUID(),
                UUID.fromString(domainEvent.encounterId()),
                null,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name(),
                TaskPriority.HIGH.name(),
                domainEvent.role().name(),
                domainEvent.actorId(),
                "Resolve discharge blockers",
                blockingCodes.isEmpty() ? "Discharge gates are still blocked." : String.join(", ", blockingCodes),
                String.join("||", gateIds),
                blockingCodes.isEmpty() ? null : String.join("||", blockingCodes),
                dedupeKey,
                now,
                now,
                null,
                null
        ));
    }

    private void completeDischargeBlockerTasks(DomainEvent domainEvent) {
        taskRepository.findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                        UUID.fromString(domainEvent.encounterId()),
                        TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                        TaskStatus.OPEN.name()
                )
                .forEach(task -> {
                    task.complete(clock.instant());
                    taskRepository.save(task);
                });
    }

    private void cancelOpenEncounterTasks(DomainEvent domainEvent) {
        taskRepository.findByEncounterIdAndStatusOrderByCreatedAtDesc(
                        UUID.fromString(domainEvent.encounterId()),
                        TaskStatus.OPEN.name()
                )
                .forEach(task -> {
                    task.cancel(clock.instant());
                    taskRepository.save(task);
                });
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    @SuppressWarnings("unchecked")
    private List<String> stringList(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        if (value instanceof Object[] array) {
            return java.util.Arrays.stream(array).map(String::valueOf).toList();
        }
        if (value instanceof String string && !string.isBlank()) {
            return List.of(string);
        }
        return List.of();
    }
}
