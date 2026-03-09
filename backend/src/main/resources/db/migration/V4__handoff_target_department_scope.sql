alter table handoffs add column if not exists target_department_id varchar(64);

alter table encounter_worklist add column if not exists handoff_target_department_id varchar(64);
alter table encounter_detail_snapshot add column if not exists handoff_target_department_id varchar(64);

create index if not exists idx_handoffs_target_role_department_status
    on handoffs(target_role, target_department_id, status, requested_at desc);

create index if not exists idx_encounter_worklist_handoff_target_scope
    on encounter_worklist(handoff_target_role, handoff_target_department_id, updated_at desc);
