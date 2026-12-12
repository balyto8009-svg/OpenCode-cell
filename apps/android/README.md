# App Android (Kotlin + Compose + Room)

Aplicación de campo para Holguín: recepción de bultos, separación por reparto, entregas con foto sellada, mapa offline y exportación GPX. Funciona sin conexión y sincroniza con Supabase cuando vuelve la red.

## Estado actual

`assembleDebug` compila correctamente en Windows (2026-12-12) con JDK 21, Android SDK 35 y Gradle 8.11.1. Genera `app/build/outputs/apk/debug/app-debug.apk` (~22 MB). Aún no se ha instalado ni probado en un dispositivo físico.

## Stack utilizado

| Necesidad | Tecnología |
|---|---|
| Interfaz | Kotlin + Jetpack Compose + Material 3 |
| Base local offline | Room (SQLite) con las mismas tablas que Supabase |
| Sincronización | `supabase-kt` (Postgrest) + WorkManager, cola `outbox` y LWW |
| Fotos | Cámara del sistema (`TakePicture` + `FileProvider`) y sello con `Canvas`; sin CameraX |
| Mapa offline | OSMDroid con MBTiles (`filesDir/maps/holguin.mbtiles`); si no hay mapa, usa teselas online de OpenStreetMap |
| Ubicación | `LocationManager` (última ubicación conocida), sin Google Play Services |
| Exportar GPX | XML GPX generado en `filesDir/exports` y compartido con `FileProvider` |
| Preferencias | DataStore |
| Serialización | kotlinx.serialization |

Versiones fijadas en `gradle/libs.versions.toml`: Kotlin 2.1.20, KSP 2.1.20-1.0.32, AGP 8.9.1, Gradle 8.11.1, Compose BOM 2025.04.01, Room 2.7.1, WorkManager 2.10.0, supabase-kt 3.1.4, OSMDroid 6.1.20.

## Pantallas

1. **Bultos**: lista de bultos, búsqueda por código/destino y detalle con sus paquetes.
2. **Detalle de bulto**: datos del bulto, paquetes asignados y acción “Marcar llegada” (actualiza paquetes y encola cambios).
3. **Reparto**: paquetes en destino/en reparto, agrupados por `reparto` con filtro por zona.
4. **Remesas**: crear remesa (cliente/destinatario/monto/tasa/comisión), ver estado y marcar pagada/entregada/cancelada.
5. **Combos**: crear combo y artículos (CRUD básico), crear orden de combo y avanzar flujo.
6. **Avisos**: notificaciones internas, crear aviso y marcar leído.
7. **Entregas/Mapa (rutas)**: entrega con foto sellada, mapa/exportación GPX y tracking por paquete (agregar/ver eventos).
8. **Ajustes**: URL y clave anon de Supabase, nombre del repartidor, sync manual, estado/conflictos, importar o borrar `holguin.mbtiles` y cargar datos de ejemplo.

## Modelo local

Las entidades Room replican el esquema de `supabase/migrations`:

`Customer`, `Recipient`, `Package`, `PackageItem`, `PackagePhoto`, `Invoice`, `InvoiceLine`, `Bag`, `BagPackage`, `BagPhoto`, `Delivery`, `DeliveryPhoto`, `Category`, `Tariff`, `Province`, `Municipality`, `ExchangeRate`, `Remittance`, `Combo`, `ComboItem`, `ComboOrder`, `TrackingEvent`, `Notification`, `OutboxEntry` y `SyncConflict`.

Cada entidad sincronizable tiene `id`, `created_at`, `updated_at`, `server_updated_at` y `deleted_at`. La app Android **omite `app_settings`** porque su clave no es `id`.

## Sincronización

