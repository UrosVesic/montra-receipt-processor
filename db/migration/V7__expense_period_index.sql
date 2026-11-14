-- montra-api's GET /expenses filters and sorts a user's receipts by purchase time, which is
-- coalesce(pos_time, created_at); the index expression must match the query text exactly.
create index receipts_user_purchase_time_idx
    on montra.receipts (user_id, (coalesce(pos_time, created_at)) desc);

-- not used by any query in montra-api or the receipt processor
drop index montra.receipts_user_pos_time_idx;
drop index montra.receipt_attachments_user_idx;
