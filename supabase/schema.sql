-- DuitFlow Pro Supabase Schema with Row Level Security (RLS)
-- Each authenticated user accesses only their own rows via (select auth.uid()) = user_id

-- 1. Accounts
create table if not exists public.accounts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null,
  type text not null check (type in ('CASH', 'BANK', 'CARD')),
  balance numeric(14, 2) not null default 0,
  color_hex text not null default '#10B981',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_accounts_user_id on public.accounts(user_id);

alter table public.accounts enable row level security;

create policy "accounts_select_own" on public.accounts
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "accounts_insert_own" on public.accounts
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "accounts_update_own" on public.accounts
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "accounts_delete_own" on public.accounts
  for delete to authenticated
  using ((select auth.uid()) = user_id);

-- 2. Transactions
create table if not exists public.transactions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  title text not null,
  amount numeric(14, 2) not null check (amount >= 0),
  type text not null check (type in ('EXPENSE', 'INCOME')),
  category text not null,
  subcategory text not null default '',
  account_id uuid null,
  account_name text not null default '',
  date date not null,
  icon text not null default 'receipt',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_transactions_user_id on public.transactions(user_id);
create index if not exists idx_transactions_user_date on public.transactions(user_id, date desc);

alter table public.transactions enable row level security;

create policy "transactions_select_own" on public.transactions
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "transactions_insert_own" on public.transactions
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "transactions_update_own" on public.transactions
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "transactions_delete_own" on public.transactions
  for delete to authenticated
  using ((select auth.uid()) = user_id);

-- 3. Categories
create table if not exists public.categories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null,
  type text not null check (type in ('EXPENSE', 'INCOME')),
  icon text not null default 'category',
  subs_json text not null default '[]',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_categories_user_id on public.categories(user_id);

alter table public.categories enable row level security;

create policy "categories_select_own" on public.categories
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "categories_insert_own" on public.categories
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "categories_update_own" on public.categories
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "categories_delete_own" on public.categories
  for delete to authenticated
  using ((select auth.uid()) = user_id);

-- 4. Goals (starts completely empty)
create table if not exists public.goals (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null,
  target_amount numeric(14, 2) not null check (target_amount > 0),
  saved_amount numeric(14, 2) not null default 0 check (saved_amount >= 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_goals_user_id on public.goals(user_id);

alter table public.goals enable row level security;

create policy "goals_select_own" on public.goals
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "goals_insert_own" on public.goals
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "goals_update_own" on public.goals
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "goals_delete_own" on public.goals
  for delete to authenticated
  using ((select auth.uid()) = user_id);

-- 5. Commitments (starts completely empty)
create table if not exists public.commitments (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
  name text not null,
  amount numeric(14, 2) not null check (amount >= 0),
  billing_day integer not null check (billing_day between 1 and 31),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_commitments_user_id on public.commitments(user_id);

alter table public.commitments enable row level security;

create policy "commitments_select_own" on public.commitments
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "commitments_insert_own" on public.commitments
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "commitments_update_own" on public.commitments
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "commitments_delete_own" on public.commitments
  for delete to authenticated
  using ((select auth.uid()) = user_id);

-- 6. User Settings
create table if not exists public.user_settings (
  user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
  daily_limit numeric(14, 2) not null default 100.00 check (daily_limit >= 0),
  alloc_needs integer not null default 50 check (alloc_needs between 0 and 100),
  alloc_wants integer not null default 30 check (alloc_wants between 0 and 100),
  alloc_invest integer not null default 20 check (alloc_invest between 0 and 100),
  week_start text not null default 'MON' check (week_start in ('SUN', 'MON')),
  updated_at timestamptz not null default now()
);

alter table public.user_settings enable row level security;

create policy "user_settings_select_own" on public.user_settings
  for select to authenticated
  using ((select auth.uid()) = user_id);

create policy "user_settings_insert_own" on public.user_settings
  for insert to authenticated
  with check ((select auth.uid()) = user_id);

create policy "user_settings_update_own" on public.user_settings
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

create policy "user_settings_delete_own" on public.user_settings
  for delete to authenticated
  using ((select auth.uid()) = user_id);
