-- every receipt must have an invoice number (dedupe key per user)
alter table montra.receipts alter column invoice_number set not null;

drop index montra.receipts_user_invoice_uq;
create unique index receipts_user_invoice_uq on montra.receipts (user_id, invoice_number);
