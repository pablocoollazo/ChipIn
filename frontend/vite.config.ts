import { readFileSync } from 'node:fs'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// En desarrollo, las rutas de la API van al backend (localhost:8080) por el proxy de Vite: mismo origen,
// sin CORS, y el navegador deja leer las cabeceras Authorization y Refresh-Token.
// Los prefijos salen de docs/openapi.json (/usuarios, /grupos, /miembros, /tokens, /refresh-tokens),
// así que una ruta nueva de la API se proxifica sola al regenerar la especificación.
// Las rutas del frontend (/entrar, /botes…) no deben coincidir con ninguno de estos prefijos.
const spec = JSON.parse(readFileSync(new URL('../docs/openapi.json', import.meta.url), 'utf8')) as {
  paths: Record<string, unknown>
}
const prefijosApi = [...new Set(Object.keys(spec.paths).map((ruta) => ruta.split('/')[1]))]
const backend = { target: 'http://localhost:8080', changeOrigin: true }

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      [`^/(${prefijosApi.join('|')})(/|\\?|$)`]: backend,
    },
  },
})
