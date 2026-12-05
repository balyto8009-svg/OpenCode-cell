package com.agencia.envios.data.seed

import com.agencia.envios.data.local.BagEntity
import com.agencia.envios.data.local.BagPackageEntity
import com.agencia.envios.data.local.CustomerEntity
import com.agencia.envios.data.local.DeliveryEntity
import com.agencia.envios.data.local.PackageEntity
import com.agencia.envios.data.local.PackageItemEntity
import com.agencia.envios.data.local.RecipientEntity
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Datos de demostración para probar la app sin Supabase.
 * Se guardan solo en Room y no se encolan para sincronización.
 */
object DemoData {
    data class Bundle(
        val customers: List<CustomerEntity>,
        val recipients: List<RecipientEntity>,
        val packages: List<PackageEntity>,
        val packageItems: List<PackageItemEntity>,
        val bags: List<BagEntity>,
        val bagPackages: List<BagPackageEntity>,
        val deliveries: List<DeliveryEntity>,
    )

    private data class Person(
        val first: String,
        val last: String,
        val phone: String,
        val address: String,
        val reparto: String,
        val municipality: String,
        val lat: Double?,
        val lon: Double?,
    )

    fun create(): Bundle {
        val now = Instant.now()
        val nowIso = now.toString()
        val today = LocalDate.now().toString()
        val codeDate = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)

        val people = listOf(
            Person("María", "Pérez", "+53 5555 1010", "Calle Frexes #124, entre Martí y Maceo", "Centro", "Holguín", 20.8872, -76.2631),
            Person("Osmany", "Rodríguez", "+53 5555 2020", "Ave. Jorge Dimitrov, Edif. 12, apto 4", "Dimitrov", "Holguín", 20.8930, -76.2480),
            Person("Yanet", "González", "+53 5555 3030", "Carretera de Gibara km 4, casa 18", "Gibara", "Gibara", 21.1090, -76.1310),
            Person("Reinaldo", "Fernández", "+53 5555 4040", "Calle Luz Caballero #56", "Centro", "Holguín", 20.8840, -76.2590),
            Person("Dalia", "Suárez", "+53 5555 5050", "Reparto Pedro Díaz Coello, calle 3 #9", "Pedro Díaz", "Holguín", 20.8780, -76.2750),
            Person("Ernesto", "Leyva", "+53 5555 6060", "Carretera Central km 3, Banes", "Banes", "Banes", 20.9610, -75.7220),
            Person("Iris", "Martínez", "+53 5555 7070", "Calle Martí #301, Mayarí", "Mayarí", "Mayarí", 20.6590, -75.6790),
            Person("Carlos", "Ramírez", "+53 5555 8080", "Avenida 1ra #12, Moa", "Moa", "Moa", 20.6570, -74.9400),
            Person("Lourdes", "Sánchez", "+53 5555 9090", "Calle 24 #7, Sagua de Tánamo", "Sagua", "Sagua de Tánamo", 20.5820, -75.2410),
            Person("Andy", "Hernández", "+53 5555 1111", "Camino a la playa, guardia 5", "Rafael Freyre", "Rafael Freyre", null, null),
        )

        val customerNames = listOf(
            "Laura" to "Gómez",
            "Jorge" to "Díaz",
            "Marta" to "López",
        )

        val customers = customerNames.mapIndexed { index, (first, last) ->
            CustomerEntity(
                id = UUID.randomUUID().toString(),
                first_name = first,
                last_name = last,
                phone = "+1 305 555 01${index}0",
                address = "Miami, FL",
                notes = "Cliente de demostración",
                created_at = nowIso,
                updated_at = nowIso,
            )
        }

        val recipients = people.mapIndexed { index, person ->
            RecipientEntity(
                id = UUID.randomUUID().toString(),
                customer_id = customers[index % customers.size].id,
                first_name = person.first,
                last_name = person.last,
                second_last_name = null,
                identity_card = "8501010${index}0",
                phone_primary = person.phone,
                phone_secondary = null,
                phones_extra = emptyList(),
                address_line = person.address,
                province = "Holguín",
                municipality = person.municipality,
                reparto = person.reparto,
                address_reference = "Casa con reja",
                latitude = person.lat,
                longitude = person.lon,
                location_notes = null,
                created_at = nowIso,
                updated_at = nowIso,
            )
        }

        val statuses = listOf(
            "arrived", "arrived", "arrived", "out_for_delivery", "out_for_delivery",
            "delivered", "delivered", "bagged", "received", "arrived",
        )
        val descriptions = listOf(
            "Caja familiar",
            "Medicamentos y aseo",
            "Ropa y alimentos",
            "Electrodoméstico pequeño",
            "Caja de alimentos",
            "Documentos y ropa",
            "Medicamentos",
            "Ropa",
            "Artículos varios",
            "Caja familiar",
        )
        val weights = listOf(18.5, 9.0, 22.0, 31.5, 14.2, 8.4, 6.7, 25.0, 12.8, 19.3)

