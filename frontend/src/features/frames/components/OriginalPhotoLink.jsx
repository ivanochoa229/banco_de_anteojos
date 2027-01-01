import { useState } from 'react'
import { framesApi } from '../../../api/framesApi'

/**
 * La presigned URL vence a los pocos minutos: se pide al hacer clic. La pestaña se abre antes del
 * await: si se abriera después, el navegador la bloquearía (ver DeliveryPhotoLink).
 */
export function OriginalPhotoLink({ frameId }) {
  const [isOpening, setIsOpening] = useState(false)
  const [error, setError] = useState(null)

  async function handleClick() {
    setError(null)
    setIsOpening(true)
    const tab = window.open('', '_blank')
    if (tab) tab.opener = null
    try {
      const { url } = await framesApi.getOriginalImage(frameId)
      if (tab) tab.location = url
      else window.location.assign(url)
    } catch (caught) {
      tab?.close()
      setError(caught.message)
    } finally {
      setIsOpening(false)
    }
  }

  return (
    <div>
      <button
        type="button"
        onClick={handleClick}
        disabled={isOpening}
        className="mt-1 block text-sm font-medium text-sky-700 hover:underline disabled:text-slate-400 disabled:no-underline"
      >
        {isOpening ? 'Abriendo…' : 'Ver original'}
      </button>
      {error && <p className="mt-1 text-sm text-red-600">{error}</p>}
    </div>
  )
}
