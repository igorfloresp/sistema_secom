const fusoSP = 'America/Sao_Paulo'

/** "2026-12-21" → Date local (sem deslocamento de fuso). */
export function dataLocal(iso: string): Date {
  const [a, m, d] = iso.slice(0, 10).split('-').map(Number)
  return new Date(a, m - 1, d)
}

export function isoData(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const dia = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${dia}`
}

export function hojeIso(): string {
  return isoData(new Date())
}

const fmtCurta = new Intl.DateTimeFormat('pt-BR', { day: '2-digit', month: '2-digit' })
const fmtLonga = new Intl.DateTimeFormat('pt-BR', { weekday: 'short', day: 'numeric', month: 'short' })
const fmtCompleta = new Intl.DateTimeFormat('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric' })
const fmtDataHora = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', timeZone: fusoSP,
})
const fmtDiaSemanaHora = new Intl.DateTimeFormat('pt-BR', {
  weekday: 'short', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', timeZone: fusoSP,
})
const fmtMes = new Intl.DateTimeFormat('pt-BR', { month: 'long', year: 'numeric' })

export const dataCurta = (iso: string) => fmtCurta.format(dataLocal(iso))
export const dataLonga = (iso: string) => fmtLonga.format(dataLocal(iso)).replace(/\./g, '')
export const dataCompleta = (iso: string) => fmtCompleta.format(dataLocal(iso))
export const dataHora = (iso: string) => fmtDataHora.format(new Date(iso)).replace(',', ' às')
export const prazo = (iso: string) => fmtDiaSemanaHora.format(new Date(iso)).replace(',', '').replace(/\./g, '')
export const nomeMes = (anoMes: string) => {
  const s = fmtMes.format(dataLocal(`${anoMes}-01`))
  return s.charAt(0).toUpperCase() + s.slice(1)
}

/** "09:30:00" → "9h30"; "14:00" → "14h". */
export function hora(h?: string): string {
  if (!h) return ''
  const [hh, mm] = h.split(':')
  return `${Number(hh)}h${mm && mm !== '00' ? mm : ''}`
}

export function relativo(iso: string, agora = Date.now()): string {
  const s = Math.round((agora - new Date(iso).getTime()) / 1000)
  if (s < 60) return 'agora'
  const min = Math.round(s / 60)
  if (min < 60) return `há ${min} min`
  const h = Math.round(min / 60)
  if (h < 24) return `há ${h} h`
  const d = Math.round(h / 24)
  if (d === 1) return 'ontem'
  if (d < 30) return `há ${d} dias`
  return fmtCompleta.format(new Date(iso))
}

/** Duração em tempo útil: "1 dia útil e 4 h", "6 h", "35 min". */
export function duracao(segundos: number): string {
  const s = Math.abs(segundos)
  const dias = Math.floor(s / 86400)
  const horas = Math.floor((s % 86400) / 3600)
  const min = Math.floor((s % 3600) / 60)
  if (dias > 0) {
    const d = `${dias} dia${dias > 1 ? 's' : ''} út${dias > 1 ? 'eis' : 'il'}`
    return horas > 0 ? `${d} e ${horas} h` : d
  }
  if (horas > 0) return `${horas} h${min >= 10 ? ` ${min} min` : ''}`
  return `${Math.max(min, 1)} min`
}

export function pct(v?: number | null): string {
  return v == null ? '—' : `${Math.round(v)}%`
}

export function telefoneDigitos(t: string): string {
  const d = t.replace(/\D/g, '')
  return d.startsWith('55') && d.length >= 12 ? d : `55${d}`
}
