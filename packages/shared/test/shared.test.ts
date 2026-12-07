import { test } from "node:test";
import assert from "node:assert/strict";

import {
  compactDate,
  generateBagCode,
  generateComboOrderCode,
  generatePackageCode,
  generateRemittanceCode,
  invoiceNumberFromPackage,
} from "../src/codes.ts";
import { calculateInvoice, lbToKg, pickTariff, roundMoney } from "../src/tariffs.ts";
import { calculateRemittance } from "../src/remesas.ts";
import { orderOutbox, resolveConflict, type OutboxEntry } from "../src/sync.ts";
import type { Tariff } from "../src/types.ts";

const base = {
  created_at: "2026-01-01T00:00:00Z",
  updated_at: "2026-01-01T00:00:00Z",
  deleted_at: null,
} as const;

function tariff(overrides: Partial<Tariff>): Tariff {
  return {
    ...base,
    id: "t1",
    category_id: "c1",
    unit: "lb",
    price_per_unit: 2,
    min_weight: 0,
    max_weight: null,
    currency: "USD",
    effective_from: "2026-01-01",
    effective_to: null,
    active: true,
    ...overrides,
  };
}

test("compactDate usa YYYYMMDD", () => {
  assert.equal(compactDate(new Date(2026, 11, 4)), "20261204");
});

test("los códigos tienen prefijo y longitud correctos", () => {
  const pkg = generatePackageCode(new Date(2026, 11, 4));
  assert.match(pkg, /^PKG-20261204-[A-Z2-9]{6}$/);
  const bag = generateBagCode(new Date(2026, 11, 4));
  assert.match(bag, /^BUL-20261204-[A-Z2-9]{4}$/);
  assert.equal(invoiceNumberFromPackage(pkg), `F-${pkg}`);
  const rem = generateRemittanceCode(new Date(2026, 11, 4));
  assert.match(rem, /^REM-20261204-[A-Z2-9]{6}$/);
  const combo = generateComboOrderCode(new Date(2026, 11, 4));
  assert.match(combo, /^CMB-20261204-[A-Z2-9]{6}$/);
});

test("pickTariff respeta rango y vigencia", () => {
  const tariffs = [
    tariff({ id: "low", min_weight: 0, max_weight: 10 }),
    tariff({ id: "high", min_weight: 10.001 }),
  ];
  assert.equal(pickTariff(tariffs, "c1", 5, "2026-06-01")?.id, "low");
  assert.equal(pickTariff(tariffs, "c1", 20, "2026-06-01")?.id, "high");
  assert.equal(pickTariff(tariffs, "c1", 5, "2025-12-31"), null);
});

test("calculateInvoice suma líneas y pesos", () => {
  const tariffs = [
    tariff({ id: "a", category_id: "alimentos", price_per_unit: 1.5 }),
    tariff({ id: "r", category_id: "ropa", price_per_unit: 3 }),
  ];
  const result = calculateInvoice(
    [
      { categoryId: "alimentos", weightLb: 10 },
      { categoryId: "ropa", weightLb: 4.5 },
    ],
    tariffs,
    "2026-06-01",
  );

  assert.equal(result.totalWeightLb, 14.5);
  assert.equal(result.subtotal, roundMoney(10 * 1.5 + 4.5 * 3));
  assert.equal(result.warnings.length, 0);
});

test("calculateInvoice advierte si falta tarifa", () => {
  const result = calculateInvoice([{ categoryId: "medicamentos", weightLb: 2 }], [], "2026-06-01");
  assert.equal(result.subtotal, 0);
  assert.equal(result.warnings.length, 1);
});

test("tarifa por kg convierte el peso", () => {
  const t = tariff({ unit: "kg", price_per_unit: 5 });
  const weightLb = 10;
  const result = calculateInvoice([{ categoryId: "c1", weightLb }], [t], "2026-06-01");
  assert.equal(result.lines[0]?.lineTotal, roundMoney(lbToKg(weightLb) * 5));
});

test("resolveConflict: gana el updated_at más reciente y empate va al servidor", () => {
  assert.equal(resolveConflict("2026-01-01T00:00:01Z", "2026-01-01T00:00:00Z"), "local");
  assert.equal(resolveConflict("2026-01-01T00:00:00Z", "2026-01-01T00:00:01Z"), "remote");
  assert.equal(resolveConflict("2026-01-01T00:00:00Z", "2026-01-01T00:00:00Z"), "equal");
});

test("calculateRemittance calcula costo, total y entrega en CUP", () => {
  const quote = calculateRemittance(100, 15, 300, "CUP");
  assert.equal(quote.amountUsd, 100);
  assert.equal(quote.feeUsd, 15);
  assert.equal(quote.totalUsd, 115);
  assert.equal(quote.deliveredAmount, 30000);
  assert.equal(quote.warnings.length, 0);
});

test("calculateRemittance entrega USD sin tasa y advierte si falta la tasa", () => {
  const usd = calculateRemittance(200, 10, null, "USD");
  assert.equal(usd.feeUsd, 20);
  assert.equal(usd.totalUsd, 220);
  assert.equal(usd.deliveredAmount, 200);
  assert.equal(usd.warnings.length, 0);

  const cup = calculateRemittance(200, 10, null, "CUP");
  assert.equal(cup.deliveredAmount, null);
  assert.equal(cup.warnings.length, 1);
});

test("calculateRemittance corrige montos y porcentajes inválidos", () => {
  const quote = calculateRemittance(-50, 150, -1, "CUP");
  assert.equal(quote.amountUsd, 0);
  assert.equal(quote.feePercent, 100);
  assert.equal(quote.feeUsd, 0);
  assert.equal(quote.totalUsd, 0);
  assert.equal(quote.deliveredAmount, null);
  assert.equal(quote.warnings.length, 3);
});

test("orderOutbox respeta el orden de dependencias", () => {
  const entries: OutboxEntry[] = [
    { id: "2", entity: "recipients", entityId: "r", operation: "insert", payload: {}, clientUpdatedAt: "2026-01-01T00:00:00Z", attempts: 0, lastError: null },
    { id: "1", entity: "customers", entityId: "c", operation: "insert", payload: {}, clientUpdatedAt: "2026-01-01T00:00:01Z", attempts: 0, lastError: null },
  ];
  assert.deepEqual(orderOutbox(entries).map((e) => e.entity), ["customers", "recipients"]);
});
