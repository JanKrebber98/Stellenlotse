// @vitest-environment node
import { createServer as createHttpServer, request } from 'node:http'

import { createServer as createViteServer } from 'vite'
import { afterAll, beforeAll, describe, expect, it, vi } from 'vitest'

// Echter Vite-Server mit der echten Konfiguration, dahinter eine nachgebaute API,
// die den Origin-Header zurückmeldet, der bei ihr angekommen ist.
let fakeApi
let vite
let port

beforeAll(async () => {
  fakeApi = createHttpServer((req, res) => {
    res.end(JSON.stringify({ path: req.url, origin: req.headers.origin ?? null }))
  })
  await new Promise((resolve) => fakeApi.listen(0, '127.0.0.1', resolve))

  // vite.config.js liest API_URL beim Laden, deshalb erst setzen und dann importieren
  vi.stubEnv('API_URL', `http://127.0.0.1:${fakeApi.address().port}`)
  const { default: config } = await import('../../vite.config.js')
  vite = await createViteServer({
    configFile: false,
    logLevel: 'silent',
    optimizeDeps: { noDiscovery: true },
    server: { host: '127.0.0.1', port: 0, ws: false, watch: null, proxy: config.server.proxy },
  })
  await vite.listen()
  port = vite.httpServer.address().port
}, 30_000)

afterAll(async () => {
  await vite?.close()
  fakeApi?.close()
  vi.unstubAllEnvs()
})

function put(origin) {
  return new Promise((resolve, reject) => {
    const req = request(
      { host: '127.0.0.1', port, path: '/api/applications/1', method: 'PUT', headers: { origin } },
      (res) => {
        let body = ''
        res.on('data', (chunk) => (body += chunk))
        res.on('end', () => resolve(JSON.parse(body)))
      },
    )
    req.on('error', reject)
    req.end()
  })
}

describe('Vite-Proxy', () => {
  it('entfernt den Origin der eigenen Oberfläche, sonst lehnt die API mit 403 ab', async () => {
    expect(await put(`http://127.0.0.1:${port}`)).toEqual({ path: '/applications/1', origin: null })
  })

  it('reicht einen fremden Origin weiter, damit die API ihn ablehnen kann', async () => {
    const answer = await put('https://boese-seite.example')
    expect(answer.origin).toBe('https://boese-seite.example')
  })
})
