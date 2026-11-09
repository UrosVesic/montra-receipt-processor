-- Flyway creates the schema (flyway.toml: schemas = ["montra"]); kept here so the script
-- also works when run by hand.
create schema if not exists montra;

create table montra.receipt_uploads (
    id          uuid primary key default gen_random_uuid(),
    user_id     text        not null,
    file_id     text        not null,
    bucket      text        not null,
    s3_key      text        not null unique,
    size_bytes  bigint,
    received_at timestamptz not null default now()
);

-- the montra schema isn't exposed by Supabase's Data API; RLS is a second safety net
alter table montra.receipt_uploads enable row level security;
