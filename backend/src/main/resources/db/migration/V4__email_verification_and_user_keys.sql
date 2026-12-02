-- Email verification + per-user (BYOK) provider keys

alter table users add column if not exists email_verified boolean not null default false;
alter table users add column if not exists verification_token_hash varchar(128);
alter table users add column if not exists verification_expires_at timestamptz;
alter table users add column if not exists verification_sent_at timestamptz;

create table user_provider_keys (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    provider_key varchar(60) not null,
    encrypted_key text not null,
    key_hint varchar(16) not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    last_used_at timestamptz,
    constraint uq_user_provider unique (user_id, provider_key)
);
create index idx_user_provider_keys_user on user_provider_keys (user_id);
