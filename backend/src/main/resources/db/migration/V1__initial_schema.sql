create table if not exists patients (
    id uuid primary key,
    hospital_number varchar(64) not null unique,
    primary_identifier varchar(128) not null,
    full_name varchar(255) not null,
    normalized_name varchar(255) not null,
    date_of_birth date not null,
    gender varchar(32) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);

create table if not exists encounters (
    id uuid primary key,
    patient_id uuid not null references patients(id),
    archetype varchar(64) not null,
    state varchar(64) not null,
    reason varchar(255) not null,
    department_id varchar(64) not null,
    responsible_user_id varchar(128),
    responsible_role varchar(64),
    last_transition varchar(64) not null,
    business_version bigint not null,
    lock_version bigint not null,
    opened_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);

create table if not exists outbox_events (
    event_id varchar(64) primary key,
    event_type varchar(128) not null,
    source_module varchar(64) not null,
    aggregate_id varchar(64) not null,
    encounter_id varchar(64),
    patient_id varchar(64),
    correlation_id varchar(128) not null,
    actor_id varchar(128) not null,
    actor_role varchar(64) not null,
    operational_mode varchar(32) not null,
    payload text not null,
    created_at timestamp with time zone not null
);

create table if not exists audit_event_ledger (
    event_id varchar(64) primary key,
    event_type varchar(128) not null,
    source_module varchar(64) not null,
    aggregate_id varchar(64) not null,
    encounter_id varchar(64),
    patient_id varchar(64),
    correlation_id varchar(128) not null,
    actor_id varchar(128) not null,
    actor_role varchar(64) not null,
    payload text not null,
    created_at timestamp with time zone not null
);

create table if not exists idempotency_records (
    composite_key varchar(256) primary key,
    endpoint_key varchar(128) not null,
    idempotency_key varchar(128) not null,
    response_body text not null,
    created_at timestamp with time zone not null
);

create table if not exists patient_search_index (
    patient_id uuid primary key,
    hospital_number varchar(64) not null,
    primary_identifier varchar(128) not null,
    full_name varchar(255) not null,
    normalized_name varchar(255) not null,
    date_of_birth date not null,
    gender varchar(32) not null,
    created_at timestamp with time zone not null
);

create table if not exists encounter_worklist (
    encounter_id uuid primary key,
    patient_id uuid not null,
    patient_name varchar(255) not null,
    hospital_number varchar(64) not null,
    state varchar(64) not null,
    archetype varchar(64) not null,
    department_id varchar(64) not null,
    responsible_user_id varchar(128),
    responsible_role varchar(64),
    updated_at timestamp with time zone not null
);

create table if not exists encounter_detail_snapshot (
    encounter_id uuid primary key,
    patient_id uuid not null,
    patient_name varchar(255) not null,
    hospital_number varchar(64) not null,
    state varchar(64) not null,
    archetype varchar(64) not null,
    department_id varchar(64) not null,
    responsible_user_id varchar(128),
    responsible_role varchar(64),
    reason varchar(255) not null,
    last_transition varchar(64) not null,
    encounter_version bigint not null,
    opened_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);

create table if not exists override_requests (
    id uuid primary key,
    encounter_id varchar(64),
    approval_type varchar(64) not null,
    required_roles varchar(255) not null,
    reason varchar(255) not null,
    status varchar(32) not null,
    requested_by varchar(128) not null,
    requested_at timestamp with time zone not null,
    decided_by varchar(128),
    decided_at timestamp with time zone,
    decision_comment varchar(255)
);

create index if not exists idx_patients_normalized_name on patients(normalized_name);
create index if not exists idx_patients_dob on patients(date_of_birth);
create index if not exists idx_patient_search_normalized_name on patient_search_index(normalized_name);
create index if not exists idx_patient_search_dob on patient_search_index(date_of_birth);
create index if not exists idx_encounters_state_department_updated on encounters(state, department_id, updated_at desc);
create index if not exists idx_encounters_patient_id on encounters(patient_id);
create index if not exists idx_encounter_worklist_state_department_updated on encounter_worklist(state, department_id, updated_at desc);
create index if not exists idx_encounter_worklist_responsibility on encounter_worklist(responsible_role, responsible_user_id);
create index if not exists idx_outbox_created on outbox_events(created_at desc);
create index if not exists idx_audit_created on audit_event_ledger(created_at desc);
create index if not exists idx_audit_lookup on audit_event_ledger(encounter_id, event_type, created_at desc);
create index if not exists idx_override_requests_status on override_requests(status, requested_at desc);
