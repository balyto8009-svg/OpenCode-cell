// Catálogo inicial compartido. Los IDs coinciden con supabase/migrations/0001_init.sql
// para que el mismo dato signifique lo mismo en todos los dispositivos offline.

import type { Category, Municipality, Province, Tariff } from "./types.ts";

const SEED_TIME = "2024-01-01T00:00:00Z";

function syncable(id: string) {
  return { id, created_at: SEED_TIME, updated_at: SEED_TIME, deleted_at: null };
}

export const SEED_CATEGORIES: Category[] = [
  { ...syncable("11111111-1111-4111-8111-111111111111"), code: "alimentos", name: "Alimentos", sort_order: 1, active: true },
  { ...syncable("22222222-2222-4222-8222-222222222222"), code: "medicamentos", name: "Medicamentos", sort_order: 2, active: true },
  { ...syncable("33333333-3333-4333-8333-333333333333"), code: "ropa", name: "Ropa", sort_order: 3, active: true },
  { ...syncable("44444444-4444-4444-8444-444444444444"), code: "electrodomesticos", name: "Electrodomésticos", sort_order: 4, active: true },
  { ...syncable("55555555-5555-4555-8555-555555555555"), code: "otros", name: "Otros", sort_order: 99, active: true },
];

/** Tarifas de ejemplo. Editar con los precios reales de la agencia. */
export const SEED_TARIFFS: Tariff[] = [
  {
    ...syncable("11111111-1111-4111-8111-111111111101"),
    category_id: "11111111-1111-4111-8111-111111111111",
    unit: "lb",
    price_per_unit: 1.5,
    min_weight: 0,
    max_weight: null,
    currency: "USD",
    effective_from: "2024-01-01",
    effective_to: null,
    active: true,
  },
  {
    ...syncable("22222222-2222-4222-8222-222222222202"),
    category_id: "22222222-2222-4222-8222-222222222222",
    unit: "lb",
    price_per_unit: 2.5,
    min_weight: 0,
    max_weight: null,
    currency: "USD",
    effective_from: "2024-01-01",
    effective_to: null,
    active: true,
  },
  {
    ...syncable("33333333-3333-4333-8333-333333333303"),
    category_id: "33333333-3333-4333-8333-333333333333",
    unit: "lb",
    price_per_unit: 2,
    min_weight: 0,
    max_weight: null,
    currency: "USD",
    effective_from: "2024-01-01",
    effective_to: null,
    active: true,
  },
  {
    ...syncable("44444444-4444-4444-8444-444444444404"),
    category_id: "44444444-4444-4444-8444-444444444444",
    unit: "lb",
    price_per_unit: 3,
    min_weight: 0,
    max_weight: null,
    currency: "USD",
    effective_from: "2024-01-01",
    effective_to: null,
    active: true,
  },
  {
    ...syncable("55555555-5555-4555-8555-555555555505"),
    category_id: "55555555-5555-4555-8555-555555555555",
    unit: "lb",
    price_per_unit: 2,
    min_weight: 0,
    max_weight: null,
    currency: "USD",
    effective_from: "2024-01-01",
    effective_to: null,
    active: true,
  },
];

/** Catálogo de provincias de Cuba. Los costos se configuran en la agencia. */
export const SEED_PROVINCES: Province[] = [
  { ...syncable("10000000-0000-4000-8000-000000000001"), code: "PRI", name: "Pinar del Río", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000002"), code: "ART", name: "Artemisa", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000003"), code: "MAY", name: "Mayabeque", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000004"), code: "HAB", name: "La Habana", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000005"), code: "MTZ", name: "Matanzas", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000006"), code: "CFG", name: "Cienfuegos", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000007"), code: "VCL", name: "Villa Clara", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000008"), code: "SSP", name: "Sancti Spíritus", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000009"), code: "CAV", name: "Ciego de Ávila", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000010"), code: "CMG", name: "Camagüey", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000011"), code: "LTU", name: "Las Tunas", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000012"), code: "HOL", name: "Holguín", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000013"), code: "GRM", name: "Granma", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000014"), code: "SCU", name: "Santiago de Cuba", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000015"), code: "GTM", name: "Guantánamo", shipping_cost_usd: 0, active: true },
  { ...syncable("10000000-0000-4000-8000-000000000016"), code: "IJV", name: "Isla de la Juventud", shipping_cost_usd: 0, active: true },
];

/** Municipio inicial; el resto se importará del catálogo de Miami305. */
export const SEED_MUNICIPALITIES: Municipality[] = [
  {
    ...syncable("20000000-0000-4000-8000-000000000001"),
    province_id: "10000000-0000-4000-8000-000000000012",
    code: "HLG",
    name: "Holguín",
    active: true,
  },
];
