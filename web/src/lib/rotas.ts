import type { Papel } from './tipos'

/** Tela inicial de cada papel. */
export const inicioDo = (papel: Papel) =>
  papel === 'SECRETARIA' ? '/minhas' : papel === 'JORNALISTA' ? '/producao' : '/quadro'
