// Cálculo de remesas Miami → Holguín.
// Se ejecuta en el cliente para que funcione offline; Supabase valida al subir.
//
// Regla de negocio de Miami305:
//   costo_envio = monto_usd × porcentaje_envio / 100
//   total_cobrado = monto_usd + costo_envio
//   monto_entregado = monto_usd × tasa (si la moneda de entrega no es USD)

import { roundMoney } from "./tariffs.ts";
import type { DeliveryCurrency } from "./types.ts";

export interface RemittanceQuote {
  amountUsd: number;
  feePercent: number;
  feeUsd: number;
  totalUsd: number;
  deliveryCurrency: DeliveryCurrency;
  exchangeRate: number | null;
  deliveredAmount: number | null;
  warnings: string[];
}

export function calculateRemittance(
  amountUsd: number,
  feePercent = 15,
  exchangeRate: number | null = null,
  deliveryCurrency: DeliveryCurrency = "CUP",
): RemittanceQuote {
  const warnings: string[] = [];

  if (!Number.isFinite(amountUsd) || amountUsd < 0) {
    warnings.push("El monto de la remesa debe ser un número mayor o igual a 0.");
  }
  const amount = roundMoney(Math.max(0, Number.isFinite(amountUsd) ? amountUsd : 0));

  let percent = feePercent;
  if (!Number.isFinite(percent) || percent < 0 || percent > 100) {
    warnings.push("El porcentaje de envío debe estar entre 0 y 100.");
    percent = Math.min(100, Math.max(0, Number.isFinite(percent) ? percent : 0));
  }

  const fee = roundMoney((amount * percent) / 100);
  const total = roundMoney(amount + fee);

  let delivered: number | null = null;
  if (deliveryCurrency === "USD") {
    delivered = amount;
  } else if (exchangeRate === null) {
    warnings.push("Falta la tasa de cambio para calcular el monto a entregar.");
  } else if (!Number.isFinite(exchangeRate) || exchangeRate <= 0) {
    warnings.push("La tasa de cambio debe ser mayor que 0.");
  } else {
    delivered = roundMoney(amount * exchangeRate);
  }

  return {
    amountUsd: amount,
    feePercent: percent,
    feeUsd: fee,
    totalUsd: total,
    deliveryCurrency,
    exchangeRate,
    deliveredAmount: delivered,
    warnings,
  };
}
