import { readFileSync } from 'node:fs'
import { defineConfig } from 'orval'

// Genera el cliente HTTP y los tipos desde la especificación del backend (npm run api).
// Si cambia la API: regenerar docs/openapi.json desde GET /v3/api-docs y volver a ejecutar npm run api.
const SPEC = '../docs/openapi.json'
const MUTATOR = 'src/api/cliente.ts'
const IDEMPOTENCY_KEY = 'idempotency-key'

type Parametro = { name: string; in: string; required?: boolean }
type Cabecera = { schema?: unknown; content?: unknown; style?: string }
type Respuesta = { headers?: Record<string, Cabecera> }
type Operacion = {
  operationId?: string
  parameters?: Parametro[]
  responses?: Record<string, Respuesta>
  security?: unknown[]
}
type Spec = { paths: Record<string, Record<string, Operacion>> }

const esIdempotencyKey = (p: Parametro) => p.in === 'header' && p.name.toLowerCase() === IDEMPOTENCY_KEY

const spec: Spec = JSON.parse(readFileSync(new URL(SPEC, import.meta.url), 'utf8'))
const operaciones = Object.values(spec.paths).flatMap((ops) => Object.values(ops))

// Cada operación usa el mutator que le corresponde según la especificación, no según una lista a mano:
// - security: [] (registro, login, refresh, logout) → clientePublico: sin Authorization ni renovación.
// - cabecera Idempotency-Key → clienteIdempotente: la genera si el llamante no la da.
// - el resto → cliente (el mutator global).
const mutatorPorOperacion = Object.fromEntries(
  operaciones.flatMap((op) => {
    if (!op.operationId) return []
    if (Array.isArray(op.security) && op.security.length === 0) return [[op.operationId, 'clientePublico']]
    if (op.parameters?.some(esIdempotencyKey)) return [[op.operationId, 'clienteIdempotente']]
    return []
  }),
) as Record<string, string>

const capitalizar = (s: string) => s.charAt(0).toUpperCase() + s.slice(1)

export default defineConfig({
  chipin: {
    input: {
      target: SPEC,
      override: {
        transformer: (doc) => {
          for (const ops of Object.values(doc.paths ?? {})) {
            for (const op of Object.values(ops ?? {}) as Operacion[]) {
              if (typeof op !== 'object' || op === null) continue
              // Idempotency-Key pasa a ser opcional en los tipos: si el llamante no la da, el mutator la genera.
              for (const p of op.parameters ?? []) {
                if (esIdempotencyKey(p)) p.required = false
              }
              // springdoc emite las cabeceras de respuesta (Location, Authorization…) con style y sin schema,
              // y el validador de orval lo rechaza. Se corrige aquí hasta que el backend declare el schema
              // en sus @Header. "simple" es el style por defecto de una cabecera, así que quitarlo no cambia nada.
              for (const r of Object.values(op.responses ?? {})) {
                for (const h of Object.values(r.headers ?? {})) {
                  if (!h.schema && !h.content) h.schema = { type: 'string' }
                  if (h.style === 'simple') delete h.style
                }
              }
            }
          }
          return doc
        },
      },
    },
    output: {
      mode: 'tags-split',
      target: 'src/api/generated/endpoints',
      schemas: 'src/api/generated/model',
      client: 'react-query',
      httpClient: 'fetch',
      clean: true,
      // Cabeceras de la especificación como parámetros tipados (Refresh-Token, Idempotency-Key).
      headers: true,
      override: {
        mutator: { path: MUTATOR, name: 'cliente' },
        operations: Object.fromEntries(
          Object.entries(mutatorPorOperacion).map(([id, name]) => [id, { mutator: { path: MUTATOR, name } }]),
        ),
        // Los operationId del backend son genéricos (get_1, create_3…): el nombre sale del método y la ruta.
        // POST /grupos/{id}/aportaciones → postGruposIdAportaciones / usePostGruposIdAportaciones
        operationName: (_op, route, verb) =>
          verb +
          route
            .split('/')
            .filter(Boolean)
            .map((seg) => capitalizar(seg.replace(/[${}]/g, '').replace(/-(\w)/g, (_, c: string) => c.toUpperCase())))
            .join(''),
        // El mutator devuelve el cuerpo ya parseado y lanza ApiError en los no 2xx (react-query lo trata como error).
        fetch: { includeHttpResponseReturnType: false },
      },
    },
  },
})
