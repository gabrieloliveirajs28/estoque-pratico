// Somente indicadores em memória. Os valores dos campos ficam no formulário.
const formularios = new Map<symbol, { alterado: boolean; enviando: boolean }>()
let mostrarAviso: ((enviando: boolean) => Promise<boolean>) | undefined

export function configurarAviso(acao: (enviando: boolean) => Promise<boolean>) {
  mostrarAviso = acao
  return () => { if (mostrarAviso === acao) mostrarAviso = undefined }
}

export function registrarPreenchimento(id: symbol, alterado: boolean, enviando: boolean) {
  if (alterado || enviando) formularios.set(id, { alterado, enviando })
  else formularios.delete(id)
}

export function removerPreenchimento(id: symbol) {
  formularios.delete(id)
}

export function limparPreenchimentos() {
  formularios.clear()
}

export async function confirmarDescarte(alterado: boolean, enviando = false): Promise<boolean> {
  if (!alterado && !enviando) return true
  const resposta = mostrarAviso ? await mostrarAviso(enviando) : false
  return !enviando && resposta
}

export function confirmarSaida(): Promise<boolean> {
  const estados = [...formularios.values()]
  return confirmarDescarte(estados.some(e => e.alterado), estados.some(e => e.enviando))
}

export function avisarAntesDeSair(evento: BeforeUnloadEvent) {
  if (formularios.size === 0) return
  evento.preventDefault()
  // O navegador escolhe o texto do aviso de recarga ou fechamento.
  evento.returnValue = ''
}
