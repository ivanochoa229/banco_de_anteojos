import { formatCurrency } from '../../../lib/currency'
import { formatDateTime } from '../../../lib/dates'
import { PAYMENT_METHOD_LABELS } from '../contribution'

export function ContributionSummary({ contribution }) {
  if (!contribution) return <span className="text-slate-400">Sin registro</span>

  return (
    <span>
      {contribution.exempt
        ? `Eximido: ${contribution.exemptionReason}`
        : `${formatCurrency(contribution.amount)} · ${PAYMENT_METHOD_LABELS[contribution.paymentMethod]}`}
      <span className="block text-xs font-normal text-slate-400">
        {formatDateTime(contribution.registeredAt)}
      </span>
    </span>
  )
}
