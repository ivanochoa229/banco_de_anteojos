import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { applicantsApi } from '../../../api/applicantsApi'
import { assignmentsApi } from '../../../api/assignmentsApi'
import { Alert } from '../../../components/Alert'
import { Modal } from '../../../components/Modal'
import { formatDateTime } from '../../../lib/dates'
import { PrescriptionFileLink } from '../../applicants/components/PrescriptionFileLink'
import { AssignmentStageBadge } from '../../assignments/components/AssignmentStageBadge'
import { ContributionSummary } from '../../assignments/components/ContributionSummary'
import { NewAssignmentSection } from '../../assignments/components/NewAssignmentSection'
import { assignmentStage } from '../../assignments/labels'

function Field({ label, children }) {
  return (
    <div className="flex justify-between gap-4">
      <dt className="text-slate-500">{label}</dt>
      <dd className="text-right font-medium text-slate-900">{children}</dd>
    </div>
  )
}

/** La solicitud que ya está en curso: qué marco es, por dónde va y qué pasó con el bono. */
function LiveAssignment({ assignment, portalPrefix }) {
  const detailQuery = useQuery({
    queryKey: ['assignments', String(assignment.id)],
    queryFn: () => assignmentsApi.get(assignment.id),
  })

  if (detailQuery.isPending) return <p className="text-slate-500">Cargando la solicitud…</p>
  if (detailQuery.isError) return <Alert>{detailQuery.error.message}</Alert>

  const { frame, contribution } = detailQuery.data
  return (
    <section>
      <h3 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
        Solicitud en curso
      </h3>
      <dl className="mt-3 space-y-2 rounded-lg border border-slate-200 bg-white p-5 text-sm">
        <Field label="Marco">{frame.sealCode}</Field>
        <Field label="Estado">
          <AssignmentStageBadge assignment={assignment} />
        </Field>
        <Field label="Bono contribución">
          <ContributionSummary contribution={contribution} />
        </Field>
      </dl>
      <Link
        to={`${portalPrefix}/asignaciones/${assignment.id}`}
        className="mt-3 inline-block text-sm font-medium text-sky-700 hover:underline"
      >
        Ver la trazabilidad
      </Link>
    </section>
  )
}

/** Atención de quien llega con turno: sus datos, la receta y la solicitud del lente. */
export function AttentionModal({ appointment, portalPrefix, onClose }) {
  const applicantId = String(appointment.applicantId)
  // Al confirmar, el formulario se queda mostrando el resultado (y su advertencia de ANSES)
  // en vez de saltar al resumen de la solicitud recién creada.
  const [confirmed, setConfirmed] = useState(false)

  const applicantQuery = useQuery({
    queryKey: ['applicants', applicantId],
    queryFn: () => applicantsApi.get(applicantId),
  })
  const eligibilityQuery = useQuery({
    queryKey: ['applicants', applicantId, 'eligibility'],
    queryFn: () => applicantsApi.getEligibility(applicantId),
  })
  const prescriptionsQuery = useQuery({
    queryKey: ['applicants', applicantId, 'prescriptions'],
    queryFn: () => applicantsApi.listPrescriptions(applicantId),
  })
  const assignmentsQuery = useQuery({
    queryKey: ['applicants', applicantId, 'assignments'],
    queryFn: () => assignmentsApi.listByApplicant(applicantId),
  })

  const applicant = applicantQuery.data
  const eligibility = eligibilityQuery.data
  const prescription = prescriptionsQuery.data?.[0]
  const liveAssignment = assignmentsQuery.data?.find(
    (assignment) => !['DELIVERED', 'CANCELLED'].includes(assignmentStage(assignment)),
  )
  const error =
    applicantQuery.error ?? eligibilityQuery.error ?? prescriptionsQuery.error ?? assignmentsQuery.error

  return (
    <Modal title={`Turno del ${formatDateTime(appointment.scheduledAt)}`} onClose={onClose}>
      {error && <Alert>{error.message}</Alert>}

      {applicant && (
        <dl className="space-y-2 rounded-lg border border-slate-200 bg-white p-5 text-sm">
          <Field label="Nombre">
            {applicant.lastName}, {applicant.firstName}
          </Field>
          <Field label="DNI">{applicant.dni}</Field>
          <Field label="Contacto">{applicant.phone ?? applicant.email ?? '—'}</Field>
          {eligibility && (
            <Field label="Negativa de ANSES">
              {eligibility.eligible ? 'Vigente' : eligibility.warning}
            </Field>
          )}
          {prescriptionsQuery.isSuccess && (
            <Field label="Receta médica">
              {!prescription && (
                <Link
                  to={`${portalPrefix}/solicitantes/${applicantId}/prescriptions`}
                  className="text-amber-700 underline"
                >
                  Sin cargar. Cargarla
                </Link>
              )}
              {prescription?.fileOriginalName && (
                <PrescriptionFileLink
                  fetchFile={() => applicantsApi.getPrescriptionFile(applicantId, prescription.id)}
                  fileName={prescription.fileOriginalName}
                />
              )}
              {prescription && !prescription.fileOriginalName && 'Cargada sin archivo'}
            </Field>
          )}
          {appointment.notes && <Field label="Nota del turno">{appointment.notes}</Field>}
        </dl>
      )}

      {assignmentsQuery.isSuccess && (
        <div className="mt-5">
          {liveAssignment && !confirmed ? (
            <LiveAssignment assignment={liveAssignment} portalPrefix={portalPrefix} />
          ) : (
            <NewAssignmentSection
              applicantId={applicantId}
              title="Solicitud del lente"
              submitLabel="Confirmar solicitud"
              onCreated={() => setConfirmed(true)}
            />
          )}
        </div>
      )}
    </Modal>
  )
}
