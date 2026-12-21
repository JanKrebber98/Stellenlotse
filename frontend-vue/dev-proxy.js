/**
 * Entfernt den Origin-Header, wenn die Anfrage von der eigenen Oberfläche kommt.
 *
 * Browser schicken bei POST, PUT und DELETE auch an die eigene Adresse einen Origin mit. Die API
 * sieht hinter dem Proxy aber nur ihre eigene Adresse, hält die Anfrage deshalb für fremd und
 * lehnt sie mit 403 ab. Ein wirklich fremder Origin bleibt stehen, darüber entscheidet die API.
 */
export function removeOwnOrigin(proxyRequest, request) {
  const { origin, host } = request.headers
  if (origin === `http://${host}`) {
    proxyRequest.removeHeader('origin')
  }
}
