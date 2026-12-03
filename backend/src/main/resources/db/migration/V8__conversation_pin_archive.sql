-- Session management: pin (always on top) and archive (hidden from the default list)
alter table conversations add column if not exists pinned boolean not null default false;
alter table conversations add column if not exists archived boolean not null default false;

create index if not exists idx_conversations_user_pinned on conversations (user_id, conversation_type, pinned desc, updated_at desc);
