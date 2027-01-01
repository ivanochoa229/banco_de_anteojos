import { useEffect, useRef, useState } from 'react'
import { Button } from '../../../components/Button'
import { useZoomViewport } from '../hooks/useZoomViewport'
import { cropToContent } from '../lib/cropToContent'

const BRUSH_SIZES = [
  { value: 20, label: 'Chico' },
  { value: 45, label: 'Mediano' },
  { value: 90, label: 'Grande' },
]

const TOOLS = [
  { value: 'brush', label: 'Pincel' },
  { value: 'wand', label: 'Varita mágica' },
  { value: 'lasso', label: 'Lazo' },
  { value: 'pan', label: 'Mover' },
]

const TOOL_HINTS = {
  brush: 'Pintá sobre el relleno sobrante para borrarlo.',
  wand: 'Hacé click sobre el relleno: borra toda la zona conectada de color parecido de una.',
  lasso:
    'Hacé clicks alrededor de lo que sobra y cerrá en el primer punto (o con Enter): se borra todo lo de adentro. Retroceso saca el último punto.',
  pan: 'Arrastrá para moverte por la imagen ampliada.',
}

// Distancia en pantalla al primer punto del lazo con la que un click cierra el contorno.
const LASSO_CLOSE_DISTANCE = 10

// Tolerancia de color de la varita: un click borra toda la región conectada de tono parecido,
// no solo el píxel exacto (como pintar con balde en un editor de imágenes).
const WAND_COLOR_TOLERANCE = 30

// Fondo a cuadros clásico para que se note la transparencia real detrás del PNG.
const CHECKERBOARD_STYLE = {
  backgroundImage:
    'linear-gradient(45deg, #cbd5e1 25%, transparent 25%), linear-gradient(-45deg, #cbd5e1 25%, transparent 25%), linear-gradient(45deg, transparent 75%, #cbd5e1 75%), linear-gradient(-45deg, transparent 75%, #cbd5e1 75%)',
  backgroundSize: '20px 20px',
  backgroundPosition: '0 0, 0 10px, 10px -10px, -10px 0px',
}

// Un resto claro no se nota sobre los cuadros grises, ni uno oscuro sobre negro: el operador elige
// el fondo contra el que mejor se ve lo que falta borrar. Es solo visual, no se guarda en el PNG.
const BACKGROUNDS = [
  { label: 'Cuadros', style: CHECKERBOARD_STYLE },
  { label: 'Blanco', style: { backgroundColor: '#ffffff' } },
  { label: 'Negro', style: { backgroundColor: '#000000' } },
  { label: 'Verde', style: { backgroundColor: '#22c55e' } },
  { label: 'Fucsia', style: { backgroundColor: '#d946ef' } },
]

/**
 * Borrado manual (pincel, varita y lazo) sobre el PNG ya recortado, para cuando el algoritmo
 * automático deja relleno sin perforar (marcos oscuros, sombras del propio cristal — casos que el recorte
 * automático no resuelve del todo). El operador termina de limpiarlo a mano antes de subir.
 */
