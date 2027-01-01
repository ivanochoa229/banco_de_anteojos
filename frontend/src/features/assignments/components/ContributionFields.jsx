import { Input } from '../../../components/Input'
import { Select } from '../../../components/Select'
import { PAYMENT_METHOD_LABELS } from '../contribution'

const METHOD_OPTIONS = Object.entries(PAYMENT_METHOD_LABELS).map(([value, label]) => ({ value, label }))

export function ContributionFields({ values, onChange, errors }) {
  function set(changes) {
    onChange({ ...values, ...changes })
  }

  return (
    <fieldset className="space-y-3 rounded-lg border border-slate-200 p-4">
      <legend className="px-1 text-sm font-semibold text-slate-700">Bono contribución</legend>
      {values.exempt ? (
        <Input
          id="exemptionReason"
          label="Motivo de la eximición"
          maxLength={255}
          value={values.exemptionReason}
          onChange={(event) => set({ exemptionReason: event.target.value })}
          error={errors.exemptionReason}
        />
      ) : (
        <div className="grid gap-3 sm:grid-cols-2">
          <Input
            id="amount"
            label="Importe ($)"
            type="number"
            inputMode="decimal"
            min="0"
            step="0.01"
            value={values.amount}
            onChange={(event) => set({ amount: event.target.value })}
            error={errors.amount}
          />
          <Select
            id="paymentMethod"
            label="Medio de pago"
            placeholder="Elegí el medio"
            options={METHOD_OPTIONS}
            value={values.paymentMethod}
            onChange={(event) => set({ paymentMethod: event.target.value })}
            error={errors.paymentMethod}
          />
        </div>
      )}
      <label className="flex items-center gap-2 text-sm text-slate-700">
        <input
          type="checkbox"
          checked={values.exempt}
          onChange={(event) => set({ exempt: event.target.checked })}
          className="h-4 w-4 accent-sky-700"
        />
        Eximir del bono
      </label>
    </fieldset>
  )
}
