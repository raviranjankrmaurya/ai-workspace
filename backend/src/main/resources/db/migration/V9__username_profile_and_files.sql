-- Unique public handle, plus the profile memory the model reads on every request
alter table users add column if not exists username varchar(32);
alter table users add column if not exists profession varchar(120);
alter table users add column if not exists about text;
alter table users add column if not exists instructions text;

-- Backfill: local part of the email, made unique with a numeric suffix.
update users set username = lower(regexp_replace(split_part(email, '@', 1), '[^a-zA-Z0-9_]', '', 'g'))
 where username is null;

update users set username = 'user_' || left(id::text, 8) where username is null or length(username) < 3;

with ranked as (
    select id, username, row_number() over (partition by username order by created_at) as rn
      from users
)
update users u set username = r.username || '_' || r.rn
  from ranked r
 where u.id = r.id and r.rn > 1;

create unique index if not exists uq_users_username on users (lower(username));

-- Uploaded files: chat attachments and, later, project documents
create table if not exists uploaded_files (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    filename varchar(255) not null,
    content_type varchar(120) not null,
    size_bytes bigint not null,
    storage_key varchar(400) not null,
    extracted_text text,
    created_at timestamptz not null default now()
);

create index if not exists idx_uploaded_files_user on uploaded_files (user_id, created_at desc);
