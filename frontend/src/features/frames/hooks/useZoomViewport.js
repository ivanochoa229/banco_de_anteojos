import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'

const MIN_ZOOM = 1
const MAX_ZOOM = 8
const ZOOM_STEP = 1.25

/**
 * Zoom de una imagen dentro de un contenedor con scroll. Con zoom 1 entra entera; al ampliar,
 * el punto bajo el mouse (o el centro, si se usan los botones) se queda en su lugar.
 */
export function useZoomViewport(dimensions) {
  const viewportRef = useRef(null)
  const contentRef = useRef(null)
  const anchorRef = useRef(null)
  const [viewportSize, setViewportSize] = useState(null)
  const [zoom, setZoom] = useState(MIN_ZOOM)

  useEffect(() => {
    const viewport = viewportRef.current
    const observer = new ResizeObserver(([entry]) => {
      // Sin los bordes (con ellos sobran 2 px y aparece scroll) y sin descontar las barras de
      // scroll, que si no cambiarían el tamaño base al ampliar.
      const { offsetWidth, offsetHeight, clientLeft, clientTop } = entry.target
      setViewportSize({ width: offsetWidth - clientLeft * 2, height: offsetHeight - clientTop * 2 })
    })
    observer.observe(viewport)
    return () => observer.disconnect()
  }, [])

  const zoomBy = useCallback((factor, clientX, clientY) => {
    const viewport = viewportRef.current
    const content = contentRef.current
    if (!content) return
    const view = viewport.getBoundingClientRect()
    const x = clientX ?? view.left + view.width / 2
    const y = clientY ?? view.top + view.height / 2
    const rect = content.getBoundingClientRect()
    anchorRef.current = { x, y, ratioX: (x - rect.left) / rect.width, ratioY: (y - rect.top) / rect.height }
    setZoom((current) => Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, current * factor)))
  }, [])

  // El scroll se corrige con la imagen ya redimensionada y antes de pintar, para que no salte.
  useLayoutEffect(() => {
    const anchor = anchorRef.current
    if (!anchor) return
    anchorRef.current = null
    const rect = contentRef.current.getBoundingClientRect()
    viewportRef.current.scrollLeft += rect.left + anchor.ratioX * rect.width - anchor.x
    viewportRef.current.scrollTop += rect.top + anchor.ratioY * rect.height - anchor.y
  }, [zoom])

  // Listener nativo: el onWheel de React es pasivo y no deja frenar el scroll de la página.
  useEffect(() => {
    const viewport = viewportRef.current
    function handleWheel(event) {
      event.preventDefault()
      zoomBy(event.deltaY < 0 ? ZOOM_STEP : 1 / ZOOM_STEP, event.clientX, event.clientY)
    }
    viewport.addEventListener('wheel', handleWheel, { passive: false })
    return () => viewport.removeEventListener('wheel', handleWheel)
  }, [zoomBy])

  let size = null
  if (dimensions && viewportSize) {
    const fit = Math.min(viewportSize.width / dimensions.width, viewportSize.height / dimensions.height)
    size = { width: dimensions.width * fit * zoom, height: dimensions.height * fit * zoom }
  }

  return {
    viewportRef,
    contentRef,
    size,
    zoom,
    zoomIn: () => zoomBy(ZOOM_STEP),
    zoomOut: () => zoomBy(1 / ZOOM_STEP),
    canZoomIn: zoom < MAX_ZOOM,
    canZoomOut: zoom > MIN_ZOOM,
  }
}
