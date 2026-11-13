-- A photo row is now created PENDING when montra-api hands out the presigned PUT, and flipped to
-- ATTACHED by the S3 ObjectCreated event once the file really exists. Only ATTACHED photos are shown.
alter table montra.receipt_attachments
    drop constraint receipt_attachments_status_check,
    drop constraint receipt_attachments_kind_status_check;

alter table montra.receipt_attachments
    add constraint receipt_attachments_status_check
        check (status in ('RECEIVED', 'PROCESSED', 'FAILED', 'PENDING', 'ATTACHED')),
    add constraint receipt_attachments_kind_status_check check (
        (kind = 'PHOTO' and status in ('PENDING', 'ATTACHED') and receipt_id is not null)
        or (kind = 'SCAN' and status in ('RECEIVED', 'PROCESSED', 'FAILED'))
    );
