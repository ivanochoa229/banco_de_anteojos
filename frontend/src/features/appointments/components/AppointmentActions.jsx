import { useState } from 'react'
import { Button } from '../../../components/Button'
import { Input } from '../../../components/Input'
import { Select } from '../../../components/Select'
import { appointmentDayLabel } from '../labels'

// Todas las acciones de la fila comparten tamaño; el color marca la jerarquía.
const ACTION = 'rounded-lg border px-2.5 py-1.5 text-xs font-semibold transition'
const ACTION_PRIMARY = `${ACTION} border-orange-600 bg-orange-600 text-white hover:bg-orange-700`
const ACTION_APPROVE = `${ACTION} border-green-600 bg-white text-green-700 hover:bg-green-50`
const ACTION_DANGER = `${ACTION} border-slate-200 bg-white text-red-700 hover:border-red-300 hover:bg-red-50`
const ACTION_QUIET = `${ACTION} border-transparent text-slate-500 hover:bg-slate-100 hover:text-slate-800`
const ROW = 'flex items-center gap-1.5 whitespace-nowrap'

/**
 * Acciones de un turno. En PENDING_PAYMENT solo se espera el comprobante (o se cancela para liberar
 * la franja). En PENDING_REVIEW el administrativo revisó el comprobante: aprueba (queda
 * SCHEDULED / aceptado) o cancela si tiene un problema. Ya SCHEDULED, registra la asistencia del
 * día (asistió/faltó), reprograma a otro día de atención (`days`, ya filtrado a los que tienen
 * lugar) o cancela. Reprogramar y cancelar despliegan su mini-formulario
 * en el lugar, igual que la cancelación de una asignación: confirmar de un click sin dato de
 * respaldo invita a errores.
 */
export function AppointmentActions({
  appointment,
  days,
  onReschedule,
  onCancel,
  onAttendance,
  onApprove,
  onAttend,
  isPending,
}) {
  // 'idle' | 'rescheduling' | 'cancelling'
  const [mode, setMode] = useState('idle')
  const [newDayId, setNewDayId] = useState('')
  const [reason, setReason] = useState('')

  const attendButton = onAttend && ['SCHEDULED', 'COMPLETED'].includes(appointment.status) && (
    <button type="button" onClick={onAttend} className={ACTION_PRIMARY}>
      Atender
    </button>
  )

  const isActionable = ['SCHEDULED', 'PENDING_REVIEW', 'PENDING_PAYMENT'].includes(appointment.status)
  if (!isActionable) {
    return attendButton || <span className="text-sm text-slate-400">—</span>
  }

  if (mode === 'rescheduling') {
    // Moverlo al mismo día no tiene sentido: el backend lo rechaza.
    const otherDays = days.filter((day) => day.id !== appointment.appointmentDayId)
    return (
      <form
        onSubmit={(event) => {
          event.preventDefault()
          if (newDayId) onReschedule(Number(newDayId))
        }}
        className="flex flex-wrap items-end gap-2"
      >
        <div className="w-80">
          {otherDays.length === 0 ? (
            <p className="text-sm text-slate-500">No hay otro día de atención con lugar.</p>
          ) : (
            <Select
              id={`new-day-${appointment.id}`}
              label="Nuevo día"
              required
              placeholder="Elegí un día"
              options={otherDays.map((day) => ({ value: day.id, label: appointmentDayLabel(day) }))}
              value={newDayId}
              onChange={(event) => setNewDayId(event.target.value)}
            />
          )}
        </div>
        <Button type="submit" disabled={isPending || !newDayId} className="px-3 py-2 text-sm">
          {isPending ? 'Reprogramando…' : 'Confirmar'}
        </Button>
        <button
          type="button"
          onClick={() => setMode('idle')}
          className="px-2 py-2 text-sm font-medium text-slate-500 hover:underline"
        >
          Volver
        </button>
      </form>
    )
  }

  if (mode === 'cancelling') {
    return (
      <form
        onSubmit={(event) => {
          event.preventDefault()
          onCancel(reason.trim())
        }}
        className="flex flex-wrap items-end gap-2"
      >
        <div className="w-56">
          <Input
            id={`reason-${appointment.id}`}
            label="Motivo (opcional)"
            maxLength={255}
            placeholder="Viaja esa semana"
            value={reason}
            onChange={(event) => setReason(event.target.value)}
          />
        </div>
        <Button
          type="submit"
          disabled={isPending}
          className="bg-red-700 px-3 py-2 text-sm text-white hover:bg-red-800"
        >
          {isPending ? 'Cancelando…' : 'Confirmar'}
        </Button>
        <button
          type="button"
          onClick={() => setMode('idle')}
          className="px-2 py-2 text-sm font-medium text-slate-500 hover:underline"
        >
          Volver
        </button>
      </form>
    )
  }

  const button = (label, className, onClick) => (
    <button
      type="button"
      onClick={onClick}
      disabled={isPending}
      className={`${className} disabled:opacity-60`}
    >
      {label}
    </button>
  )

  if (appointment.status === 'PENDING_PAYMENT') {
    return (
      <div className={ROW}>
        <span className="mr-1 text-xs text-slate-500">Esperando el comprobante</span>
        {button('Cancelar', ACTION_DANGER, () => setMode('cancelling'))}
      </div>
    )
  }

  if (appointment.status === 'PENDING_REVIEW') {
    return (
      <div className={ROW}>
        {button('Aprobar', ACTION_APPROVE, onApprove)}
        {button('Cancelar', ACTION_DANGER, () => setMode('cancelling'))}
      </div>
    )
  }

  return (
    <div className={ROW}>
      {attendButton}
      {button('Asistió', ACTION_APPROVE, () => onAttendance(true))}
      {button('Faltó', ACTION_DANGER, () => onAttendance(false))}
      <span aria-hidden="true" className="mx-1 h-5 w-px bg-slate-200" />
      {button('Reprogramar', ACTION_QUIET, () => setMode('rescheduling'))}
      {button('Cancelar', ACTION_QUIET, () => setMode('cancelling'))}
    </div>
  )
}
