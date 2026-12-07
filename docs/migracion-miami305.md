# Migración Miami305 → app actual (Opción A)

Fecha: 2026-12-05

## Decisión

Se adopta la **Opción A**: evolucionar la aplicación actual
(`/root/workspace`) usando el repo `balyto8009-svg/FreeBuff` (Miami305) como
**fuente de dominio, estructura y flujos**, sin clonar su backend Django ni
crear un sistema paralelo.

La app actual sigue siendo el producto:

- Escritorio Windows: Tauri + React + TypeScript.
- Android: Kotlin + Compose + Room.
- Backend y sincronización: Supabase/PostgreSQL.
- Base local: IndexedDB/Dexie en escritorio y Room en Android.
- Sincronización: `outbox` + pull incremental + LWW por `updated_at`.

Supabase es la **única fuente de verdad** remota. Miami305 no se conecta a la
base nueva ni se mantiene como segundo backend.

## Supuesto de trabajo

Esta ruta asume que Miami305 **no es la fuente de verdad en producción** o que
sus datos se migrarán una sola vez. Si Miami305 está operando con datos reales
que no se pueden detener, hay que cambiar a la Opción C (mantener Django como
backend) antes de tocar datos.

## Qué aporta Miami305

### Módulos que ya existen en la app actual

- Clientes y destinatarios.
- Paquetes con peso por categoría.
- Facturas y líneas de factura.
- Bultos, asignación de paquetes y etiquetas.
- Entregas y fotos de evidencia.
- Sincronización offline y conflictos.

### Módulos que faltan o están incompletos

| Miami305 | Estado actual | Acción |
|---|---|---|
| Remesas Miami → Holguín | No existe | Nuevo módulo |
| Combos de alimentos | No existe | Nuevo módulo |
| Tracking público por evento | Solo estado del paquete | Nuevo historial de eventos |
| Notificaciones internas | No existe | Nuevo módulo |
| Usuarios y roles | Sin auth/RLS real | Perfiles + RLS por rol |
| Reportes operativos | Dashboard básico | Reportes y exportaciones |
| Importador de facturas/OCR | No existe | Fase posterior |
| Provincias y municipios | Texto libre | Catálogos |
| Tarifas por provincia | No existe | Catálogo + cálculo |
| Tasa elToque / cambio | No existe | Catálogo de tasas |
| Vuelos y aerolíneas del bulto | Parcial | Campos nuevos |
| Pagos parciales de factura | No existe | Tabla de pagos |
| Evidencia de entrega con sello | Parcial | Completar flujo Android |
| Mapa offline y GPX | Ya existe en Android | Mantener |

## Modelo de datos objetivo

Se mantiene el contrato actual (`id`, `created_at`, `updated_at`,
`server_updated_at`, `deleted_at`) en todas las tablas sincronizables.

### Catálogos

- `provinces`: código, nombre, costo de envío, activo.
- `municipalities`: provincia, código, nombre, activo.
- `exchange_rates`: fuente, tasa CUP/USD, vigencia, activo.
- `staff`: usuario de auth, nombre, rol principal, roles extra, activo.
- `app_settings`: configuración existente; se agregan claves de remesas y
  operaciones.

### Operación

- `customers` y `recipients`: se mantienen; se apoyan en provincias/municipios.
- `packages`: se agregan código de barras, valor declarado y observaciones.
- `package_items`, `package_photos`, `invoices`, `invoice_lines`: se mantienen.
- `invoice_payments`: pagos/abonos por factura.
- `bags`: aerolínea, vuelo, salida, llegada, peso máximo, sellado/recibido por.
- `deliveries`: mensajero, entregado a, intentos, motivo de fallo, firma.
- `tracking_events`: historial público y foto opcional.
- `notifications`: avisos por usuario o por rol.

### Módulos nuevos

- `remittances`: remesa, porcentaje, costo, total, estado, pago, tasa,
  monto entregado, evidencia y responsables.
- `combos`: catálogo de combos.
- `combo_items`: composición y compra real.
- `combo_orders`: orden de combo, costos, estado, pago, entrega y evidencia.

## Reglas de negocio que hay que portar

No se copian las vistas de Django; se portan las reglas al cliente y se
validan en Supabase.

1. **Tarifas por categoría y peso**: ya existen en `packages/tariffs.ts`.
2. **Costo por provincia**: nueva tabla `provinces.shipping_cost_usd`; se suma
   a la factura cuando aplique.
