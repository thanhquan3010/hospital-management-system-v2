alter table encounter_detail_snapshot add column if not exists handoff_open_order_ids text;
alter table encounter_detail_snapshot add column if not exists handoff_pending_task_ids text;
alter table encounter_detail_snapshot add column if not exists handoff_blockers text;
alter table encounter_detail_snapshot add column if not exists handoff_accept_comment text;
