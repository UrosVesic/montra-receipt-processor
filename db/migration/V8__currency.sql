-- Currency support: receipts keep their original currency, users pick a display currency,
-- and montra-api converts at read time with NBS middle rates (RSD per unit) cached in fx_rates.

-- existing receipts were all dinars
alter table montra.receipts
    add column currency char(3) not null default 'RSD';

-- currency null = no display currency: amounts are shown in their original currencies
create table montra.user_profiles (
    user_id    text primary key,
    currency   char(3),
    updated_at timestamptz not null default now()
);

-- NBS middle rate (exchange_middle / parity) for the requested date; on weekends/holidays NBS
-- has no rate, so the last valid one is stored under the requested date
create table montra.fx_rates (
    currency     char(3)        not null,
    rate_date    date           not null,
    rsd_per_unit numeric(18, 6) not null,
    primary key (currency, rate_date)
);

alter table montra.user_profiles enable row level security;
alter table montra.fx_rates enable row level security;
