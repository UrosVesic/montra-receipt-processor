-- Photos the user attached to a saved receipt (montra-api, two-step presigned upload).
-- Files live in the receipts bucket under attachments/<userId>/<receiptId>/<uuid>.<ext>.
create table montra.receipt_attachments (
    id           uuid primary key default gen_random_uuid(),
    receipt_id   uuid        not null references montra.receipts (id) on delete cascade,
    user_id      text        not null,
    s3_key       text        not null unique,
    content_type text,
    size_bytes   bigint      not null,
    created_at   timestamptz not null default now()
);

create index receipt_attachments_receipt_idx on montra.receipt_attachments (receipt_id, created_at desc);

alter table montra.receipt_attachments enable row level security;
