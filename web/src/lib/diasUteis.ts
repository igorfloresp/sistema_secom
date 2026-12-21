import { dataLocal, isoData } from './formato'

/**
 * Contagem de dias úteis no navegador, para dar retorno imediato no formulário.
 * A lista de feriados vem da API (a mesma usada pelo backend); a regra de contagem
 * é a mesma do CalendarioUteis em Java, e a API recalcula na hora de salvar.
 */
export class DiasUteis {
  private readonly feriados: Map<string, string>

  constructor(feriados: { data: string; nome: string }[]) {
    this.feriados = new Map(feriados.map((f) => [f.data, f.nome]))
  }

  feriado(iso: string): string | undefined {
    return this.feriados.get(iso)
  }

  ehDiaUtil(d: Date): boolean {
    const dia = d.getDay()
    return dia !== 0 && dia !== 6 && !this.feriados.has(isoData(d))
  }

  /** Dias úteis no intervalo (envio, evento]. */
  entre(envioIso: string, eventoIso: string): number {
    const envio = dataLocal(envioIso)
    const evento = dataLocal(eventoIso)
    let total = 0
    const d = new Date(envio)
    d.setDate(d.getDate() + 1)
    while (d <= evento) {
      if (this.ehDiaUtil(d)) total++
      d.setDate(d.getDate() + 1)
    }
    return total
  }

  /** O n-ésimo dia útil depois de {@code inicioIso}. */
  somar(inicioIso: string, dias: number): string {
    const d = dataLocal(inicioIso)
    let contados = 0
    while (contados < dias) {
      d.setDate(d.getDate() + 1)
      if (this.ehDiaUtil(d)) contados++
    }
    return isoData(d)
  }

  /** Feriados entre as duas datas (inclusive), para explicar por que a conta "perdeu" dias. */
  feriadosNoCaminho(deIso: string, ateIso: string): { data: string; nome: string }[] {
    return [...this.feriados.entries()]
      .filter(([data]) => data > deIso && data <= ateIso)
      .map(([data, nome]) => ({ data, nome }))
  }
}
