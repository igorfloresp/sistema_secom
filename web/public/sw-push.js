/* Avisos no celular (Web Push). Importado pelo service worker gerado pelo vite-plugin-pwa. */

self.addEventListener('push', (evento) => {
  let dados = { titulo: 'Pautas · Secom', mensagem: '', url: '/' }
  try {
    dados = { ...dados, ...evento.data.json() }
  } catch (_) {
    if (evento.data) dados.mensagem = evento.data.text()
  }
  evento.waitUntil(
    self.registration.showNotification(dados.titulo, {
      body: dados.mensagem,
      icon: '/icon-192.png',
      badge: '/icon-192.png',
      tag: dados.tag || undefined,
      renotify: Boolean(dados.tag),
      lang: 'pt-BR',
      data: { url: dados.url || '/' },
    }),
  )
})

self.addEventListener('notificationclick', (evento) => {
  evento.notification.close()
  const destino = new URL(evento.notification.data?.url || '/', self.location.origin).href
  evento.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((janelas) => {
      for (const janela of janelas) {
        if (new URL(janela.url).origin === self.location.origin && 'focus' in janela) {
          janela.navigate(destino)
          return janela.focus()
        }
      }
      return self.clients.openWindow(destino)
    }),
  )
})
