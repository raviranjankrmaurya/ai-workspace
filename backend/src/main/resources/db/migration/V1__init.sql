-- AI Workspace core schema
create table users (
    id uuid primary key,
    email varchar(320) not null unique,
    password_hash varchar(200) not null,
    display_name varchar(120) not null,
    role varchar(20) not null default 'USER',
    default_model_key varchar(120),
    theme varchar(16) not null default 'system',
    created_at timestamptz not null,
    updated_at timestamptz not null
);

create table refresh_tokens (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    token_hash varchar(128) not null unique,
    expires_at timestamptz not null,
    revoked boolean not null default false,
    created_at timestamptz not null
);
create index idx_refresh_tokens_user on refresh_tokens (user_id);

create table model_providers (
    id uuid primary key,
    provider_key varchar(60) not null unique,
    display_name varchar(120) not null,
    enabled boolean not null default true
);

create table model_configurations (
    id uuid primary key,
    provider_id uuid not null references model_providers (id) on delete cascade,
    model_key varchar(120) not null unique,
    display_name varchar(160) not null,
    context_window integer not null,
    max_output_tokens integer not null,
    input_cost_per_million numeric(10, 4),
    output_cost_per_million numeric(10, 4),
    capabilities varchar(200),
    tier varchar(20) not null default 'BALANCED',
    supports_streaming boolean not null default true,
    supports_tools boolean not null default false,
    is_default boolean not null default false,
    enabled boolean not null default true
);
create index idx_model_configurations_provider on model_configurations (provider_id);

create table conversations (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    conversation_type varchar(20) not null,
    title varchar(300) not null,
    model_key varchar(120),
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint chk_conversation_type check (conversation_type in ('AI_CHAT', 'AI_SEARCH'))
);
create index idx_conversations_user_type_updated on conversations (user_id, conversation_type, updated_at desc);
create index idx_conversations_user_updated on conversations (user_id, updated_at desc);

create table messages (
    id uuid primary key,
    conversation_id uuid not null references conversations (id) on delete cascade,
    role varchar(20) not null,
    content text not null default '',
    model_key varchar(120),
    status varchar(20) not null default 'COMPLETE',
    input_tokens integer,
    output_tokens integer,
    finish_reason varchar(60),
    error_message varchar(500),
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint chk_message_role check (role in ('USER', 'ASSISTANT', 'SYSTEM'))
);
create index idx_messages_conversation_created on messages (conversation_id, created_at);

create table search_sessions (
    id uuid primary key,
    conversation_id uuid not null unique references conversations (id) on delete cascade,
    user_id uuid not null references users (id) on delete cascade,
    query varchar(2000) not null,
    provider varchar(60) not null,
    status varchar(20) not null default 'RUNNING',
    result_count integer not null default 0,
    latency_ms bigint,
    related_questions text,
    created_at timestamptz not null,
    completed_at timestamptz
);
create index idx_search_sessions_user on search_sessions (user_id);

create table search_results (
    id uuid primary key,
    search_session_id uuid not null references search_sessions (id) on delete cascade,
    position integer not null,
    title varchar(500) not null,
    url varchar(2000) not null,
    domain varchar(255) not null,
    snippet text,
    published_at varchar(80),
    favicon_url varchar(500),
    relevance_score double precision,
    retrieved_at timestamptz not null,
    constraint uq_search_result_position unique (search_session_id, position)
);
create index idx_search_results_session on search_results (search_session_id, position);

create table citations (
    id uuid primary key,
    message_id uuid not null references messages (id) on delete cascade,
    search_result_id uuid not null references search_results (id) on delete cascade,
    marker_index integer not null,
    created_at timestamptz not null,
    constraint uq_citation_marker unique (message_id, search_result_id, marker_index)
);
create index idx_citations_message on citations (message_id);

create table tool_executions (
    id uuid primary key,
    conversation_id uuid not null references conversations (id) on delete cascade,
    message_id uuid references messages (id) on delete set null,
    tool_name varchar(80) not null,
    status varchar(20) not null,
    input_summary varchar(500),
    output_summary varchar(500),
    latency_ms bigint,
    error_message varchar(500),
    created_at timestamptz not null
);
create index idx_tool_executions_conversation on tool_executions (conversation_id, created_at);
