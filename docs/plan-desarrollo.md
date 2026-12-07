# Plan de desarrollo — Agencia de envíos Miami → Holguín

## Decisión de arquitectura (acordada)

| Capa | Tecnología | Funcionamiento offline |
|---|---|---|
| Base de datos central | Supabase (PostgreSQL + Storage + Auth) | No; es la fuente de verdad al sincronizar |
| App de escritorio (Windows) | Tauri + React + TypeScript, IndexedDB local (Dexie) en esta fase | Sí; guarda todo localmente y sincroniza cuando hay internet |
| App Android | Kotlin + Jetpack Compose + Room | Sí; guarda todo localmente y sincroniza cuando hay internet |

La web y PostgreSQL local quedan descartados. Todo el flujo de negocio del documento original se mantiene.

## Principios de sincronización

1. Cada registro lleva `id` (UUID generado en el cliente), `updated_at` (reloj del dispositivo), `server_updated_at` (reloj del servidor) y `deleted_at`.
2. Los cambios locales se encolan en una tabla `outbox` de la BD local.
3. Al volver la conexión: primero se suben los cambios pendientes y luego se bajan los registros cuyo `server_updated_at` sea posterior al último pull.
4. Conflicto: gana el cambio con `updated_at` más reciente; si empatan, gana el servidor. Los conflictos se registran en `sync_conflicts` para revisión.
5. Las fotos se guardan como archivo local (ruta en la BD local) y se suben a Supabase Storage; en la BD central se guarda la URL pública/privada.
6. Los códigos de paquete y maletín se generan en el cliente para que funcionen offline: `PKG-YYYYMMDD-XXXXXX` y `BUL-YYYYMMDD-XXXX` (secuencia local + sufijo aleatorio; el servidor valida unicidad al sincronizar).

## Modelo de datos resumen

`customers` → `recipients` → `packages` → `package_items` (peso por categoría) → `invoices` → `bags` → `bag_packages` → `deliveries` → `delivery_photos`.

`tariffs` guarda la tarifa por categoría y rango de peso. `app_settings` guarda parámetros (peso máximo por bulto, frecuencia de vuelos, etc.).

La migración Miami305 agrega `staff`, `provinces`, `municipalities`,
`exchange_rates`, `invoice_payments`, `remittances`, `combos`, `combo_items`,
`combo_orders`, `tracking_events` y `notifications`.

## Fases

### Fase 1 — Cimientos
- [x] Documento de arquitectura y plan (este archivo).
- [x] Esquema SQL de Supabase con tablas, relaciones, índices, RLS y triggers de sincronización.
- [x] Estructura de proyecto para escritorio y Android.
- [x] Contrato compartido de sincronización (modelos y reglas).

### Fase 2 — Base de datos y modelo compartido
- [x] Migración SQL ejecutable en Supabase.
- [ ] Políticas RLS por rol (sede Miami, sede Holguín, administrador).
- [x] Catálogos iniciales: categorías y tarifas de ejemplo (editar precios reales).

### Fase 3 — App de escritorio (Miami y Holguín)
- [x] Proyecto Tauri + React + TypeScript empaquetable para Windows.
- [x] Base local con las mismas tablas + `outbox` (IndexedDB/Dexie en esta fase; se puede migrar a SQLite con el plugin de Tauri si el volumen de datos lo exige).
- [x] Formularios: cliente, destinatario con coordenadas, paquete con foto y pesos, factura imprimible, bultos con etiqueta imprimible.
- [x] Motor de sincronización (subida de la cola, bajada incremental, conflictos LWW) y estado en Ajustes.
- [ ] Subida de fotos a Supabase Storage.

### Fase 4 — App Android (campo y entregas)
- [x] Proyecto Kotlin + Compose + Room (Gradle 8.11.1, AGP 8.9.1, Kotlin 2.1.20).
- [x] Recepción de bultos, separación por reparto, lista de entregas y detalle de entrega.
- [x] Cámara del sistema con sello de "entregado", fecha, hora y coordenadas; foto de evidencia.
- [x] Mapa OSMDroid con MBTiles offline, filtros por fecha y reparto, exportación GPX.
- [x] Motor de sincronización equivalente al de escritorio (outbox, LWW, conflictos, checkpoint).
- [x] Datos de ejemplo locales y ajustes de Supabase.

> Todo lo anterior está escrito en código, pero pendiente de compilar en Android Studio: este entorno no tiene JDK ni Android SDK. Ver `apps/android/README.md`.

Decisiones concretas de la fase 4:

- La cámara se abre con `TakePicture` + `FileProvider`; no se usa CameraX ni se pide permiso `CAMERA`.
- La ubicación se obtiene con `LocationManager` (última posición conocida), sin Google Play Services.
- El mapa usa OSMDroid; si existe `filesDir/maps/holguin.mbtiles` se usa `OfflineTileProvider`, si no, teselas online.
- Los datos de ejemplo se insertan solo en local y no se encolan en `outbox`.
- Las fotos solo sincronizan metadata: el archivo se queda en `filesDir/entregas`.

### Fase 5 — Pruebas y despliegue
- [ ] Pruebas unitarias de cálculo de tarifas y sincronización.
- [ ] Pruebas de integración con Supabase de prueba.
- [ ] Instalador Windows y APK firmado.

## Fase 6 — Migración Miami305 (Opción A)

Se usa el repo `balyto8009-svg/FreeBuff` (Miami305) como fuente de dominio,
estructura y flujos. No se clona su backend Django ni se crea un sistema
paralelo. El detalle está en `docs/migracion-miami305.md`.

- [x] Documento de migración, mapeo de módulos y fases.
- [x] Migración `0004_miami305_foundation.sql` con catálogos, remesas, combos,
  tracking, notificaciones, pagos y campos de vuelo/entrega.
- [x] Tipos compartidos y cálculo de remesas con pruebas.
- [ ] Revisar la migración en un Supabase de prueba.
- [x] Pantallas MVP de remesas y combos en escritorio (local + outbox/sync).
- [ ] Pantallas de remesas y combos en Android.
- [ ] Importación de datos saneados desde Miami305.
- [ ] Reportes, notificaciones y RLS por rol.
- [ ] Importador de facturas/OCR.

## Requisitos previos para el entorno de desarrollo

Este entorno tiene Node 22 y npm 10. Para construir y probar localmente se necesita además:

- Rust (`rustup`) y Visual Studio Build Tools (para Tauri en Windows). En este entorno Linux no están instalados; el código se deja listo, pero la compilación Tauri se hará en una máquina con esas herramientas.
- JDK 17 y Android SDK (para compilar la app Android). Tampoco están instalados aquí.

Mientras tanto se puede avanzar con el esquema SQL, los tipos compartidos, la lógica de sincronización y el código de interfaz que no requiere esas herramientas.
