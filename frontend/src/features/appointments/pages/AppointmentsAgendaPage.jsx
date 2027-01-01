import { useState } from 'react'
import { Link } from 'react-router-dom'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { appointmentsApi } from '../../../api/appointmentsApi'
import { Alert } from '../../../components/Alert'
import { Input } from '../../../components/Input'
import { Layout } from '../../../components/Layout'
import { Pagination } from '../../../components/Pagination'
import { Select } from '../../../components/Select'
import { useAuth } from '../../../context/useAuth'
import { formatDateTime, todayIsoDate } from '../../../lib/dates'
import { useListParams } from '../../../lib/useListParams'
import { AppointmentActions } from '../components/AppointmentActions'
import { AppointmentReceiptLink } from '../components/AppointmentReceiptLink'
import { AppointmentStatusBadge } from '../components/AppointmentStatusBadge'
import { AttentionModal } from '../components/AttentionModal'

const SCOPE_OPTIONS = [
  { value: 'upcoming', label: 'Próximos' },
  { value: 'day', label: 'Por día' },
  { value: 'all', label: 'Todos' },
]

// Por defecto la agenda muestra lo que queda por atender: de hoy en adelante y sin cancelados.
// Hoy entero (no desde ahora) para poder registrar la asistencia de los turnos de la mañana.
function queryFor(scope, date) {
  if (scope === 'day') return { date }
  if (scope === 'upcoming') return { from: todayIsoDate(), excludeCancelled: true }
  return {}
}