3. **Remesa**: `costo = monto × porcentaje / 100`,
   `total = monto + costo`, `entrega = monto × tasa` si la moneda es CUP/MLC.
4. **Combos**: precio de venta, costo real de compra, pendientes y entrega
   parcial.
5. **Factura**: subtotal, descuento, impuesto, total, pagos y saldo.
6. **Bulto**: peso máximo configurable (50 kg por defecto), vuelo y fechas.
7. **Entrega**: foto obligatoria, GPS, fecha/hora y sello “Entregado”.

## Sincronización

Se mantiene el modelo actual:

1. El cliente escribe local y encola en `outbox`.
2. Primero se suben padres y luego hijos (`SYNC_ORDER`).
3. El servidor valida y asigna `server_updated_at`.
4. El pull baja cambios posteriores al checkpoint.
5. Conflicto: gana `updated_at`; empate gana el servidor.
6. Los conflictos quedan en `sync_conflicts` para revisión.

Regla nueva: **no mezclar** este modelo con el snapshot/outbox de Django. Si
Miami305 se mantiene vivo, se usa su API; si no, Supabase es la única vía.

## Fases

### Fase 0 — Seguridad y base

- [x] Rama `feat/miami305-foundation`.
- [ ] Rotar credenciales expuestas en el repo Miami305/FreeBuff.
- [ ] Sacar `dotenv` del historial y hacer el repo privado.
- [ ] Congelar una copia de los datos reales antes de cualquier importación.
- [ ] Anonimizar el seed; no subir facturas, conversaciones ni datos de clientes.

### Fase 1 — Esquema y dominio compartido

- [x] Migración `0004_miami305_foundation.sql` con catálogos, remesas, combos,
  tracking, notificaciones, pagos y campos nuevos.
- [x] Tipos compartidos para las entidades nuevas.
- [x] Cálculo de remesa y pruebas unitarias.
- [ ] Revisar la migración contra un Supabase de prueba.
- [ ] Script de importación desde Miami305 (CSV/JSON) a Supabase.

> Nota: remesas, combos, combo_items, combo_orders, provinces, municipalities
> y exchange_rates ya están en `SYNCABLE_TABLES`/Dexie. Faltan en sync/cliente:
> staff, invoice_payments, tracking_events y notifications (se agregarán con sus pantallas).

### Fase 2 — Escritorio

- [x] Pantalla MVP de remesas (cálculo, estado, local + outbox/sync).
- [x] Pantalla MVP de combos y órdenes (catálogo, orden, estado, local + outbox/sync).
- [x] Historial/tracking en detalle de paquete (MVP escritorio).
- [x] Notificaciones internas (MVP escritorio).
- [x] Reportes operativos básicos (MVP escritorio).
- [ ] Catálogos de provincias, municipios, tasas y roles (tasas: **pendiente hasta tener API de El Toque**).
- [ ] Reportes avanzados/exportaciones.
- [ ] Importador de facturas (después de estabilizar lo anterior).

### Fase 3 — Android

- [ ] Remesas y combos en campo.
- [ ] Tracking y notificaciones en campo.
- [ ] Evidencia de entrega completa.
- [ ] Filtros y reportes operativos.
- [ ] Pruebas de sincronización con las tablas nuevas.

### Fase 4 — Migración y corte

- [ ] Importar datos reales una sola vez.
- [ ] Comparar conteos y totales contra Miami305.
- [ ] Pruebas de aceptación por rol.
- [ ] Cutover y respaldo.

## Criterios de aceptación

- [ ] Un paquete se crea offline, se factura y se sincroniza sin duplicados.
- [ ] Un bulto respeta el peso máximo y su etiqueta es imprimible.
- [ ] Una remesa calcula costo, total y entrega con la tasa vigente.
- [ ] Un combo registra compra, costo real y entrega total o parcial.
- [ ] Una entrega guarda foto, GPS y fecha/hora, y se ve en tracking.
- [ ] Los roles ven solo lo que les corresponde.
- [ ] Los conflictos quedan registrados y son revisables.
- [ ] El backup/restore local funciona.

## Notas de seguridad

- El repo Miami305/FreeBuff tiene un archivo `dotenv` versionado con claves
  sensibles. Debe rotarse y purgarse del historial.
- Hay posibles datos personales en `facturas_extraidas.json`,
  `importaciones.json`, `revisiones.json`, `.cloud-attachments/` y
  `prompt_20191207_104413.md`.
- El proyecto nuevo no debe contener datos reales de clientes en Git.
- Las políticas RLS abiertas son solo para desarrollo.
