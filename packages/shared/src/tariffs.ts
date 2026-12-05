// Cálculo de tarifas de envío a partir del peso por categoría.
// Se ejecuta en el cliente (offline) y el resultado se guarda en la factura.

import type { IsoDate, Tariff, TariffUnit } from "./types.ts";

export const LB_PER_KG = 2.2046226218;

export interface WeightByCategory {
  categoryId: string;
  weightLb: number;
  description?: string | null;
}

export interface PricedLine {
  categoryId: string;
  description: string | null;
  weightLb: number;
  /** Peso expresado en la unidad de la tarifa aplicada. */
  billedWeight: number;
  unit: TariffUnit | null;
  unitPrice: number;
  lineTotal: number;
  tariffId: string | null;
  warning: string | null;
}

export interface InvoiceTotals {
  lines: PricedLine[];
  totalWeightLb: number;
  subtotal: number;
  currency: string;
  warnings: string[];
}

export function roundMoney(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}

export function roundWeight(value: number): number {
  return Math.round((value + Number.EPSILON) * 1000) / 1000;
}

export function lbToKg(lb: number): number {
  return lb / LB_PER_KG;
}

export function kgToLb(kg: number): number {
  return kg * LB_PER_KG;
}

function toTariffUnit(weightLb: number, unit: TariffUnit): number {
  return unit === "kg" ? lbToKg(weightLb) : weightLb;
}

/** Tarifa aplicable: activa, vigente en la fecha y dentro del rango de peso. */
export function pickTariff(
  tariffList: Tariff[],
  categoryId: string,
  weightLb: number,
  onDate: IsoDate,
  unit?: TariffUnit,
): Tariff | null {
  const candidates = tariffList.filter((t) => {
    if (t.category_id !== categoryId) return false;
    if (!t.active || t.deleted_at) return false;
    if (unit && t.unit !== unit) return false;
    if (t.effective_from > onDate) return false;
    if (t.effective_to && t.effective_to < onDate) return false;
    const billed = toTariffUnit(weightLb, t.unit);
    if (billed < t.min_weight) return false;
    if (t.max_weight !== null && billed > t.max_weight) return false;
    return true;
  });

  // La tarifa con rango mínimo más alto es la más específica.
  candidates.sort((a, b) => b.min_weight - a.min_weight);
  return candidates[0] ?? null;
}

/**
 * Calcula las líneas y totales de la factura.
 * Si una categoría no tiene tarifa, la línea queda en 0 y se agrega una advertencia.
 */
export function calculateInvoice(
  weights: WeightByCategory[],
  tariffList: Tariff[],
  onDate: IsoDate,
): InvoiceTotals {
  const warnings: string[] = [];
  let currency = "USD";
  let subtotal = 0;
  let totalWeightLb = 0;

  const lines: PricedLine[] = weights.map((w) => {
    const weightLb = roundWeight(Math.max(0, w.weightLb));
    totalWeightLb = roundWeight(totalWeightLb + weightLb);

    const tariff = pickTariff(tariffList, w.categoryId, weightLb, onDate);
    if (!tariff) {
      warnings.push(`Sin tarifa vigente para la categoría ${w.categoryId} (${weightLb} lb).`);
      return {
        categoryId: w.categoryId,
        description: w.description ?? null,
        weightLb,
        billedWeight: weightLb,
        unit: null,
        unitPrice: 0,
        lineTotal: 0,
        tariffId: null,
        warning: "Sin tarifa vigente",
      };
    }

    currency = tariff.currency;
    const billedWeight = toTariffUnit(weightLb, tariff.unit);
    const lineTotal = roundMoney(billedWeight * tariff.price_per_unit);
    subtotal = roundMoney(subtotal + lineTotal);

    return {
      categoryId: w.categoryId,
      description: w.description ?? null,
      weightLb,
      billedWeight: roundWeight(billedWeight),
      unit: tariff.unit,
      unitPrice: tariff.price_per_unit,
      lineTotal,
      tariffId: tariff.id,
      warning: null,
    };
  });

  return {
    lines,
    totalWeightLb: roundWeight(totalWeightLb),
    subtotal: roundMoney(subtotal),
    currency,
    warnings,
  };
}