export function AppointmentsAgendaPage() {
  const { scope, date, page, setFilters, setPage } = useListParams({
    scope: 'upcoming',
    date: todayIsoDate(),
  })
  const queryClient = useQueryClient()
  const { role } = useAuth()
  const portalPrefix = role === 'ADMIN' ? '/admin' : '/operador'

  const [attending, setAttending] = useState(null)

  const filters = queryFor(scope, date)

  // Cada fila ya trae el nombre del beneficiario: no hace falta cruzar con la lista de solicitantes.
  const appointmentsQuery = useQuery({
    queryKey: ['appointments', { ...filters, page }],
    queryFn: () => appointmentsApi.list({ ...filters, page }),
    placeholderData: keepPreviousData,
  })

  // Para reprogramar: solo los días que todavía tienen lugar.
  const daysQuery = useQuery({ queryKey: ['appointment-days'], queryFn: appointmentsApi.listDays })
  const bookableDays = (daysQuery.data ?? []).filter((day) => day.availableCount > 0)

  // Reprogramar o cancelar mueve el cupo de los días además de la agenda.
  function invalidateAppointments() {
    queryClient.invalidateQueries({ queryKey: ['appointments'] })
    queryClient.invalidateQueries({ queryKey: ['appointment-days'] })
  }

  const rescheduleMutation = useMutation({
    mutationFn: ({ appointmentId, appointmentDayId }) =>
      appointmentsApi.reschedule(appointmentId, appointmentDayId),
    onSuccess: invalidateAppointments,
  })

  const cancelMutation = useMutation({
    mutationFn: ({ appointmentId, reason }) => appointmentsApi.cancel(appointmentId, reason),
    onSuccess: invalidateAppointments,
  })

  const attendanceMutation = useMutation({
    mutationFn: ({ appointmentId, attended }) =>
      appointmentsApi.registerAttendance(appointmentId, attended),
    onSuccess: invalidateAppointments,
  })

  const approveMutation = useMutation({
    mutationFn: ({ appointmentId }) => appointmentsApi.approve(appointmentId),
    onSuccess: invalidateAppointments,
  })

  function isRowPending(appointmentId) {
    return [rescheduleMutation, cancelMutation, attendanceMutation, approveMutation].some(
      (mutation) => mutation.isPending && mutation.variables.appointmentId === appointmentId,
    )
  }

  const items = appointmentsQuery.data?.content ?? []
  const actionError =
    rescheduleMutation.error?.message ??
    cancelMutation.error?.message ??
    attendanceMutation.error?.message ??
    approveMutation.error?.message

  return (
    <Layout>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Turnos</h2>
          <p className="mt-1 text-sm text-slate-500">
            La agenda de atención: aprobá el comprobante subido, reprogramá, cancelá o registrá la
            asistencia del día. Los turnos se agendan desde la ficha del solicitante.
          </p>
        </div>
        <div className="flex flex-wrap items-end gap-3">
          <Link
            to={`${portalPrefix}/dias-de-atencion`}
            className="rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm font-semibold text-slate-700 hover:border-orange-300 hover:text-orange-700"
          >
            Días de atención
          </Link>
          <div className="w-36">
            <Select
              id="scope"
              label="Mostrar"
              options={SCOPE_OPTIONS}
              value={scope}
              onChange={(event) => setFilters({ scope: event.target.value })}
            />
          </div>
          {scope === 'day' && (
            <div className="w-44">
              <Input
                id="date"
                label="Día"
                type="date"
                value={date}
                onChange={(event) => setFilters({ date: event.target.value })}
              />
            </div>
          )}
        </div>
      </div>

      {actionError && (
        <div className="mt-6">
          <Alert>{actionError}</Alert>
        </div>
      )}

      <div className="mt-6">
        {appointmentsQuery.isPending && <p className="text-slate-500">Cargando turnos…</p>}
        {appointmentsQuery.isError && <Alert>{appointmentsQuery.error.message}</Alert>}
        {appointmentsQuery.data?.totalElements === 0 && (
          <p className="rounded-lg border border-dashed border-slate-300 bg-white px-6 py-10 text-center text-slate-500">
            {scope === 'day'
              ? 'No hay turnos para este día.'
              : scope === 'upcoming'
                ? 'No hay turnos agendados de hoy en adelante.'
                : 'Todavía no se agendó ningún turno. Se agendan desde la ficha del solicitante.'}
          </p>
        )}
        {items.length > 0 && (
          <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Fecha y hora</th>
                  <th className="px-4 py-3">Beneficiario</th>
                  <th className="px-4 py-3">Motivo</th>
                  <th className="px-4 py-3">Estado</th>
                  <th className="px-4 py-3">Acciones</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {items.map(({ appointment, applicantName }) => (
                  <tr key={appointment.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 font-medium text-slate-900">
                      {formatDateTime(appointment.scheduledAt)}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {applicantName ?? `Beneficiario #${appointment.applicantId}`}
                      {appointment.notes && (
                        <p className="mt-0.5 max-w-52 truncate text-xs text-slate-400" title={appointment.notes}>
                          {appointment.notes}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {appointment.assignmentId ? (
                        <Link
                          to={`/assignments/${appointment.assignmentId}`}
                          className="font-medium text-sky-700 hover:underline"
                        >
                          Retiro de anteojos
                        </Link>
                      ) : (
                        'Atención general'
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <AppointmentStatusBadge status={appointment.status} />
                      {appointment.receiptOriginalName && (
                        <div className="mt-1">
                          <AppointmentReceiptLink
                            appointmentId={appointment.id}
                            fileName={appointment.receiptOriginalName}
                          />
                        </div>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      {/* Sigue disponible tras marcar la asistencia: el orden no importa. */}
                      {['SCHEDULED', 'COMPLETED'].includes(appointment.status) && (
                        <button
                          type="button"
                          onClick={() => setAttending(appointment)}
                          className="mb-2 block text-sm font-semibold text-orange-700 hover:underline"
                        >
                          Atender
                        </button>
                      )}
                      <AppointmentActions
                        appointment={appointment}
                        days={bookableDays}
                        isPending={isRowPending(appointment.id)}
                        onReschedule={(appointmentDayId) =>
                          rescheduleMutation.mutate({ appointmentId: appointment.id, appointmentDayId })
                        }
                        onCancel={(reason) =>
                          cancelMutation.mutate({ appointmentId: appointment.id, reason })
                        }
                        onAttendance={(attended) =>
                          attendanceMutation.mutate({ appointmentId: appointment.id, attended })
                        }
                        onApprove={() => approveMutation.mutate({ appointmentId: appointment.id })}
                      />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination pageData={appointmentsQuery.data} onPageChange={setPage} />
      </div>

      {attending && (
        <AttentionModal
          appointment={attending}
          portalPrefix={portalPrefix}
          onClose={() => setAttending(null)}
        />
      )}
    </Layout>
  )
}
