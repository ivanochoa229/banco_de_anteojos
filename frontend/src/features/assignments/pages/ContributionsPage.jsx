import { Link } from 'react-router-dom'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { assignmentsApi } from '../../../api/assignmentsApi'
import { Alert } from '../../../components/Alert'
import { Input } from '../../../components/Input'
import { Layout } from '../../../components/Layout'
import { Pagination } from '../../../components/Pagination'
import { formatCurrency } from '../../../lib/currency'
import { formatDateTime } from '../../../lib/dates'
import { useListParams } from '../../../lib/useListParams'
import { PAYMENT_METHOD_LABELS } from '../contribution'

export function ContributionsPage() {
  const { from, to, page, setFilters, setPage } = useListParams({ from: '', to: '' })

  const query = useQuery({
    queryKey: ['assignments', 'contributions', { from, to, page }],
    queryFn: () => assignmentsApi.listContributions({ from, to, page }),
    placeholderData: keepPreviousData,
  })
  const items = query.data?.content ?? []

  return (
    <Layout>
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Bonos contribución</h2>
          <p className="mt-1 text-sm text-slate-500">
            Los bonos registrados al confirmar cada solicitud de lente.
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <div className="w-44">
            <Input
              id="from"
              label="Desde"
              type="date"
              value={from}
              max={to || undefined}
              onChange={(event) => setFilters({ from: event.target.value })}
            />
          </div>
          <div className="w-44">
            <Input
              id="to"
              label="Hasta"
              type="date"
              value={to}
              min={from || undefined}
              onChange={(event) => setFilters({ to: event.target.value })}
            />
          </div>
        </div>
      </div>

      <div className="mt-6">
        {query.isPending && <p className="text-slate-500">Cargando bonos…</p>}
        {query.isError && <Alert>{query.error.message}</Alert>}
        {query.data?.totalElements === 0 && (
          <p className="rounded-lg border border-dashed border-slate-300 bg-white px-6 py-10 text-center text-slate-500">
            {from || to ? 'No hay bonos en esas fechas.' : 'Todavía no se registró ningún bono.'}
          </p>
        )}
        {items.length > 0 && (
          <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Fecha</th>
                  <th className="px-4 py-3">Beneficiario</th>
                  <th className="px-4 py-3">Marco</th>
                  <th className="px-4 py-3">Importe</th>
                  <th className="px-4 py-3">Medio / motivo</th>
                  <th className="px-4 py-3">Registró</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {items.map(({ contribution, applicantName, frameSealCode, registeredByName }) => (
                  <tr key={contribution.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3 font-medium text-slate-900">
                      {formatDateTime(contribution.registeredAt)}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {applicantName ?? `Beneficiario #${contribution.applicantId}`}
                    </td>
                    <td className="px-4 py-3">
                      <Link
                        to={`/admin/asignaciones/${contribution.assignmentId}`}
                        className="font-medium text-sky-700 hover:underline"
                      >
                        {frameSealCode}
                      </Link>
                      {contribution.assignmentCancelledAt && (
                        <p className="text-xs text-red-700">Solicitud cancelada</p>
                      )}
                    </td>
                    <td className="px-4 py-3 text-slate-900">
                      {contribution.exempt ? 'Eximido' : formatCurrency(contribution.amount)}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {contribution.exempt
                        ? contribution.exemptionReason
                        : PAYMENT_METHOD_LABELS[contribution.paymentMethod]}
                    </td>
                    <td className="px-4 py-3 text-slate-600">{registeredByName ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination pageData={query.data} onPageChange={setPage} />
      </div>
    </Layout>
  )
}
