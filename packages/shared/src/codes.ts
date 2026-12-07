// Generación de códigos legibles y únicos que funcionan offline.
// El servidor valida la unicidad al sincronizar; el sufijo aleatorio reduce colisiones.

const ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sin caracteres ambiguos (I, O, 0, 1)

function randomSuffix(length: number): string {
  const bytes = new Uint8Array(length);
  if (typeof crypto !== "undefined" && "getRandomValues" in crypto) {
    crypto.getRandomValues(bytes);
  } else {
    for (let i = 0; i < length; i += 1) bytes[i] = Math.floor(Math.random() * 256);
  }
  let out = "";
  for (let i = 0; i < length; i += 1) {
    out += ALPHABET[bytes[i]! % ALPHABET.length];
  }
  return out;
}

/** Fecha compacta YYYYMMDD en hora local del dispositivo. */
export function compactDate(date: Date = new Date()): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}${m}${d}`;
}

/** Código de paquete: PKG-YYYYMMDD-XXXXXX (6 caracteres aleatorios). */
export function generatePackageCode(date: Date = new Date()): string {
  return `PKG-${compactDate(date)}-${randomSuffix(6)}`;
}

/** Código de bulto/maletín: BUL-YYYYMMDD-XXXX (4 caracteres aleatorios). */
export function generateBagCode(date: Date = new Date()): string {
  return `BUL-${compactDate(date)}-${randomSuffix(4)}`;
}

/** Número de factura a partir del código del paquete: F-<código>. */
export function invoiceNumberFromPackage(packageCode: string): string {
  return `F-${packageCode}`;
}

/** Código de remesa: REM-YYYYMMDD-XXXXXX. */
export function generateRemittanceCode(date: Date = new Date()): string {
  return `REM-${compactDate(date)}-${randomSuffix(6)}`;
}

/** Código de orden de combo: CMB-YYYYMMDD-XXXXXX. */
export function generateComboOrderCode(date: Date = new Date()): string {
  return `CMB-${compactDate(date)}-${randomSuffix(6)}`;
}
