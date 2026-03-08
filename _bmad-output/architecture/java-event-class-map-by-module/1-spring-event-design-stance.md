# 1. Spring Event Design Stance

1. Publish plain immutable Java event objects through Spring `ApplicationEventPublisher`; do not extend Spring `ApplicationEvent`.
2. Keep the full event envelope on a shared base type so every published event is audit-ready at emission time.
3. Put concrete published event classes in the emitting module package, not in a generic shared dump package.
4. Keep abstract base event types in a small shared kernel because several modules share the same reference patterns.
5. Use `@TransactionalEventListener(phase = AFTER_COMMIT)` for cross-module reactions so downstream modules only react to committed state.
6. Keep the serialized `eventType` exactly aligned to the catalog names such as `EncounterOpened` and `TaskEscalated`.
