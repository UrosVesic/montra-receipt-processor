-- The wall-clock time printed on the receipt, in the zone where it was bought. Months and FX
-- dates are taken from it, so a receipt keeps its date wherever it is viewed from.
-- pos_time stays the exact instant (null when unknown).
alter table montra.receipts
    add column purchase_local timestamp;

-- existing receipts were all bought in Serbia
update montra.receipts
   set purchase_local = coalesce(pos_time, created_at) at time zone 'Europe/Belgrade';

alter table montra.receipts
    alter column purchase_local set not null;

-- montra-api's GET /expenses filters and sorts by purchase_local
create index receipts_user_purchase_local_idx
    on montra.receipts (user_id, purchase_local desc);

drop index montra.receipts_user_purchase_time_idx;
