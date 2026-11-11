-- Receipt data in the shape of the Serbian fiscal system (suf.purs.gov.rs):
--   receipts      <- invoiceRequest + invoiceResult + journal
--   receipt_items <- /specifications items
-- receipt_uploads (V1) tracks processing of each uploaded image and points to the receipt
-- it produced (receipt_uploads.receipt_id). A receipt can also exist without an upload
-- (frontend QR scan), and two uploads of the same receipt point to the same row.

create table montra.receipts (
    id               uuid primary key default gen_random_uuid(),
    user_id          text          not null,
    source           text          not null check (source in ('QR', 'OCR_LLM', 'FRONTEND_QR')),
    status           text          not null check (status in ('COMPLETE', 'NEEDS_REVIEW')),

    -- invoiceRequest
    tax_id           text,                       -- PIB
    business_name    text,
    location_name    text,
    address          text,
    city             text,
    pos_time         timestamptz,
    invoice_type     text          not null default 'NORMAL'
        check (invoice_type in ('NORMAL', 'PROFORMA', 'COPY', 'TRAINING', 'ADVANCE')),
    transaction_type text          not null default 'SALE'
        check (transaction_type in ('SALE', 'REFUND')),
    payments         jsonb         not null default '[]',  -- [{"type":"CARD","amount":149.40}]

    -- invoiceResult
    invoice_number   text,
    total_amount     numeric(14, 2) not null,
    sdc_time         timestamptz,

    -- raw evidence: official journal (QR) or OCR text (fallback)
    journal          text,
    verification_url text,

    category         text,                       -- Jev, later
    created_at       timestamptz   not null default now()
);

-- the same fiscal receipt must not be stored twice for a user (image + frontend QR, re-upload)
create unique index receipts_user_invoice_uq
    on montra.receipts (user_id, invoice_number)
    where invoice_number is not null;

create index receipts_user_pos_time_idx on montra.receipts (user_id, pos_time desc);

create table montra.receipt_items (
    id              uuid primary key default gen_random_uuid(),
    receipt_id      uuid           not null references montra.receipts (id) on delete cascade,
    line_no         int            not null,
    name            text           not null,
    gtin            text,
    quantity        numeric(14, 3) not null,
    unit_price      numeric(14, 2) not null,
    total           numeric(14, 2) not null,
    tax_label       text,
    tax_rate        numeric(5, 2),
    tax_base_amount numeric(14, 2),
    vat_amount      numeric(14, 2),
    category        text,                        -- Jev, later
    unique (receipt_id, line_no)
);

-- processing state of each uploaded image
alter table montra.receipt_uploads
    add column status       text not null default 'RECEIVED'
        check (status in ('RECEIVED', 'PROCESSED', 'FAILED')),
    add column method       text
        check (method in ('QR', 'QR_HEADER_ONLY', 'OCR_LLM')),
    add column error        text,
    add column receipt_id   uuid references montra.receipts (id),
    add column processed_at timestamptz;

alter table montra.receipts enable row level security;
alter table montra.receipt_items enable row level security;
