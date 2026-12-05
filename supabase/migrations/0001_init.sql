-- Esquema inicial para la agencia de envíos Miami -> Holguín.
-- Diseñado para Supabase (PostgreSQL). Claves UUID generadas en cliente para soportar trabajo offline.

begin;

create extension if not exists pgcrypto;

-- Utilidad: mantiene updated_at automáticamente.
create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- =========================
-- Catálogos y configuración
-- =========================

create table if not exists public.app_settings (
  key text primary key,
  value jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create trigger trg_app_settings_updated_at
before update on public.app_settings
for each row execute function public.set_updated_at();

insert into public.app_settings (key, value) values
  ('company', jsonb_build_object(
    'name', 'Agencia de Envíos Miami-Holguín',
    'address', '',
    'phone', '',
    'email', '',
    'logo_url', ''
  )),
  ('operations', jsonb_build_object(
    'bag_max_weight_kg', 50,
    'weekly_flights', 2,
    'currency', 'USD'
  ))
on conflict (key) do nothing;

create table if not exists public.categories (
  id uuid primary key default gen_random_uuid(),
  code text not null unique, -- alimentos, medicamentos, ropa, electrodomesticos, otros
  name text not null,
  sort_order integer not null default 0,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create trigger trg_categories_updated_at
before update on public.categories
for each row execute function public.set_updated_at();

-- IDs fijos para que el catálogo sea idéntico en todos los dispositivos offline.
insert into public.categories (id, code, name, sort_order) values
  ('11111111-1111-4111-8111-111111111111', 'alimentos', 'Alimentos', 1),
  ('22222222-2222-4222-8222-222222222222', 'medicamentos', 'Medicamentos', 2),
  ('33333333-3333-4333-8333-333333333333', 'ropa', 'Ropa', 3),
  ('44444444-4444-4444-8444-444444444444', 'electrodomesticos', 'Electrodomésticos', 4),
  ('55555555-5555-4555-8555-555555555555', 'otros', 'Otros', 99)
on conflict (code) do nothing;

-- Tarifas por categoría. Modelo flexible: precio por libra (lb) o por kilogramo.
-- La app usa estas filas para calcular la factura; se puede extender con rangos.
create table if not exists public.tariffs (
  id uuid primary key default gen_random_uuid(),
  category_id uuid not null references public.categories(id),
  unit text not null check (unit in ('lb', 'kg')),
  price_per_unit numeric(10,2) not null check (price_per_unit >= 0),
  min_weight numeric(10,3) not null default 0 check (min_weight >= 0),
  max_weight numeric(10,3), -- null = sin límite superior
  currency text not null default 'USD',
  effective_from date not null default current_date,
  effective_to date,
  active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  constraint tariffs_weight_range check (max_weight is null or max_weight >= min_weight)
);

create index if not exists idx_tariffs_category on public.tariffs(category_id);

create trigger trg_tariffs_updated_at
before update on public.tariffs
for each row execute function public.set_updated_at();

-- Tarifas de ejemplo (EDITAR con los precios reales de la agencia).
insert into public.tariffs (id, category_id, unit, price_per_unit, min_weight, max_weight, effective_from)
values
  ('11111111-1111-4111-8111-111111111101', '11111111-1111-4111-8111-111111111111', 'lb', 1.50, 0, null, current_date),
  ('22222222-2222-4222-8222-222222222202', '22222222-2222-4222-8222-222222222222', 'lb', 2.50, 0, null, current_date),
  ('33333333-3333-4333-8333-333333333303', '33333333-3333-4333-8333-333333333333', 'lb', 2.00, 0, null, current_date),
  ('44444444-4444-4444-8444-444444444404', '44444444-4444-4444-8444-444444444444', 'lb', 3.00, 0, null, current_date),
  ('55555555-5555-4555-8555-555555555505', '55555555-5555-4555-8555-555555555555', 'lb', 2.00, 0, null, current_date)
on conflict do nothing;

-- =========================
-- Personas
-- =========================

create table if not exists public.customers (
  id uuid primary key default gen_random_uuid(),
  first_name text not null,
  last_name text not null,
  phone text,
  address text,
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_customers_name on public.customers(last_name, first_name);
create index if not exists idx_customers_phone on public.customers(phone);

create trigger trg_customers_updated_at
before update on public.customers
for each row execute function public.set_updated_at();

create table if not exists public.recipients (
  id uuid primary key default gen_random_uuid(),
  customer_id uuid not null references public.customers(id),
  first_name text not null,
  last_name text not null,
  second_last_name text,
  identity_card text, -- carné de identidad
  phone_primary text,
  phone_secondary text,
  phones_extra text[] not null default '{}', -- teléfonos adicionales
  address_line text not null,
  province text,
  municipality text,
  reparto text,
  address_reference text,
  latitude double precision,
  longitude double precision,
  location_notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  constraint recipients_lat_range check (latitude is null or (latitude >= -90 and latitude <= 90)),
  constraint recipients_lon_range check (longitude is null or (longitude >= -180 and longitude <= 180))
);

create index if not exists idx_recipients_customer on public.recipients(customer_id);
create index if not exists idx_recipients_name on public.recipients(last_name, second_last_name, first_name);
create index if not exists idx_recipients_reparto on public.recipients(reparto);
create index if not exists idx_recipients_municipality on public.recipients(municipality);

create trigger trg_recipients_updated_at
before update on public.recipients
for each row execute function public.set_updated_at();

-- =========================
-- Paquetes y facturas
-- =========================

create type public.package_status as enum (
  'draft',        -- en registro
  'received',     -- recibido en Miami
  'bagged',       -- asignado a un maletín
  'shipped',      -- enviado
  'arrived',      -- llegó a Holguín
  'out_for_delivery',
  'delivered',
  'cancelled'
);

create table if not exists public.packages (
  id uuid primary key default gen_random_uuid(),
  code text not null unique, -- código automático, ej. PKG-20261204-A1B2C3
  customer_id uuid not null references public.customers(id),
  recipient_id uuid not null references public.recipients(id),
  description text not null,
  total_weight_lb numeric(10,3) not null default 0 check (total_weight_lb >= 0),
  status public.package_status not null default 'received',
  received_at timestamptz not null default now(),
  expected_ship_date date,
  expected_delivery_date date,
  shipped_at timestamptz,
  delivered_at timestamptz,
  notes text,
  created_by text, -- id de usuario/app; se concreta con Auth en fase 2
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_packages_code on public.packages(code);
create index if not exists idx_packages_customer on public.packages(customer_id);
create index if not exists idx_packages_recipient on public.packages(recipient_id);
create index if not exists idx_packages_status on public.packages(status);
create index if not exists idx_packages_received_at on public.packages(received_at);

create trigger trg_packages_updated_at
before update on public.packages
for each row execute function public.set_updated_at();

-- Desglose por categoría dentro de un paquete (permite "peso por categoría").
create table if not exists public.package_items (
  id uuid primary key default gen_random_uuid(),
  package_id uuid not null references public.packages(id) on delete cascade,
  category_id uuid not null references public.categories(id),
  description text,
  weight_lb numeric(10,3) not null default 0 check (weight_lb >= 0),
  declared_value numeric(10,2),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_package_items_package on public.package_items(package_id);
create index if not exists idx_package_items_category on public.package_items(category_id);

create trigger trg_package_items_updated_at
before update on public.package_items
for each row execute function public.set_updated_at();

-- Fotos del paquete (al recibirlo/listo para enviar) y otras evidencias.
create table if not exists public.package_photos (
  id uuid primary key default gen_random_uuid(),
  package_id uuid not null references public.packages(id) on delete cascade,
  kind text not null default 'package' check (kind in ('package', 'label', 'other')),
  storage_path text, -- ruta en Supabase Storage, ej. packages/<id>/<uuid>.jpg
  local_path text,   -- ruta local en el dispositivo (para offline)
  caption text,
  taken_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_package_photos_package on public.package_photos(package_id);

create trigger trg_package_photos_updated_at
before update on public.package_photos
for each row execute function public.set_updated_at();

-- Factura: una por paquete (puede ampliarse a varias si se decide después).
create table if not exists public.invoices (
  id uuid primary key default gen_random_uuid(),
  package_id uuid not null unique references public.packages(id) on delete cascade,
  invoice_number text not null unique, -- puede coincidir con package.code o ser secuencial
  issued_at timestamptz not null default now(),
  reception_date date not null default current_date,
  ship_date date,
  total_weight_lb numeric(10,3) not null default 0 check (total_weight_lb >= 0),
  subtotal_amount numeric(10,2) not null default 0 check (subtotal_amount >= 0),
  total_amount numeric(10,2) not null default 0 check (total_amount >= 0),
  currency text not null default 'USD',
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_invoices_number on public.invoices(invoice_number);

create trigger trg_invoices_updated_at
before update on public.invoices
for each row execute function public.set_updated_at();

-- Líneas de factura desglosadas por categoría.
create table if not exists public.invoice_lines (
  id uuid primary key default gen_random_uuid(),
  invoice_id uuid not null references public.invoices(id) on delete cascade,
  category_id uuid not null references public.categories(id),
  description text,
  weight_lb numeric(10,3) not null default 0 check (weight_lb >= 0),
  unit_price numeric(10,2) not null default 0 check (unit_price >= 0),
  line_total numeric(10,2) not null default 0 check (line_total >= 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_invoice_lines_invoice on public.invoice_lines(invoice_id);

create trigger trg_invoice_lines_updated_at
before update on public.invoice_lines
for each row execute function public.set_updated_at();
