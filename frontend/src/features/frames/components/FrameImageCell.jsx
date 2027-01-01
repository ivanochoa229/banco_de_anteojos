import { useRef, useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { framesApi } from '../../../api/framesApi'
import { useBackgroundRemoval } from '../hooks/useBackgroundRemoval'
import { FrameImageEditor } from './FrameImageEditor'
import { OriginalPhotoLink } from './OriginalPhotoLink'

const MAX_FILE_BYTES = 10 * 1024 * 1024
// Los formatos que el backend acepta para la foto original.
const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp']

function validateFile(file) {
  if (!ACCEPTED_TYPES.includes(file.type)) return 'Elegí una foto JPG, PNG o WEBP'
  if (file.size > MAX_FILE_BYTES) return 'El archivo supera los 10 MB'
  return null
}

/**
 * La foto original se guarda siempre. La recortada, que es lo que el probador virtual superpone
 * sobre la cara (RF-18), es opcional: la decide el operador con la casilla antes de subir. Si la
 * pide, el recorte corre en el navegador (useBackgroundRemoval) y sale como PNG con canal alfa; si
 * falla no se sube nada, y puede destildar la casilla para guardar solo la foto.
 *
 * El recorte automático no siempre perfora bien el hueco del cristal (marcos oscuros, sombra
 * del propio vidrio): antes de subir se muestra un editor con pincel de borrado para que el
 * operador termine de limpiarlo a mano. "Editar recorte" vuelve a abrir en el mismo editor la
 * recortada ya guardada; al confirmar se reemplaza solo esa, la original no cambia.
 */
export function FrameImageCell({ frame }) {
  const queryClient = useQueryClient()
  const inputRef = useRef(null)
  const [validationError, setValidationError] = useState(null)
  const [forTryOn, setForTryOn] = useState(true)
  // { original, cutOut } mientras el operador retoca el recorte.
  const [editing, setEditing] = useState(null)
  const { isProcessing, process: removeBackground } = useBackgroundRemoval()
  const [isOpening, setIsOpening] = useState(false)

  const uploadMutation = useMutation({
    mutationFn: ({ processed, original }) => framesApi.uploadImage(frame.id, processed, original),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['frames'] })
      // La tabla también vive en la ficha del donante, que cachea su lista aparte. El id va
      // como string porque esa página arma la key con el parámetro de la URL.
      queryClient.invalidateQueries({ queryKey: ['donors', String(frame.donorId), 'frames'] })
    },
  })

  async function handleChange(event) {
    const file = event.target.files[0]
    event.target.value = ''
    if (!file) return

    const error = validateFile(file)
    setValidationError(error)
    if (error) return

    if (!forTryOn) {
      uploadMutation.mutate({ original: file })
      return
    }

    try {
      const cutOut = await removeBackground(file)
      setEditing({ original: file, cutOut })
    } catch (removalError) {
      setValidationError(removalError.message)
    }
  }

  async function handleEditCutOut() {
    setValidationError(null)
    uploadMutation.reset()
    setIsOpening(true)
    try {
      const { url } = await framesApi.getImage(frame.id)
      // El editor lee los píxeles: la imagen se baja entera en vez de apuntar un <img> a la URL.
      const response = await fetch(url)
      if (!response.ok) throw new Error()
      setEditing({ cutOut: await response.blob() })
    } catch {
      setValidationError('No se pudo abrir el recorte. Probá de nuevo.')
    } finally {
      setIsOpening(false)
    }
  }

  function handleEditorConfirm(blob) {
    setEditing(null)
    uploadMutation.mutate({
      processed: new File([blob], 'marco.png', { type: 'image/png' }),
      original: editing.original,
    })
  }

  const isBusy = isProcessing || isOpening || uploadMutation.isPending
  const error = validationError ?? uploadMutation.error?.message

  return (
    <div>
      {!frame.imageOriginalName && (
        <span className="text-slate-400">
          {frame.sourcePhotoName ? 'No está en el probador' : 'Sin foto'}
        </span>
      )}

      {frame.sourcePhotoName && <OriginalPhotoLink frameId={frame.id} />}

      {frame.imageOriginalName && (
        <button
          type="button"
          onClick={handleEditCutOut}
          disabled={isBusy}
          className="mt-1 block text-sm font-medium text-sky-700 hover:underline disabled:text-slate-400 disabled:no-underline"
        >
          {isOpening ? 'Abriendo…' : 'Editar recorte'}
        </button>
      )}

      {/* capture="environment" hace que el celular ofrezca cámara o galería; en desktop es
          un input de archivo común. */}
      <input
        ref={inputRef}
        type="file"
        accept={ACCEPTED_TYPES.join(',')}
        capture="environment"
        onChange={handleChange}
        className="hidden"
      />
      <button
        type="button"
        onClick={() => inputRef.current?.click()}
        disabled={isBusy}
        className="mt-1 block text-sm font-medium text-slate-500 hover:text-slate-700 hover:underline disabled:text-slate-300 disabled:no-underline"
      >
        {isProcessing
          ? 'Recortando fondo…'
          : uploadMutation.isPending
            ? 'Subiendo…'
            : frame.imageOriginalName || frame.sourcePhotoName
              ? 'Reemplazar'
              : 'Subir'}
      </button>

      <label className="mt-1 flex items-center gap-2 text-sm text-slate-600">
        <input
          type="checkbox"
          checked={forTryOn}
          onChange={(event) => setForTryOn(event.target.checked)}
          disabled={isBusy}
        />
        Usar en el probador
      </label>
      {!forTryOn && frame.imageOriginalName && (
        <p className="mt-1 text-sm text-amber-700">
          Al reemplazar la foto, el marco se quita del probador.
        </p>
      )}

      {error && <p className="mt-1 text-sm text-red-600">{error}</p>}

      {editing && (
        <FrameImageEditor
          imageFile={editing.cutOut}
          onConfirm={handleEditorConfirm}
          onCancel={() => setEditing(null)}
        />
      )}
    </div>
  )
}
