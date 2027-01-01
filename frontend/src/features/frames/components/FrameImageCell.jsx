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
 * Se guardan dos archivos: la foto tal como se subió y la recortada. La recortada es lo que el probador virtual superpone sobre la cara (RF-18), así que
 * necesita el fondo transparente. El recorte corre en el navegador (useBackgroundRemoval) antes
 * de subir: acepta JPG, PNG o WEBP (foto de cámara o archivo) y la procesada sale siempre como
 * PNG con canal alfa. Si el recorte falla no se sube nada — el marco queda sin foto, no bloquea la carga.
 *
 * El recorte automático no siempre perfora bien el hueco del cristal (marcos oscuros, sombra
 * del propio vidrio): antes de subir se muestra un editor con pincel de borrado para que el
 * operador termine de limpiarlo a mano.
 */
export function FrameImageCell({ frame }) {
  const queryClient = useQueryClient()
  const inputRef = useRef(null)
  const [validationError, setValidationError] = useState(null)
  // { original, cutOut } mientras el operador retoca el recorte.
  const [editing, setEditing] = useState(null)
  const { isProcessing, process: removeBackground } = useBackgroundRemoval()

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

    try {
      const cutOut = await removeBackground(file)
      setEditing({ original: file, cutOut })
    } catch (removalError) {
      setValidationError(removalError.message)
    }
  }

  function handleEditorConfirm(blob) {
    setEditing(null)
    uploadMutation.mutate({
      processed: new File([blob], 'marco.png', { type: 'image/png' }),
      original: editing.original,
    })
  }

  const isBusy = isProcessing || uploadMutation.isPending
  const error = validationError ?? uploadMutation.error?.message

  return (
    <div>
      {!frame.imageOriginalName && <span className="text-slate-400">Sin foto</span>}

      {frame.sourcePhotoName && <OriginalPhotoLink frameId={frame.id} />}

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
            : frame.imageOriginalName
              ? 'Reemplazar'
              : 'Subir'}
      </button>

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
