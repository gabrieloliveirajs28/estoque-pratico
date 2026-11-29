type CelulaCsv = string | number | null

function escaparCelula(valor: CelulaCsv): string {
  let texto = valor === null ? '' : String(valor)
  // Aspas delimitam o CSV, mas não impedem uma planilha de executar fórmulas.
  if (typeof valor === 'string'
    && (/^[\s\u0000-\u001f]*[=+\-@]/u.test(texto) || /^[\t\r\n]/.test(texto))) {
    texto = `'${texto}`
  }
  return `"${texto.replaceAll('"', '""')}"`
}

export function gerarCsv(colunas: string[], linhas: CelulaCsv[][]): string {
  // BOM identifica UTF-8; ponto e vírgula facilita a importação em português.
  return '\uFEFF' + [colunas, ...linhas]
    .map(linha => linha.map(escaparCelula).join(';')).join('\r\n') + '\r\n'
}

export function baixarCsv(nome: string, colunas: string[], linhas: CelulaCsv[][]): void {
  const arquivo = new Blob([gerarCsv(colunas, linhas)], { type: 'text/csv;charset=utf-8' })
  const endereco = URL.createObjectURL(arquivo)
  const link = document.createElement('a')
  link.href = endereco
  link.download = nome
  document.body.append(link)
  link.click()
  link.remove()
  // Mantém o endereço disponível enquanto o navegador inicia o download.
  window.setTimeout(() => URL.revokeObjectURL(endereco), 1000)
}
