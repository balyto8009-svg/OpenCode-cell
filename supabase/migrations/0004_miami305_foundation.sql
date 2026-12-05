-- Miami305 → app actual: fundaciones de dominio que faltaban.
-- Ejecutar después de 0001_init.sql, 0002_operations_sync.sql y 0003_storage.sql.
--
-- Esta migración NO importa datos reales. Solo crea catálogos, módulos y
-- columnas. El seed de provincias es un catálogo público de Cuba.
--
-- Las políticas RLS `dev_all` son temporales, igual que en 0002. Antes de
-- producción deben sustituirse por políticas por rol.

begin;

-- =========================
-- Personal / roles
-- =========================
-- `auth_user_id` se enlaza a auth.users cuando se active Supabase Auth.
-- No se declara FK para que la migración también funcione en PostgreSQL local.

create table if not exists public.staff (
  id uuid primary key default gen_random_uuid(),
  auth_user_id uuid unique,
  full_name text not null,
  email text,
  role text not null default 'empleado'
    check (role in ('admin', 'supervisor', 'empleado', 'holguin', 'mensajero', 'cliente')),
  extra_roles text[] not null default '{}',
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_staff_role on public.staff(role);
create index if not exists idx_staff_auth_user on public.staff(auth_user_id);

-- =========================
-- Catálogos geográficos
-- =========================

create table if not exists public.provinces (
  id uuid primary key default gen_random_uuid(),
  code text not null unique,
  name text not null,
  shipping_cost_usd numeric(10,2) not null default 0
    check (shipping_cost_usd >= 0),
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create table if not exists public.municipalities (
  id uuid primary key default gen_random_uuid(),
  province_id uuid not null references public.provinces(id) on delete cascade,
  code text not null,
  name text not null,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  unique (province_id, code)
);

create index if not exists idx_municipalities_province on public.municipalities(province_id);
create index if not exists idx_municipalities_name on public.municipalities(name);

-- =========================
-- Tasas de cambio
-- =========================

create table if not exists public.exchange_rates (
  id uuid primary key default gen_random_uuid(),
  source text not null default 'eltoque',
  rate_cup_per_usd numeric(14,4) not null check (rate_cup_per_usd > 0),
  effective_at timestamptz not null default now(),
  active boolean not null default true,
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  unique (source, effective_at)
);

create index if not exists idx_exchange_rates_active on public.exchange_rates(source, active, effective_at desc);

-- =========================
-- Paquetes: campos de Miami305
-- =========================

alter table public.packages
  add column if not exists barcode text,
  add column if not exists declared_value numeric(10,2)
    check (declared_value is null or declared_value >= 0),
  add column if not exists observations text;

create unique index if not exists idx_packages_barcode
  on public.packages(barcode)
  where barcode is not null;

-- =========================
-- Facturas: estado, pagos y ajustes
-- =========================

alter table public.invoices
  add column if not exists status text not null default 'pending'
    check (status in ('pending', 'partial', 'paid', 'cancelled')),
  add column if not exists payment_method text,
  add column if not exists payment_reference text,
  add column if not exists paid_at timestamptz,
  add column if not exists discount_amount numeric(10,2) not null default 0
    check (discount_amount >= 0),
  add column if not exists tax_amount numeric(10,2) not null default 0
    check (tax_amount >= 0),
  add column if not exists cancelled_at timestamptz,
  add column if not exists cancellation_reason text;

create table if not exists public.invoice_payments (
  id uuid primary key default gen_random_uuid(),
  invoice_id uuid not null references public.invoices(id) on delete cascade,
  amount numeric(10,2) not null check (amount > 0),
  method text,
  reference text,
  paid_at timestamptz not null default now(),
  received_by uuid references public.staff(id) on delete set null,
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_invoice_payments_invoice on public.invoice_payments(invoice_id);

-- =========================
-- Bultos: vuelo y control de peso
-- =========================

alter table public.bags
  add column if not exists airline text,
  add column if not exists flight_number text,
  add column if not exists departure_at timestamptz,
  add column if not exists arrival_at timestamptz,
  add column if not exists max_weight_kg numeric(6,2) not null default 50
    check (max_weight_kg > 0),
  add column if not exists sealed_by uuid references public.staff(id) on delete set null,
  add column if not exists received_by uuid references public.staff(id) on delete set null;

-- =========================
-- Entregas: mensajero e intentos
-- =========================

alter table public.deliveries
  add column if not exists delivery_person_id uuid references public.staff(id) on delete set null,
  add column if not exists delivered_to text,
  add column if not exists attempts integer not null default 0
    check (attempts >= 0),
  add column if not exists failure_reason text,
  add column if not exists delivered_by uuid references public.staff(id) on delete set null;

-- =========================
-- Remesas
-- =========================

create table if not exists public.remittances (
  id uuid primary key default gen_random_uuid(),
  code text not null unique,
  customer_id uuid not null references public.customers(id),
  recipient_id uuid not null references public.recipients(id),
  amount_usd numeric(10,2) not null check (amount_usd >= 0),
  fee_percent numeric(5,2) not null default 15
    check (fee_percent >= 0 and fee_percent <= 100),
  fee_usd numeric(10,2) not null default 0 check (fee_usd >= 0),
  total_usd numeric(10,2) not null default 0 check (total_usd >= 0),
  status text not null default 'requested'
    check (status in ('requested', 'paid', 'in_transit', 'out_for_delivery', 'delivered', 'cancelled')),
  payment_method text,
  payment_reference text,
  delivery_currency text not null default 'CUP'
    check (delivery_currency in ('CUP', 'USD', 'MLC')),
  exchange_rate numeric(14,4) check (exchange_rate is null or exchange_rate > 0),
  delivered_amount numeric(14,2) check (delivered_amount is null or delivered_amount >= 0),
  requested_by uuid references public.staff(id) on delete set null,
  confirmed_by uuid references public.staff(id) on delete set null,
  delivered_by uuid references public.staff(id) on delete set null,
  confirmed_at timestamptz,
  delivered_at timestamptz,
  delivery_photo_path text,
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_remittances_customer on public.remittances(customer_id);
create index if not exists idx_remittances_recipient on public.remittances(recipient_id);
create index if not exists idx_remittances_status on public.remittances(status);

-- =========================
-- Combos
-- =========================

create table if not exists public.combos (
  id uuid primary key default gen_random_uuid(),
  name text not null unique,
  description text,
  price_usd numeric(10,2) not null default 0 check (price_usd >= 0),
  photo_path text,
  active boolean not null default true,
  parent_combo_id uuid references public.combos(id) on delete set null,
  created_by uuid references public.staff(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create table if not exists public.combo_items (
  id uuid primary key default gen_random_uuid(),
  combo_id uuid not null references public.combos(id) on delete cascade,
  name text not null,
  quantity integer not null default 1 check (quantity > 0),
  unit text not null default 'u'
    check (unit in ('u', 'lb', 'kg', 'oz', 'l', 'ml', 'paquete')),
  note text,
  in_stock boolean not null default false,
  purchased boolean not null default false,
  purchase_price_usd numeric(10,2) check (purchase_price_usd is null or purchase_price_usd >= 0),
  purchase_price_cup numeric(14,2) check (purchase_price_cup is null or purchase_price_cup >= 0),
  purchased_by uuid references public.staff(id) on delete set null,
  purchased_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_combo_items_combo on public.combo_items(combo_id);

create table if not exists public.combo_orders (
  id uuid primary key default gen_random_uuid(),
  code text not null unique,
  combo_id uuid not null references public.combos(id),
  customer_id uuid not null references public.customers(id),
  recipient_id uuid not null references public.recipients(id),
  price_usd numeric(10,2) not null default 0 check (price_usd >= 0),
  status text not null default 'requested'
    check (status in ('requested', 'confirmed', 'purchasing', 'purchased', 'out_for_delivery', 'delivered', 'cancelled')),
  purchase_cost_usd numeric(10,2) not null default 0
    check (purchase_cost_usd >= 0),
  purchase_cost_cup numeric(14,2) not null default 0
    check (purchase_cost_cup >= 0),
  purchase_note text,
  payment_method text,
  payment_reference text,
  requested_by uuid references public.staff(id) on delete set null,
  confirmed_by uuid references public.staff(id) on delete set null,
  purchased_by uuid references public.staff(id) on delete set null,
  delivered_by uuid references public.staff(id) on delete set null,
  confirmed_at timestamptz,
  purchased_at timestamptz,
  delivered_at timestamptz,
  delivery_photo_path text,
  partial_delivery_photo_path text,
  delivery_note text,
  is_custom boolean not null default false,
  inherited_from_id uuid references public.combo_orders(id) on delete set null,
  pending_products jsonb not null default '[]'::jsonb
    check (jsonb_typeof(pending_products) = 'array'),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_combo_orders_combo on public.combo_orders(combo_id);
create index if not exists idx_combo_orders_customer on public.combo_orders(customer_id);
create index if not exists idx_combo_orders_recipient on public.combo_orders(recipient_id);
create index if not exists idx_combo_orders_status on public.combo_orders(status);

-- =========================
-- Tracking público
-- =========================

create table if not exists public.tracking_events (
  id uuid primary key default gen_random_uuid(),
  package_id uuid not null references public.packages(id) on delete cascade,
  type text not null
    check (type in ('creacion', 'recibido', 'consolidado', 'en_transito', 'llegada_cuba', 'en_reparto', 'entregado', 'incidencia')),
  description text,
  location text,
  latitude double precision check (latitude is null or (latitude >= -90 and latitude <= 90)),
  longitude double precision check (longitude is null or (longitude >= -180 and longitude <= 180)),
  photo_path text,
  created_by uuid references public.staff(id) on delete set null,
  occurred_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_tracking_events_package on public.tracking_events(package_id, occurred_at desc);

-- =========================
-- Notificaciones internas
-- =========================

create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  staff_id uuid references public.staff(id) on delete cascade,
  role text check (role is null or role in ('admin', 'supervisor', 'empleado', 'holguin', 'mensajero', 'cliente')),
  title text not null,
  message text not null,
  type text not null default 'info'
    check (type in ('info', 'success', 'warning', 'danger')),
  url text,
  read_at timestamptz,
  data jsonb,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  server_updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  check (staff_id is not null or role is not null)
);

create index if not exists idx_notifications_staff on public.notifications(staff_id, read_at);
create index if not exists idx_notifications_role on public.notifications(role, read_at);

-- =========================
-- Configuración inicial
-- =========================

insert into public.app_settings (key, value)
values (
  'remittances',
  jsonb_build_object(
    'default_fee_percent', 15,
    'default_delivery_currency', 'CUP'
  )
)
on conflict (key) do nothing;

-- Catálogo de provincias de Cuba. Los costos quedan en 0 hasta que la agencia
-- los configure; no se inventan tarifas reales.
insert into public.provinces (id, code, name) values
  ('10000000-0000-4000-8000-000000000001', 'PRI', 'Pinar del Río'),
  ('10000000-0000-4000-8000-000000000002', 'ART', 'Artemisa'),
  ('10000000-0000-4000-8000-000000000003', 'MAY', 'Mayabeque'),
  ('10000000-0000-4000-8000-000000000004', 'HAB', 'La Habana'),
  ('10000000-0000-4000-8000-000000000005', 'MTZ', 'Matanzas'),
  ('10000000-0000-4000-8000-000000000006', 'CFG', 'Cienfuegos'),
  ('10000000-0000-4000-8000-000000000007', 'VCL', 'Villa Clara'),
  ('10000000-0000-4000-8000-000000000008', 'SSP', 'Sancti Spíritus'),
  ('10000000-0000-4000-8000-000000000009', 'CAV', 'Ciego de Ávila'),
  ('10000000-0000-4000-8000-000000000010', 'CMG', 'Camagüey'),
  ('10000000-0000-4000-8000-000000000011', 'LTU', 'Las Tunas'),
  ('10000000-0000-4000-8000-000000000012', 'HOL', 'Holguín'),
  ('10000000-0000-4000-8000-000000000013', 'GRM', 'Granma'),
  ('10000000-0000-4000-8000-000000000014', 'SCU', 'Santiago de Cuba'),
  ('10000000-0000-4000-8000-000000000015', 'GTM', 'Guantánamo'),
  ('10000000-0000-4000-8000-000000000016', 'IJV', 'Isla de la Juventud')
on conflict (code) do nothing;

insert into public.municipalities (id, province_id, code, name)
values (
  '20000000-0000-4000-8000-000000000001',
  '10000000-0000-4000-8000-000000000012',
  'HLG',
  'Holguín'
)
on conflict (province_id, code) do nothing;

-- =========================
-- Triggers de server_updated_at y RLS de desarrollo
-- =========================

do $$
declare
  t text;
begin
  for t in select unnest(array[
    'staff', 'provinces', 'municipalities', 'exchange_rates',
    'invoice_payments', 'remittances', 'combos', 'combo_items',
    'combo_orders', 'tracking_events', 'notifications'
  ]) loop
    execute format(
      'create index if not exists idx_%I_server_updated_at on public.%I(server_updated_at)',
      t, t
    );

    execute format(
      'drop trigger if exists trg_%I_server_updated_at on public.%I',
      t, t
    );
    execute format(
      'create trigger trg_%I_server_updated_at before update on public.%I for each row execute function public.set_updated_at()',
      t, t
    );

    execute format('alter table public.%I enable row level security', t);
    execute format('drop policy if exists dev_all on public.%I', t);
    execute format(
      'create policy dev_all on public.%I for all using (true) with check (true)',
      t
    );
  end loop;
end $$;

commit;