export function FrameImageEditor({ imageFile, onConfirm, onCancel }) {
  const canvasRef = useRef(null)
  const bitmapRef = useRef(null)
  const cursorCanvasRef = useRef(null)
  const historyRef = useRef([])
  const isDrawingRef = useRef(false)
  const panStartRef = useRef(null)
  const [lassoPoints, setLassoPoints] = useState([])
  const [hoverPoint, setHoverPoint] = useState(null)
  const [brushSize, setBrushSize] = useState(BRUSH_SIZES[1].value)
  const [tool, setTool] = useState('brush')
  const [canUndo, setCanUndo] = useState(false)
  const [background, setBackground] = useState(BACKGROUNDS[0])
  const [dimensions, setDimensions] = useState(null)
  const { viewportRef, contentRef, size, zoom, zoomIn, zoomOut, canZoomIn, canZoomOut } =
    useZoomViewport(dimensions)
  const isSized = size !== null

  useEffect(() => {
    let cancelled = false
    async function load() {
      const bitmap = await createImageBitmap(imageFile)
      if (cancelled) return
      bitmapRef.current = bitmap
      setDimensions({ width: bitmap.width, height: bitmap.height })
    }
    load()
    return () => {
      cancelled = true
    }
  }, [imageFile])

  // Los canvas aparecen recién cuando se midió el contenedor: la imagen se dibuja en ese momento.
  useEffect(() => {
    if (isSized) canvasRef.current.getContext('2d').drawImage(bitmapRef.current, 0, 0)
  }, [isSized])

  // Capa de guías: el círculo del pincel o el contorno del lazo.
  useEffect(() => {
    const overlay = cursorCanvasRef.current
    if (!overlay) return
    const ctx = overlay.getContext('2d')
    ctx.clearRect(0, 0, overlay.width, overlay.height)

    // Borde claro debajo de uno oscuro: la guía se ve sobre cualquiera de los fondos.
    function strokeVisible(lineWidth) {
      ctx.strokeStyle = 'rgba(255, 255, 255, 0.9)'
      ctx.lineWidth = lineWidth * 3
      ctx.stroke()
      ctx.strokeStyle = 'rgba(15, 23, 42, 0.9)'
      ctx.lineWidth = lineWidth
      ctx.stroke()
    }

    // Píxeles de imagen por píxel de pantalla: el lazo se ve igual de fino con cualquier zoom.
    const pixel = overlay.width / overlay.getBoundingClientRect().width

    if (tool === 'brush' && hoverPoint) {
      ctx.beginPath()
      ctx.arc(hoverPoint.x, hoverPoint.y, brushSize / 2, 0, Math.PI * 2)
      strokeVisible(pixel)
    }
    if (tool === 'lasso' && lassoPoints.length > 0) {
      ctx.beginPath()
      lassoPoints.forEach(({ x, y }) => ctx.lineTo(x, y))
      if (hoverPoint) ctx.lineTo(hoverPoint.x, hoverPoint.y)
      strokeVisible(pixel)
      ctx.beginPath()
      ctx.arc(lassoPoints[0].x, lassoPoints[0].y, (LASSO_CLOSE_DISTANCE / 2) * pixel, 0, Math.PI * 2)
      strokeVisible(pixel)
    }
  }, [tool, brushSize, hoverPoint, lassoPoints, zoom, isSized])

  function saveForUndo() {
    const canvas = canvasRef.current
    historyRef.current.push(canvas.getContext('2d').getImageData(0, 0, canvas.width, canvas.height))
    setCanUndo(true)
  }

  function eraseLasso() {
    if (lassoPoints.length < 3) return
    saveForUndo()
    const ctx = canvasRef.current.getContext('2d')
    ctx.globalCompositeOperation = 'destination-out'
    ctx.beginPath()
    lassoPoints.forEach(({ x, y }) => ctx.lineTo(x, y))
    ctx.fill()
    setLassoPoints([])
  }

  useEffect(() => {
    if (lassoPoints.length === 0) return
    function handleKeyDown(event) {
      if (!['Enter', 'Escape', 'Backspace'].includes(event.key)) return
      event.preventDefault()
      if (event.key === 'Enter') eraseLasso()
      else if (event.key === 'Escape') setLassoPoints([])
      else setLassoPoints((points) => points.slice(0, -1))
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  })

  function selectTool(value) {
    setTool(value)
    setLassoPoints([])
  }

  function canvasPoint(event) {
    const canvas = canvasRef.current
    const rect = canvas.getBoundingClientRect()
    const scaleX = canvas.width / rect.width
    const scaleY = canvas.height / rect.height
    return {
      x: (event.clientX - rect.left) * scaleX,
      y: (event.clientY - rect.top) * scaleY,
    }
  }

  function eraseAt(x, y) {
    const ctx = canvasRef.current.getContext('2d')
    ctx.globalCompositeOperation = 'destination-out'
    ctx.beginPath()
    ctx.arc(x, y, brushSize / 2, 0, Math.PI * 2)
    ctx.fill()
  }

/** Click y borra toda la región 4-conectada de color parecido al píxel clickeado. */
  function magicWandErase(x, y) {
    const canvas = canvasRef.current
    const ctx = canvas.getContext('2d')
    const width = canvas.width
    const height = canvas.height
    const imageData = ctx.getImageData(0, 0, width, height)
    const data = imageData.data

    const startX = Math.floor(Math.min(Math.max(x, 0), width - 1))
    const startY = Math.floor(Math.min(Math.max(y, 0), height - 1))
    const start = startY * width + startX
    if (data[start * 4 + 3] === 0) return // ya es transparente, nada que hacer

    const seedR = data[start * 4]
    const seedG = data[start * 4 + 1]
    const seedB = data[start * 4 + 2]

    const visited = new Uint8Array(width * height)
    visited[start] = 1
    const stack = [start]

    while (stack.length > 0) {
      const i = stack.pop()
      const offset = i * 4
      if (data[offset + 3] === 0) continue

      const dr = data[offset] - seedR
      const dg = data[offset + 1] - seedG
      const db = data[offset + 2] - seedB
      if (Math.sqrt(dr * dr + dg * dg + db * db) > WAND_COLOR_TOLERANCE) continue

      data[offset + 3] = 0

      const px = i % width
      const py = (i / width) | 0
      if (px > 0 && !visited[i - 1]) {
        visited[i - 1] = 1
        stack.push(i - 1)
      }
      if (px < width - 1 && !visited[i + 1]) {
        visited[i + 1] = 1
        stack.push(i + 1)
      }
      if (py > 0 && !visited[i - width]) {
        visited[i - width] = 1
        stack.push(i - width)
      }
      if (py < height - 1 && !visited[i + width]) {
        visited[i + width] = 1
        stack.push(i + width)
      }
    }

    ctx.putImageData(imageData, 0, 0)
  }

  // Botón central: mueve la imagen sin tener que cambiar de herramienta.
  function handlePointerDown(event) {
    if (tool === 'pan' || event.button === 1) {
      event.preventDefault()
      event.currentTarget.setPointerCapture(event.pointerId)
      panStartRef.current = { x: event.clientX, y: event.clientY }
      return
    }
    if (event.button !== 0) return
    const { x, y } = canvasPoint(event)

    if (tool === 'lasso') {
      const canvas = canvasRef.current
      const pixel = canvas.width / canvas.getBoundingClientRect().width
      const first = lassoPoints[0]
      if (lassoPoints.length >= 3 && Math.hypot(x - first.x, y - first.y) <= LASSO_CLOSE_DISTANCE * pixel) {
        eraseLasso()
      } else {
        setLassoPoints((points) => [...points, { x, y }])
      }
      return
    }

    saveForUndo()
    if (tool === 'wand') {
      magicWandErase(x, y)
      return
    }
    isDrawingRef.current = true
    eraseAt(x, y)
  }

  function handlePointerMove(event) {
    if (panStartRef.current) {
      viewportRef.current.scrollLeft -= event.clientX - panStartRef.current.x
      viewportRef.current.scrollTop -= event.clientY - panStartRef.current.y
      panStartRef.current = { x: event.clientX, y: event.clientY }
      return
    }
    const point = canvasPoint(event)
    setHoverPoint(point)
    if (tool === 'brush' && isDrawingRef.current) eraseAt(point.x, point.y)
  }

  function handlePointerUp() {
    isDrawingRef.current = false
    panStartRef.current = null
  }

  function handleUndo() {
    const last = historyRef.current.pop()
    if (!last) return
    canvasRef.current.getContext('2d').putImageData(last, 0, 0)
    setCanUndo(historyRef.current.length > 0)
  }

  // El probador virtual asume que el PNG ES el marco: recortar al contenido real evita que le
  // quede margen transparente alrededor, que lo haría ver más chico y descentrado sobre la cara.
  function handleConfirm() {
    cropToContent(canvasRef.current).toBlob((blob) => {
      if (blob) onConfirm(blob)
    }, 'image/png')
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/70 p-4">
      <div className="flex max-h-full w-full max-w-3xl flex-col gap-4 overflow-y-auto rounded-lg bg-white p-6">
        <div>
          <h3 className="text-lg font-semibold text-slate-900">Retocar la foto del marco</h3>
          <p className="mt-1 text-sm text-slate-500">
            Si quedó relleno donde debería verse a través del cristal, borralo antes de subir la
            foto.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          {TOOLS.map(({ value, label }) => (
            <button
              key={value}
              type="button"
              onClick={() => selectTool(value)}
              className={`rounded-full px-3 py-1 text-sm font-medium transition ${
                tool === value
                  ? 'bg-slate-800 text-white'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
              }`}
            >
              {label}
            </button>
          ))}

          {tool === 'brush' && (
            <>
              <span className="text-sm font-medium text-slate-700">Tamaño:</span>
              {BRUSH_SIZES.map(({ value, label }) => (
                <button
                  key={value}
                  type="button"
                  onClick={() => setBrushSize(value)}
                  className={`rounded-full px-3 py-1 text-sm font-medium transition ${
                    brushSize === value
                      ? 'bg-sky-700 text-white'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  {label}
                </button>
              ))}
            </>
          )}

          <button
            type="button"
            onClick={handleUndo}
            disabled={!canUndo}
            className="ml-auto text-sm font-medium text-slate-500 hover:text-slate-700 hover:underline disabled:text-slate-300 disabled:no-underline"
          >
            Deshacer
          </button>
        </div>
        <p className="-mt-2 text-sm text-slate-500">{TOOL_HINTS[tool]}</p>

        <div className="flex flex-wrap items-center gap-3">
          <span className="text-sm font-medium text-slate-700">Fondo:</span>
          {BACKGROUNDS.map((option) => (
            <button
              key={option.label}
              type="button"
              onClick={() => setBackground(option)}
              aria-pressed={background === option}
              className="flex items-center gap-2 rounded-full bg-slate-100 px-3 py-1 text-sm font-medium text-slate-600 hover:bg-slate-200 aria-pressed:bg-sky-700 aria-pressed:text-white"
            >
              <span className="h-4 w-4 rounded-full border border-slate-400" style={option.style} />
              {option.label}
            </button>
          ))}
        </div>

        <div
          ref={viewportRef}
          className="flex h-[50vh] shrink-0 overflow-auto rounded-lg border border-slate-200"
          style={background.style}
        >
          {size && (
            <div ref={contentRef} className="relative m-auto shrink-0" style={size}>
              <canvas
                ref={canvasRef}
                width={dimensions.width}
                height={dimensions.height}
                className={`block h-full w-full touch-none ${tool === 'pan' ? 'cursor-grab' : 'cursor-crosshair'}`}
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
                onPointerLeave={() => setHoverPoint(null)}
              />
              <canvas
                ref={cursorCanvasRef}
                width={dimensions.width}
                height={dimensions.height}
                className="pointer-events-none absolute inset-0 h-full w-full"
              />
            </div>
          )}
        </div>

        <div className="flex items-center gap-3 text-sm font-medium text-slate-600">
          <span className="text-slate-700">Zoom:</span>
          <button
            type="button"
            onClick={zoomOut}
            disabled={!canZoomOut}
            aria-label="Alejar"
            className="h-8 w-8 rounded-full bg-slate-100 hover:bg-slate-200 disabled:text-slate-300"
          >
            −
          </button>
          <span className="w-12 text-center">{Math.round(zoom * 100)}%</span>
          <button
            type="button"
            onClick={zoomIn}
            disabled={!canZoomIn}
            aria-label="Acercar"
            className="h-8 w-8 rounded-full bg-slate-100 hover:bg-slate-200 disabled:text-slate-300"
          >
            +
          </button>
          <span className="font-normal text-slate-500">También con la rueda del mouse.</span>
        </div>

        <div className="flex justify-end gap-3">
          <button
            type="button"
            onClick={onCancel}
            className="rounded-lg px-4 py-2.5 font-medium text-slate-600 hover:bg-slate-100"
          >
            Cancelar
          </button>
          <Button type="button" onClick={handleConfirm}>
            Usar esta foto
          </Button>
        </div>
      </div>
    </div>
  )
}
