create table if not exists handoffs (
    handoff_id uuid primary key,
    encounter_id uuid not null references encounters(id),
    target_role varchar(64) not null,
    target_user_id varchar(128),
    urgency varchar(32) not null,
    clinical_summary text not null,
    open_order_ids text,
    pending_task_ids text,
    blockers text,
    requested_at timestamp with time zone not null,
    timeout_at timestamp with time zone not null,
    accepted_at timestamp with time zone,
    accepted_by varchar(128),
    accept_comment text,
    status varchar(32) not null
);

create table if not exists tasks (
    id uuid primary key,
    encounter_id uuid not null references encounters(id),
    handoff_id uuid,
    type varchar(64) not null,
    status varchar(32) not null,
    priority varchar(32) not null,
    assignee_role varchar(64),
    assignee_user_id varchar(128),
    title varchar(255) not null,
    description text not null,
    gate_ids text,
    blocking_codes text,
    dedupe_key varchar(255) not null unique,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null,
    completed_at timestamp with time zone,
    cancelled_at timestamp with time zone
);

alter table encounters add column if not exists discharge_note_completed boolean default false not null;
alter table encounters add column if not exists follow_up_instructions_present boolean default false not null;
alter table encounters add column if not exists prescription_reviewed boolean default false not null;
alter table encounters add column if not exists lab_results_reviewed boolean default false not null;
alter table encounters add column if not exists patient_identity_verified boolean default false not null;
alter table encounters add column if not exists ready_at timestamp with time zone;
alter table encounters add column if not exists closed_at timestamp with time zone;
alter table encounters add column if not exists closure_summary text;
alter table encounters add column if not exists final_disposition varchar(64);

alter table encounter_worklist add column if not exists handoff_id uuid;
alter table encounter_worklist add column if not exists handoff_target_role varchar(64);
alter table encounter_worklist add column if not exists handoff_target_user_id varchar(128);
alter table encounter_worklist add column if not exists handoff_urgency varchar(32);
alter table encounter_worklist add column if not exists handoff_status varchar(32);
alter table encounter_worklist add column if not exists ready_at timestamp with time zone;

alter table encounter_detail_snapshot add column if not exists handoff_id uuid;
alter table encounter_detail_snapshot add column if not exists handoff_target_user_id varchar(128);
alter table encounter_detail_snapshot add column if not exists handoff_urgency varchar(32);
alter table encounter_detail_snapshot add column if not exists handoff_status varchar(32);
alter table encounter_detail_snapshot add column if not exists handoff_clinical_summary text;
alter table encounter_detail_snapshot add column if not exists handoff_timeout_at timestamp with time zone;
alter table encounter_detail_snapshot add column if not exists handoff_accepted_at timestamp with time zone;
alter table encounter_detail_snapshot add column if not exists handoff_accepted_by varchar(128);
alter table encounter_detail_snapshot add column if not exists discharge_note_completed boolean default false not null;
alter table encounter_detail_snapshot add column if not exists follow_up_instructions_present boolean default false not null;
alter table encounter_detail_snapshot add column if not exists prescription_reviewed boolean default false not null;
alter table encounter_detail_snapshot add column if not exists lab_results_reviewed boolean default false not null;
alter table encounter_detail_snapshot add column if not exists patient_identity_verified boolean default false not null;
alter table encounter_detail_snapshot add column if not exists ready_at timestamp with time zone;
alter table encounter_detail_snapshot add column if not exists closed_at timestamp with time zone;
alter table encounter_detail_snapshot add column if not exists closure_summary text;
alter table encounter_detail_snapshot add column if not exists final_disposition varchar(64);

create index if not exists idx_handoffs_encounter_status on handoffs(encounter_id, status, requested_at desc);
create index if not exists idx_handoffs_target_user_status on handoffs(target_user_id, status, requested_at desc);
create index if not exists idx_handoffs_target_role_status on handoffs(target_role, status, requested_at desc);
create index if not exists idx_tasks_encounter_status on tasks(encounter_id, status, created_at desc);
create index if not exists idx_tasks_handoff_status on tasks(handoff_id, status, created_at desc);
create index if not exists idx_tasks_assignee_user_status on tasks(assignee_user_id, status, created_at desc);
create index if not exists idx_tasks_assignee_role_status on tasks(assignee_role, status, created_at desc);