1. Toda escritura de la app se guarda en Room y en `outbox` dentro de la misma transacción.
2. `SyncWorker` se ejecuta al iniciar la app, al recuperar conexión y periódicamente cada 15 minutos; también hay un botón manual.
3. **Push**: sube la cola en orden de dependencias (`packages` → `deliveries` → `delivery_photos`, etc.).
4. **Pull**: baja filas con `server_updated_at > lastPullAt`, paginadas.
5. **Conflicto**: gana el `updated_at` más reciente; si empatan, gana el servidor. Si gana el local, se vuelve a encolar y se registra en `sync_conflicts`.
6. El checkpoint `lastPullAt` solo avanza si la sincronización terminó sin errores.

Las fotos se guardan en `filesDir/entregas`; por ahora **solo se sincroniza su metadata**, no el archivo a Supabase Storage.

## Permisos Android

- `INTERNET` y `ACCESS_NETWORK_STATE` para sincronizar.
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` para el sello de coordenadas; se piden al abrir el detalle de una entrega.
- No se pide `CAMERA`: la foto la toma la app de cámara del sistema mediante un `ACTION_IMAGE_CAPTURE`.
- No se piden permisos de almacenamiento: los archivos van en directorios privados y el mapa se importa con el selector de documentos del sistema.

## Mapa offline y GPX

- En **Ajustes → Mapa offline** se importa un `.mbtiles`. Se valida la cabecera SQLite antes de reemplazar `holguin.mbtiles`.
- Si el archivo existe, `MapScreen` usa `OfflineTileProvider`; si no, usa teselas online de OpenStreetMap.
- El GPX incluye los paquetes filtrados que tengan latitud/longitud, con nombre, descripción y estado. Se comparte desde `filesDir/exports`.

## Datos de ejemplo

**Ajustes → Cargar datos de ejemplo** crea clientes, destinatarios, paquetes, bultos y entregas solo en el dispositivo. No los encola en `outbox`, para no mezclarlos con datos reales de Supabase.

## Compilar

```bash
cd apps/android
./gradlew assembleDebug
```

También puedes abrir `apps/android` en Android Studio. Necesitas JDK 17 o superior, Android SDK 35 y `local.properties` con `sdk.dir`.

Notas de este entorno (Windows, red que bloquea `dl.google.com`):

- `JAVA_HOME` apuntando al JBR de Android Studio: `C:\Program Files\Android\Android Studio\jbr`.
- `settings.gradle.kts` consulta Maven Central y el espejo de Aliyun antes que `google()`, porque Gradle aborta la resolución cuando un repositorio responde 5xx.
- La plataforma `android-35` se instaló manualmente desde el espejo de Tencent (`platform-35_r02.zip`) en `%LOCALAPPDATA%\Android\Sdk\platforms\android-35`.
- Si algún JAR grande queda truncado por cortes de red, Gradle falla con `zip END header not found`; hay que borrar ese archivo de `~/.gradle/caches/modules-2/files-2.1/...` y volver a compilar.
- Los esquemas de Room se exportan a `app/schemas/` (versionados en Git).

## Limitaciones pendientes

- Falta instalar el APK y probarlo en un dispositivo/emulador real.
- Tasas de cambio (`exchange_rates`): UI/gestión pendiente a propósito hasta integrar la API de El Toque.
- Tracking de paquetes: ya se puede agregar/ver en detalle de entrega; falta vista dedicada por paquete fuera de entrega.
- Combos: CRUD básico en Android (crear combo/artículos y marcar comprado); falta edición/eliminación completa.
- Fotos de entrega: se sincroniza metadata, no el archivo a Supabase Storage.
- RLS/Auth por rol pendiente (políticas de desarrollo).

- Pruebas en dispositivo/emulador (no hechas todavía).
- Subida real de fotos a Supabase Storage.
- Autenticación y RLS por rol (las políticas actuales son abiertas, solopara desarrollo).
- Foto de documentación del contenido del bulto desde Android (por ahora se usa la foto del paquete y la etiqueta del escritorio).
- Edición de clientes/destinatarios desde el móvil (se hacen en el escritorio).
