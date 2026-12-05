-- Bucket para fotos de paquetes, bultos y entregas.
-- Ejecutar después de 0002_operations_sync.sql.

begin;

insert into storage.buckets (id, name, public)
values ('evidencias', 'evidencias', false)
on conflict (id) do nothing;

-- Política temporal de desarrollo (sustituir por roles en producción).
drop policy if exists dev_all_evidencias on storage.objects;
create policy dev_all_evidencias on storage.objects
for all
using (bucket_id = 'evidencias')
with check (bucket_id = 'evidencias');

commit;
