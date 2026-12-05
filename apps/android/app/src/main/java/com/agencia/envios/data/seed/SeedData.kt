package com.agencia.envios.data.seed

import com.agencia.envios.data.local.CategoryEntity
import com.agencia.envios.data.local.TariffEntity

/** Catálogo inicial idéntico al de Supabase y la app de escritorio. */
object SeedData {
    private const val SEED_TIME = "2024-01-01T00:00:00Z"

    val categories = listOf(
        CategoryEntity(
            id = "11111111-1111-4111-8111-111111111111",
            code = "alimentos",
            name = "Alimentos",
            sort_order = 1,
            active = true,
            created_at = SEED_TIME,
            updated_at = SEED_TIME,
        ),
        CategoryEntity(
            id = "22222222-2222-4222-8222-222222222222",
            code = "medicamentos",
            name = "Medicamentos",
            sort_order = 2,
            active = true,
            created_at = SEED_TIME,
            updated_at = SEED_TIME,
        ),
        CategoryEntity(
            id = "33333333-3333-4333-8333-333333333333",
            code = "ropa",
            name = "Ropa",
            sort_order = 3,
            active = true,
            created_at = SEED_TIME,
            updated_at = SEED_TIME,
        ),
        CategoryEntity(
            id = "44444444-4444-4444-8444-444444444444",
            code = "electrodomesticos",
            name = "Electrodomésticos",
            sort_order = 4,
            active = true,
            created_at = SEED_TIME,
            updated_at = SEED_TIME,
        ),
        CategoryEntity(
            id = "55555555-5555-4555-8555-555555555555",
            code = "otros",
            name = "Otros",
            sort_order = 99,
            active = true,
            created_at = SEED_TIME,
            updated_at = SEED_TIME,
        ),
    )

    val tariffs = listOf(
        tariff("11111111-1111-4111-8111-111111111101", "11111111-1111-4111-8111-111111111111", 1.50),
        tariff("22222222-2222-4222-8222-222222222202", "22222222-2222-4222-8222-222222222222", 2.50),
        tariff("33333333-3333-4333-8333-333333333303", "33333333-3333-4333-8333-333333333333", 2.00),
        tariff("44444444-4444-4444-8444-444444444404", "44444444-4444-4444-8444-444444444444", 3.00),
        tariff("55555555-5555-4555-8555-555555555505", "55555555-5555-4555-8555-555555555555", 2.00),
    )

    private fun tariff(id: String, categoryId: String, price: Double) = TariffEntity(
        id = id,
        category_id = categoryId,
        unit = "lb",
        price_per_unit = price,
        min_weight = 0.0,
        max_weight = null,
        currency = "USD",
        effective_from = "2024-01-01",
        effective_to = null,
        active = true,
        created_at = SEED_TIME,
        updated_at = SEED_TIME,
    )
}
