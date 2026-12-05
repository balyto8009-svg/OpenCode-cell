// Catálogo inicial compartido. Los IDs coinciden con supabase/migrations/0001_init.sql
// para que el mismo dato signifique lo mismo en todos los dispositivos offline.

import type { Category, Tariff } from "./types.ts";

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
