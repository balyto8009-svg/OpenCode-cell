# Agencia de Envíos Miami → Holguín

Sistema offline-first para controlar clientes, destinatarios, paquetes, facturas, bultos y entregas.

## Estructura

```
.
├── docs/
│   └── plan-desarrollo.md          # arquitectura, fases y decisiones
├── supabase/
│   └── migrations/
│       ├── 0001_init.sql           # catálogos, personas, paquetes, facturas
│       ├── 0002_operations_sync.sql# bultos, entregas, sincronización, RLS base
│       └── 0003_storage.sql        # bucket de fotos (pendiente de usar)
├── packages/
│   └── shared/                     # tipos, tarifas, códigos y contrato de sync
└── apps/
    ├── desktop/                    # Tauri + React + TypeScript (Windows)
    │   ├── src/                    # interfaz y base local (IndexedDB/Dexie)
    │   └── src-tauri/              # configuración Tauri
    └── android/                    # Kotlin + Compose + Room (app de campo)
```

## Lo que ya funciona en la app de escritorio

- Registro de cliente, destinatario y paquete en una sola recepción.
- Peso por categoría y cálculo automático de tarifa.
- Código automático de paquete y factura imprimible con enlaces `tel:` y de mapas.
- Foto del paquete guardada localmente.
- Bultos de hasta 50 kg: código, etiqueta imprimible, asignación de paquetes y peso acumulado.
- Listado y búsqueda de paquetes, cambio de estado y tracking por evento.
- Remesas: cálculo automático de costo/total/monto a entregar, estados y sincronización.
- Combos: catálogo, órdenes, estados y código CMB.
- Notificaciones internas (crear, marcar leída) y reportes operativos básicos.
- Sincronización manual con Supabase: sube la cola local y baja cambios incrementales.
- Resolución de conflictos por `updated_at` (gana el más reciente; empate gana el servidor).
- Respaldo completo en JSON.

Todos los datos se guardan en el equipo (IndexedDB) y la app funciona sin internet.

## Lo que ya está implementado en la app Android

- Bultos y detalle de bulto: paquetes asignados y llegada del bulto.
- Reparto agrupado por zona y lista de entregas pendientes/entregadas.
- Detalle de entrega: llamada, apertura de mapa, GPS del dispositivo y foto con sello de “Entregado”, fecha/hora, destinatario, código y coordenadas.
- Mapa con OSMDroid: marcadores, filtros por fecha/reparto, mapa offline MBTiles y exportación GPX.
- Base local Room, cola `outbox`, sincronización con Supabase y resolución de conflictos LWW.
- Ajustes de Supabase, sync manual, conflictos, importación de MBTiles y datos de ejemplo locales.

Detalles y limitaciones en `apps/android/README.md`.

## Migración desde Miami305 (Opción A)

La app evoluciona usando el repo `balyto8009-svg/FreeBuff` (Miami305) como
fuente de dominio, no como segundo backend. El plan, el mapeo de datos y las
fases están en `docs/migracion-miami305.md`.

Ya está preparado:

- Migración `supabase/migrations/0004_miami305_foundation.sql`: personal/roles,
  provincias, municipios, tasas de cambio, pagos de factura, remesas, combos,
  tracking, notificaciones y campos de vuelo/entrega.
- Tipos compartidos para las entidades nuevas.
- Cálculo de remesas (`costo`, `total`, `monto a entregar`) con pruebas.
- Catálogo inicial de provincias y municipio Holguín.

Ya hay pantallas MVP en escritorio (local + cola de sincronización): **Remesas**,
**Combos**, **Tracking** (eventos por paquete), **Notificaciones** y **Reportes**.
Falta: Android, tasas de cambio en Ajustes (pendiente API El Toque), ejecución de
migración 0004 en Supabase real, RLS por rol e importación saneada de datos Miami305.

## Requisitos

- Node.js 20 o superior y npm.
- Para compilar el escritorio: Rust (`rustup`) y WebView2 (Windows). El enlace puede hacerse con Visual Studio Build Tools (C++) o con la toolchain GNU + MinGW-w64.
- Para Android: JDK 17, Android Studio/SDK.

## Poner en marcha el escritorio (modo navegador)

```bash
npm install
npm run dev
```

Abre `http://localhost:5173`.

## Compilar la app de escritorio (Windows)

```bash
npm install
npm run tauri:dev      # desarrollo con ventana nativa
npm run tauri:build    # instalador
```

Requiere Rust, WebView2 y un enlazador de C++. Con Visual Studio Build Tools (carga “Desarrollo para el escritorio con C++”) funciona tal cual.

En este equipo no hay MSVC, así que se compila con la toolchain GNU de Rust y MinGW-w64:

```powershell
rustup toolchain install stable-x86_64-pc-windows-gnu
rustup target add x86_64-pc-windows-gnu
# MinGW-w64 (WinLibs UCRT) descomprimido en D:\tools\mingw64
$env:Path = "D:\tools\mingw64\bin;$env:Path"
$env:RUSTUP_TOOLCHAIN = "stable-x86_64-pc-windows-gnu"
cd apps/desktop
npx tauri build --target x86_64-pc-windows-gnu --no-bundle
```

El ejecutable queda en `apps/desktop/src-tauri/target/x86_64-pc-windows-gnu/release/agencia-envios.exe`. Hace falta que `~/.cargo/config.toml` apunte el linker del target GNU a `x86_64-w64-mingw32-gcc.exe`. Se usa `--no-bundle` porque el instalador NSIS/WiX no está probado con GNU.

## Compilar la app Android

```bash
cd apps/android
./gradlew assembleDebug
```

Requiere JDK 17, Android SDK 35 y `local.properties`. Los detalles del entorno Windows (mirrors y SDK) están en `apps/android/README.md`; falta probarla en un dispositivo.

## Configurar Supabase

1. Crea un proyecto en [supabase.com](https://supabase.com).
2. En el SQL Editor ejecuta, en orden:
   - `supabase/migrations/0001_init.sql`
   - `supabase/migrations/0002_operations_sync.sql`
   - `supabase/migrations/0003_storage.sql`
   - `supabase/migrations/0004_miami305_foundation.sql`
3. Edita las tarifas de ejemplo en `0001_init.sql` con los precios reales antes de usarlas en producción.
4. Copia la URL del proyecto y la clave `anon` en **Ajustes → Supabase** dentro de la app.

> Las políticas RLS actuales son abiertas y solo sirven para desarrollo. Antes de producción hay que sustituirlas por políticas por rol (Miami, Holguín, administrador).

## Cómo sincroniza

- Cada cambio local se guarda en la cola `outbox` dentro de IndexedDB.
- **Ajustes → Supabase → Sincronizar ahora** sube la cola en orden de dependencias (clientes antes que destinatarios, etc.).
- Después baja los registros cuyo `server_updated_at` sea posterior al último pull.
- Si hay conflicto, gana el `updated_at` más reciente; si empatan, gana el servidor. Cuando gana el local, el cambio se vuelve a encolar.
- Las fotos todavía se quedan en el equipo: solo se sincroniza su metadata. La subida a Supabase Storage es el siguiente paso.

## Siguientes pasos

1. Probar la app Android en un dispositivo o emulador y ajustar versiones o permisos según el equipo.
2. Probar la sincronización real contra un proyecto Supabase (push/pull/conflictos).
3. Subida de fotos a Supabase Storage (las fotos quedan locales por ahora).
4. Autenticación y roles en Supabase (sustituir las políticas RLS abiertas).
5. Mapa interactivo para marcar coordenadas en el escritorio.
6. Pruebas de integración y despliegue.
