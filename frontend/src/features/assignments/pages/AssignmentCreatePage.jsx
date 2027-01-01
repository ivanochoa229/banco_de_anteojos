import { Link, useParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { applicantsApi } from '../../../api/applicantsApi'
import { assignmentsApi } from '../../../api/assignmentsApi'
import { Alert } from '../../../components/Alert'
import { Layout } from '../../../components/Layout'
import { formatDateTime } from '../../../lib/dates'
import { AssignmentStageBadge } from '../components/AssignmentStageBadge'
import { NewAssignmentSection } from '../components/NewAssignmentSection'

export function AssignmentCreatePage() {
  const { applicantId } = useParams()

  const applicantQuery = useQuery({
    queryKey: ['applicants', applicantId],
    queryFn: () => applicantsApi.get(applicantId),
  })

  const assignmentsQuery = useQuery({
    queryKey: ['applicants', applicantId, 'assignments'],
    queryFn: () => assignmentsApi.listByApplicant(applicantId),
  })

  const applicant = applicantQuery.data
  const assignments = assignmentsQuery.data ?? []

  return (
    <Layout>
      <div className="flex items-center justify-between">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Asignar un marco</h2>
          {applicant && (
            <p className="mt-1 text-sm text-slate-500">
              {applicant.lastName}, {applicant.firstName} · DNI {applicant.dni}
            </p>
          )}
        </div>
        <Link to="/applicants" className="text-sm font-medium text-sky-700 hover:underline">
          Volver a solicitantes
        </Link>
      </div>

      {applicantQuery.isError && (
        <div className="mt-6">
          <Alert>{applicantQuery.error.message}</Alert>
        </div>
      )}

      {assignments.length > 0 && (
        <section className="mt-6">
          <h3 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
            Asignaciones anteriores
          </h3>
          <ul className="mt-3 divide-y divide-slate-100 rounded-lg border border-slate-200 bg-white">
            {assignments.map((assignment) => (
              <li key={assignment.id} className="flex items-center justify-between px-4 py-3 text-sm">
                <Link
                  to={`/assignments/${assignment.id}`}
                  className="font-medium text-sky-700 hover:underline"
                >
                  {formatDateTime(assignment.assignedAt)}
                </Link>
                <AssignmentStageBadge assignment={assignment} />
              </li>
            ))}
          </ul>
        </section>
      )}

      <section className="mt-8">
        <NewAssignmentSection applicantId={applicantId} title="Nueva asignación" />
      </section>
    </Layout>
  )
}
