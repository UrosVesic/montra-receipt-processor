-- One table for every receipt file in S3:
--   SCAN  - an image uploaded to be read by OCR + LLM (receipt processor). receipt_id is set once
--           processing produced (or matched) a receipt; it stays null while RECEIVED or when FAILED.
--   PHOTO - a photo the user attached to an existing receipt (montra-api, two-step upload).
-- The photo shown for a receipt is simply its newest file of either kind.

alter table montra.receipt_attachments
    alter column receipt_id drop not null,
    alter column size_bytes drop not null,
    add column bucket       text,
    add column kind         text,
    add column status       text,
    add column method       text check (method in ('OCR_LLM')),
    add column error        text,
    add column processed_at timestamptz;

-- existing rows all came from the attachment flow
update montra.receipt_attachments
set kind = 'PHOTO', status = 'ATTACHED', bucket = 'montra-receipts-288761758415';

insert into montra.receipt_attachments (
    user_id, receipt_id, s3_key, bucket, size_bytes, kind, status, method, error, created_at, processed_at)
select user_id, receipt_id, s3_key, bucket, size_bytes, 'SCAN', status,
       case when method = 'OCR_LLM' then method end, error, received_at, processed_at
from montra.receipt_uploads
on conflict (s3_key) do nothing;

alter table montra.receipt_attachments
    alter column bucket set not null,
    alter column kind set not null,
    alter column status set not null,
    add constraint receipt_attachments_kind_check check (kind in ('SCAN', 'PHOTO')),
    add constraint receipt_attachments_status_check
        check (status in ('RECEIVED', 'PROCESSED', 'FAILED', 'ATTACHED')),
    -- a photo is always attached to a receipt; only scans go through processing states
    add constraint receipt_attachments_kind_status_check check (
        (kind = 'PHOTO' and status = 'ATTACHED' and receipt_id is not null)
        or (kind = 'SCAN' and status in ('RECEIVED', 'PROCESSED', 'FAILED'))
    );

create index receipt_attachments_user_idx on montra.receipt_attachments (user_id, created_at desc);

drop table montra.receipt_uploads;
