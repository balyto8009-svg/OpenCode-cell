-- Operaciones (bultos, entregas) e infraestructura de sincronización offline.
-- Ejecutar después de 0001_init.sql.

begin;

-- `updated_at` conserva el reloj del dispositivo y sirve para resolver conflictos (LWW).
-- `server_updated_at` lo asigna el servidor y sirve para el pull incremental.
create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.server_updated_at = now();
  return new;
end;
$$;

-- =========================
-- Bultos / maletines
-- =========================

create type public.bag_status as enum ('open', 'sealed', 'in_transit', 'received', 'opened');

create table if not exists public.bags (
  id uuid primary key default gen_random_uuid(),
  code text not null unique, -- código imprimible, ej. BUL-20261204-0007
  status public.bag_status not null default 'open',
  destination text not null default 'Holguín',
  flight_date date,
  sealed_at timestamptz,
  arrived_at timestamptz,
  total_weight_lb numeric(10,3) not null default 0 check (total_weight_lb >= 0),
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_bags_code on public.bags(code);
create index if not exists idx_bags_status on public.bags(status);
create index if not exists idx_bags_flight_date on public.bags(flight_date);

create trigger trg_bags_updated_at
before update on public.bags
for each row execute function public.set_updated_at();

-- Relación N:M: un paquete va en un bulto. El código del bulto se hereda al paquete
-- a través de esta tabla (y se puede mostrar en la factura y en la etiqueta).
create table if not exists public.bag_packages (
  id uuid primary key default gen_random_uuid(),
  bag_id uuid not null references public.bags(id) on delete cascade,
  package_id uuid not null unique references public.packages(id) on delete cascade, -- un paquete pertenece a un solo bulto
  assigned_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_bag_packages_bag on public.bag_packages(bag_id);

create trigger trg_bag_packages_updated_at
before update on public.bag_packages
for each row execute function public.set_updated_at();

-- Foto de documentación del contenido del bulto enviada desde Miami a Holguín.
create table if not exists public.bag_photos (
  id uuid primary key default gen_random_uuid(),
  bag_id uuid not null references public.bags(id) on delete cascade,
  kind text not null default 'manifest' check (kind in ('manifest', 'arrival', 'other')),
  storage_path text,
  local_path text,
  caption text,
  taken_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_bag_photos_bag on public.bag_photos(bag_id);

create trigger trg_bag_photos_updated_at
before update on public.bag_photos
for each row execute function public.set_updated_at();

-- =========================
-- Entregas en Holguín
-- =========================

create table if not exists public.deliveries (
  id uuid primary key default gen_random_uuid(),
  package_id uuid not null unique references public.packages(id) on delete cascade,
  delivery_person text,
  scheduled_date date,
  reparto text,
  delivered_at timestamptz,
  status text not null default 'pending' check (status in ('pending', 'in_progress', 'delivered', 'failed')),
  recipient_signature text, -- nombre de quien recibe si no es el destinatario
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_deliveries_reparto on public.deliveries(reparto);
create index if not exists idx_deliveries_status on public.deliveries(status);
create index if not exists idx_deliveries_scheduled on public.deliveries(scheduled_date);

create trigger trg_deliveries_updated_at
before update on public.deliveries
for each row execute function public.set_updated_at();

-- Evidencia de entrega: foto con mensaje "entregado", día, fecha y hora.
create table if not exists public.delivery_photos (
  id uuid primary key default gen_random_uuid(),
  delivery_id uuid not null references public.deliveries(id) on delete cascade,
  storage_path text,
  local_path text,
  taken_at timestamptz not null default now(), -- fecha y hora en que se tomó
  latitude double precision,
  longitude double precision,
  caption text not null default 'Entregado',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  constraint delivery_photos_lat_range check (latitude is null or (latitude >= -90 and latitude <= 90)),
  constraint delivery_photos_lon_range check (longitude is null or (longitude >= -180 and longitude <= 180))
);

create index if not exists idx_delivery_photos_delivery on public.delivery_photos(delivery_id);

create trigger trg_delivery_photos_updated_at
before update on public.delivery_photos
for each row execute function public.set_updated_at();

-- =========================
-- Sincronización offline
-- =========================

-- Los clientes (Tauri/Room) guardan sus cambios en una cola local y los envían
-- a esta tabla al recuperar conexión. El servidor registra el resultado.
create table if not exists public.sync_changes (
  id uuid primary key default gen_random_uuid(),
  device_id text not null,
  entity text not null,
  entity_id uuid not null,
  operation text not null check (operation in ('insert', 'update', 'delete')),
  payload jsonb not null default '{}'::jsonb,
  client_updated_at timestamptz not null,
  server_received_at timestamptz not null default now(),
  applied boolean not null default false,
  error text
);

create index if not exists idx_sync_changes_device on public.sync_changes(device_id);
create index if not exists idx_sync_changes_pending on public.sync_changes(applied, server_received_at);

-- Registro de conflictos detectados al sincronizar (gana el updated_at más reciente).
create table if not exists public.sync_conflicts (
  id uuid primary key default gen_random_uuid(),
  device_id text not null,
  entity text not null,
  entity_id uuid not null,
  local_payload jsonb,
  remote_payload jsonb,
  resolved_by text,
  resolved_at timestamptz not null default now()
);

create index if not exists idx_sync_conflicts_entity on public.sync_conflicts(entity, entity_id);

-- Último checkpoint por dispositivo para consultar cambios remotos (pull incremental).
create table if not exists public.sync_devices (
  device_id text primary key,
  platform text not null check (platform in ('desktop', 'android')),
  last_pull_at timestamptz not null default now(),
  last_push_at timestamptz not null default now(),
  app_version text,
  updated_at timestamptz not null default now()
);

create trigger trg_sync_devices_updated_at
before update on public.sync_devices
for each row execute function public.set_updated_at();

-- Columnas de sincronización en todas las tablas.
do $$
declare
  t text;
begin
  for t in select unnest(array[
    'app_settings','categories','tariffs','customers','recipients','packages',
    'package_items','package_photos','invoices','invoice_lines','bags',
    'bag_packages','bag_photos','deliveries','delivery_photos','sync_devices'
  ]) loop
    execute format('alter table public.%I add column if not exists server_updated_at timestamptz not null default now()', t);
    execute format('create index if not exists idx_%I_server_updated_at on public.%I(server_updated_at)', t, t);
  end loop;
end $$;

-- =========================
-- Seguridad / RLS (base)
-- =========================
-- Nota: en fase 2 se afinarán políticas por rol (Miami, Holguín, admin) usando JWT claims.
-- Habilitamos RLS y una política abierta temporal para permitir el desarrollo con la clave anon.
-- IMPORTANTE: antes de producción, sustituir por políticas restrictivas y usar Supabase Auth.

alter table public.app_settings enable row level security;
alter table public.categories enable row level security;
alter table public.tariffs enable row level security;
alter table public.customers enable row level security;
alter table public.recipients enable row level security;
alter table public.packages enable row level security;
alter table public.package_items enable row level security;
alter table public.package_photos enable row level security;
alter table public.invoices enable row level security;
alter table public.invoice_lines enable row level security;
alter table public.bags enable row level security;
alter table public.bag_packages enable row level security;
alter table public.bag_photos enable row level security;
alter table public.deliveries enable row level security;
alter table public.delivery_photos enable row level security;
alter table public.sync_changes enable row level security;
alter table public.sync_conflicts enable row level security;
alter table public.sync_devices enable row level security;

-- Políticas temporarias de desarrollo (lectura/escritura con clave anon).
-- Se eliminan en fase 2 al configurar Auth/roles.
do $$
declare
  t text;
begin
  for t in select unnest(array[
    'app_settings','categories','tariffs','customers','recipients','packages',
    'package_items','package_photos','invoices','invoice_lines','bags',
    'bag_packages','bag_photos','deliveries','delivery_photos','sync_changes',
    'sync_conflicts','sync_devices'
  ]) loop
    execute format('drop policy if exists dev_all on public.%I', t);
    execute format('create policy dev_all on public.%I for all using (true) with check (true)', t);
  end loop;
end $$;

commit;
