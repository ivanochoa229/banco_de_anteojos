import { useEffect, useRef } from 'react'

/**
 * <dialog> nativo: trae el foco atrapado, Escape para cerrar y el fondo oscurecido sin dependencias.
 * Se monta abierto; cerrarlo es desmontarlo (onClose). Un clic afuera no lo cierra a propósito:
 * se perdería el formulario a medio cargar.
 */
export function Modal({ title, onClose, children }) {
  const dialogRef = useRef(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog.open) dialog.showModal()
  }, [])

  return (
    <dialog
      ref={dialogRef}
      onClose={onClose}
      aria-label={title}
      className="m-auto max-h-[90vh] w-[min(42rem,calc(100vw-2rem))] overflow-y-auto rounded-2xl bg-slate-50 p-0 text-slate-800 shadow-xl backdrop:bg-slate-900/50"
    >
      <div className="sticky top-0 z-10 flex items-center justify-between gap-4 border-b border-slate-200 bg-white px-5 py-3">
        <h2 className="text-lg font-semibold text-slate-900">{title}</h2>
        <button
          type="button"
          onClick={onClose}
          className="text-sm font-medium text-slate-500 hover:underline"
        >
          Cerrar
        </button>
      </div>
      <div className="p-5">{children}</div>
    </dialog>
  )
}
