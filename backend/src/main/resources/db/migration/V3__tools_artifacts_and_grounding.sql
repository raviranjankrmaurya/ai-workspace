-- Grounded chat reuses search sessions per message, artifacts store generated documents.

alter table search_sessions drop constraint if exists search_sessions_conversation_id_key;
alter table search_sessions add column if not exists message_id uuid;
create index if not exists idx_search_sessions_conversation on search_sessions (conversation_id, created_at desc);

alter table search_results add column if not exists thumbnail_url varchar(1000);
alter table search_results add column if not exists media_url varchar(2000);

-- tool executions may be triggered outside a conversation (CLI, tools API)
alter table tool_executions alter column conversation_id drop not null;

create table artifacts (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    conversation_id uuid references conversations (id) on delete cascade,
    message_id uuid references messages (id) on delete set null,
    kind varchar(20) not null,
    title varchar(300) not null,
    file_name varchar(300) not null,
    mime_type varchar(160) not null,
    size_bytes bigint not null,
    storage_key varchar(400) not null unique,
    preview_html text,
    created_at timestamptz not null
);
create index idx_artifacts_conversation on artifacts (conversation_id, created_at);
create index idx_artifacts_user on artifacts (user_id, created_at desc);
