# 5.1 Patient Identity

Emitting module: `Patient Identity`
Suggested `sourceModule`: `patient`

- No public v1 Spring application events are defined in the current baseline event catalog.
  Package: `<root>.modules.patientidentity.events.api`
  Consumer note: other modules depend on `patientId` in event refs, but this module does not yet publish its own domain events in the approved v1 catalog.
  Design rule: reserve the package now, but do not invent `PatientRegisteredEvent`-style classes until a patient identity event catalog exists.
