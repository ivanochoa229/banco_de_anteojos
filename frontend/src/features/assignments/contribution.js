export const PAYMENT_METHOD_LABELS = { CASH: 'Efectivo', TRANSFER: 'Transferencia' }

export const EMPTY_CONTRIBUTION = { amount: '', paymentMethod: '', exempt: false, exemptionReason: '' }

// Mismas reglas que el backend: eximido lleva motivo; si no, importe y medio de pago.
export function contributionErrors({ amount, paymentMethod, exempt, exemptionReason }) {
  if (exempt) {
    return { exemptionReason: exemptionReason.trim() ? null : 'Escribí por qué se exime' }
  }
  return {
    amount: Number(amount) > 0 ? null : 'Ingresá el importe',
    paymentMethod: paymentMethod ? null : 'Elegí el medio de pago',
  }
}

export function contributionPayload({ amount, paymentMethod, exempt, exemptionReason }) {
  if (exempt) return { exempt: true, exemptionReason: exemptionReason.trim() }
  return { amount: Number(amount), paymentMethod }
}