        val packages = recipients.mapIndexed { index, recipient ->
            val status = statuses[index]
            val deliveredAt = if (status == "delivered") now.minusSeconds(3600).toString() else null
            PackageEntity(
                id = UUID.randomUUID().toString(),
                code = "PKG-$codeDate-${(index + 11).toString(16).uppercase().padStart(6, '0')}",
                customer_id = recipient.customer_id,
                recipient_id = recipient.id,
                description = descriptions[index],
                total_weight_lb = weights[index],
                status = status,
                received_at = now.minusSeconds((index + 1) * 86_400L).toString(),
                expected_ship_date = today,
                expected_delivery_date = today,
                shipped_at = now.minusSeconds(2 * 86_400L).toString(),
                delivered_at = deliveredAt,
                notes = null,
                created_by = "demo",
                created_at = nowIso,
                updated_at = nowIso,
            )
        }

        val categoryIds = SeedData.categories.map { it.id }
        val packageItems = packages.mapIndexed { index, pkg ->
            PackageItemEntity(
                id = UUID.randomUUID().toString(),
                package_id = pkg.id,
                category_id = categoryIds[index % categoryIds.size],
                description = pkg.description,
                weight_lb = pkg.total_weight_lb,
                declared_value = null,
                created_at = nowIso,
                updated_at = nowIso,
            )
        }

        val bagOnePackages = packages.take(6)
        val bagTwoPackages = packages.drop(6).take(3)
        val bags = listOf(
            BagEntity(
                id = UUID.randomUUID().toString(),
                code = "BUL-$codeDate-0001",
                status = "received",
                destination = "Holguín",
                flight_date = today,
                sealed_at = now.minusSeconds(3 * 86_400L).toString(),
                arrived_at = now.minusSeconds(86_400L).toString(),
                total_weight_lb = bagOnePackages.sumOf { it.total_weight_lb },
                notes = "Bulto de demostración recibido",
                created_at = now.minusSeconds(4 * 86_400L).toString(),
                updated_at = nowIso,
            ),
            BagEntity(
                id = UUID.randomUUID().toString(),
                code = "BUL-$codeDate-0002",
                status = "in_transit",
                destination = "Holguín",
                flight_date = today,
                sealed_at = now.minusSeconds(2 * 86_400L).toString(),
                arrived_at = null,
                total_weight_lb = bagTwoPackages.sumOf { it.total_weight_lb },
                notes = "Bulto de demostración en tránsito",
                created_at = now.minusSeconds(3 * 86_400L).toString(),
                updated_at = nowIso,
            ),
        )

        val bagPackages = buildList {
            bagOnePackages.forEach { pkg ->
                add(
                    BagPackageEntity(
                        id = UUID.randomUUID().toString(),
                        bag_id = bags[0].id,
                        package_id = pkg.id,
                        assigned_at = now.minusSeconds(4 * 86_400L).toString(),
                        created_at = nowIso,
                        updated_at = nowIso,
                    ),
                )
            }
            bagTwoPackages.forEach { pkg ->
                add(
                    BagPackageEntity(
                        id = UUID.randomUUID().toString(),
                        bag_id = bags[1].id,
                        package_id = pkg.id,
                        assigned_at = now.minusSeconds(3 * 86_400L).toString(),
                        created_at = nowIso,
                        updated_at = nowIso,
                    ),
                )
            }
        }

        val deliveries = packages.mapIndexedNotNull { index, pkg ->
            when (pkg.status) {
                "out_for_delivery" -> DeliveryEntity(
                    id = UUID.randomUUID().toString(),
                    package_id = pkg.id,
                    delivery_person = "Yordan",
                    scheduled_date = today,
                    reparto = recipients[index].reparto,
                    delivered_at = null,
                    status = "in_progress",
                    recipient_signature = null,
                    notes = "Entrega de demostración",
                    created_at = nowIso,
                    updated_at = nowIso,
                )

                "delivered" -> DeliveryEntity(
                    id = UUID.randomUUID().toString(),
                    package_id = pkg.id,
                    delivery_person = "Yordan",
                    scheduled_date = today,
                    reparto = recipients[index].reparto,
                    delivered_at = pkg.delivered_at,
                    status = "delivered",
                    recipient_signature = recipients[index].first_name,
                    notes = "Entregado en mano",
                    created_at = nowIso,
                    updated_at = nowIso,
                )

                else -> null
            }
        }

        return Bundle(
            customers = customers,
            recipients = recipients,
            packages = packages,
            packageItems = packageItems,
            bags = bags,
            bagPackages = bagPackages,
            deliveries = deliveries,
        )
    }
}
