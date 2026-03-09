alter table encounters add column if not exists handoff_summary text;
alter table encounters add column if not exists handoff_target_department_id varchar(64);
alter table encounters add column if not exists handoff_target_role varchar(64);
alter table encounters add column if not exists handoff_requested_at timestamp with time zone;

alter table encounter_detail_snapshot add column if not exists handoff_summary text;
alter table encounter_detail_snapshot add column if not exists handoff_target_department_id varchar(64);
alter table encounter_detail_snapshot add column if not exists handoff_target_role varchar(64);
alter table encounter_detail_snapshot add column if not exists handoff_requested_at timestamp with time zone;
