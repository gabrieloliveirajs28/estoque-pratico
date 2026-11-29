import { useEffect, useRef, useState } from 'react'
import { listarMovimentacoes, type Movimentacao, type TipoMovimentacao } from '../services/api'
import PainelOperacao from './PainelOperacao'
import { baixarCsv } from '../services/csv'

const nomesTipo = { ENTRADA: 'Entrada', SAIDA: 'Saída', DEVOLUCAO: 'Devolução' }
const calendario = new Intl.DateTimeFormat('pt-BR', {
  timeZone: 'America/Sao_Paulo', year: 'numeric', month: '2-digit', day: '2-digit',
})

function diaEmBrasilia(data: string): string {
  const partes = Object.fromEntries(calendario.formatToParts(new Date(data)).map(p => [p.type, p.value]))
  return `${partes.year}-${partes.month}-${partes.day}`
}

function formatarData(data: string): string {
  return new Date(data).toLocaleString('pt-BR', { timeZone: 'America/Sao_Paulo' })
}

export default function Movimentacoes() {
  const [lista, setLista] = useState<Movimentacao[]>([])
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState('')
  const [tentativa, setTentativa] = useState(0)
  const [inicio, setInicio] = useState('')
  const [fim, setFim] = useState('')
  const [itemId, setItemId] = useState('')
  const [tipo, setTipo] = useState<TipoMovimentacao | ''>('')
  const [responsavelId, setResponsavelId] = useState('')
  const [saidaId, setSaidaId] = useState<number | null>(null)
  const botaoDetalhes = useRef<HTMLButtonElement | null>(null)

  useEffect(() => {
    let ativo = true
    listarMovimentacoes()
      .then(dados => { if (ativo) setLista(dados) })
      .catch((falha: Error) => {
        if (ativo) setErro(falha instanceof TypeError
          ? 'Não foi possível conectar ao servidor. Confira a conexão e tente novamente.' : falha.message)
      })
      .finally(() => { if (ativo) setCarregando(false) })
    return () => { ativo = false }
  }, [tentativa])

  function atualizar() {
    setSaidaId(null)
    setCarregando(true)
    setErro('')
    setTentativa(valor => valor + 1)
  }

  function limparFiltros() {
    setInicio('')
    setFim('')
    setItemId('')
    setTipo('')
    setResponsavelId('')
  }

  const itens = [...new Map(lista.map(m => [m.itemId, { id: m.itemId, nome: m.itemNome }])).values()]
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR') || a.id - b.id)
  const autores = [...new Map(lista.map(m => [m.responsavelId, { id: m.responsavelId, nome: m.responsavelNome }])).values()]
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR') || a.id - b.id)
  const periodoInvalido = Boolean(inicio && fim && inicio > fim)
  const visiveis = lista.filter(m => {
    const dia = diaEmBrasilia(m.data)
    return (!inicio || dia >= inicio) && (!fim || dia <= fim)
      && (!itemId || m.itemId === Number(itemId)) && (!tipo || m.tipo === tipo)
      && (!responsavelId || m.responsavelId === Number(responsavelId))
  })
  // O vínculo vem do ID da retirada, mesmo se ela estiver fora do período filtrado.
  const retirada = lista.find(m => m.id === saidaId && m.tipo === 'SAIDA')
  const devolucoes = lista.filter(m => m.tipo === 'DEVOLUCAO' && m.saidaOrigemId === saidaId)

  return (
    <section className="cartao" aria-labelledby="titulo-movimentacoes-gerais">
      <div className="dashboard-cabecalho">
        <div>
          <h2 id="titulo-movimentacoes-gerais">Movimentações</h2>
          <p>Consulte as entradas, saídas e devoluções do estoque.</p>
        </div>
        <button type="button" className="botao-secundario" disabled={carregando} onClick={atualizar}>
          Atualizar movimentações
        </button>
      </div>
      {carregando ? <p role="status">Carregando movimentações...</p> : erro ? (
        <div>
          <p role="alert" className="erro">{erro}</p>
          <button type="button" onClick={atualizar}>Tentar novamente</button>
        </div>
      ) : (
        <>
          <fieldset className="filtros-movimentacoes" aria-describedby="periodo-movimentacoes">
            <legend>Filtrar movimentações</legend>
            <div>
              <label htmlFor="mov-inicio">Data inicial</label>
              <input id="mov-inicio" type="date" value={inicio} aria-invalid={periodoInvalido}
                onChange={evento => setInicio(evento.target.value)} />
            </div>
            <div>
              <label htmlFor="mov-fim">Data final</label>
              <input id="mov-fim" type="date" value={fim} aria-invalid={periodoInvalido}
                onChange={evento => setFim(evento.target.value)} />
            </div>
            <div>
              <label htmlFor="mov-item">Item</label>
              <select id="mov-item" value={itemId} onChange={evento => setItemId(evento.target.value)}>
                <option value="">Todos os itens</option>
                {itens.map(item => <option key={item.id} value={item.id}>{item.nome} (#{item.id})</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="mov-tipo">Tipo</label>
              <select id="mov-tipo" value={tipo} onChange={evento => setTipo(evento.target.value as TipoMovimentacao | '')}>
                <option value="">Todos os tipos</option>
                <option value="ENTRADA">Entrada</option><option value="SAIDA">Saída</option><option value="DEVOLUCAO">Devolução</option>
              </select>
            </div>
            <div>
              <label htmlFor="mov-responsavel">Autor da operação</label>
              <select id="mov-responsavel" value={responsavelId} onChange={evento => setResponsavelId(evento.target.value)}>
                <option value="">Todos os autores</option>
                {autores.map(autor => <option key={autor.id} value={autor.id}>{autor.nome} (#{autor.id})</option>)}
              </select>
            </div>
            <button type="button" className="botao-secundario" onClick={limparFiltros}>Limpar filtros</button>
          </fieldset>
          <p id="periodo-movimentacoes">Datas e horários de Brasília. O período inclui os dias inicial e final.</p>
          {periodoInvalido ? <p className="erro" role="alert">A data inicial deve ser anterior ou igual à data final.</p> : (
            <>
              <p role="status">Exibindo {visiveis.length} de {lista.length} registros.</p>
              <button type="button" className="botao-secundario" disabled={visiveis.length === 0}
                aria-describedby="exportacao-movimentacoes" onClick={() => baixarCsv('resgate-movimentacoes.csv',
                  ['Número do registro', 'Data e hora (Brasília)', 'Número do item', 'Item', 'Tipo',
                    'Quantidade', 'Número do autor', 'Autor da operação', 'Número do empréstimo', 'Número da saída de origem'],
                  visiveis.map(m => [m.id, formatarData(m.data), m.itemId, m.itemNome, nomesTipo[m.tipo],
                    m.quantidade, m.responsavelId, m.responsavelNome, m.emprestimoId, m.saidaOrigemId]))}>
                Exportar movimentações em CSV
              </button>
              <p id="exportacao-movimentacoes">O CSV inclui todo o resultado filtrado, na ordem exibida.</p>
              <p>Mais recentes primeiro; em horários iguais, o registro de maior número vem antes.</p>
              {lista.length === 0 ? <p>Nenhuma movimentação registrada.</p> : visiveis.length === 0 ? (
                <p>Nenhuma movimentação encontrada para os filtros selecionados.</p>
              ) : (
                <div className="tabela-container" role="region" aria-label="Histórico geral de movimentações" tabIndex={0}>
                  <table className="tabela-estoque tabela-movimentacoes">
                    <caption className="somente-leitor">Entradas, saídas e devoluções, da mais recente para a mais antiga</caption>
                    <thead><tr>
                      <th scope="col">Registro e data</th><th scope="col">Item</th><th scope="col">Tipo</th>
                      <th scope="col" className="quantidade">Quantidade</th><th scope="col">Autor da operação</th><th scope="col">Vínculos</th>
                    </tr></thead>
                    <tbody>{visiveis.map(m => <tr key={m.id}>
                      <th scope="row">#{m.id}<time className="nota-item" dateTime={m.data}>{formatarData(m.data)}</time></th>
                      <td>{m.itemNome}<small className="nota-item">Item #{m.itemId}</small></td>
                      <td className="tipo-movimentacao">{nomesTipo[m.tipo]}</td><td className="quantidade">{m.quantidade}</td>
                      <td>{m.responsavelNome}<small className="nota-item">Usuário #{m.responsavelId}</small></td>
                      <td>{m.tipo === 'SAIDA' || (m.tipo === 'DEVOLUCAO' && m.saidaOrigemId != null) ? <button type="button" className="botao-secundario"
                        aria-label={`Ver retirada e devoluções do registro ${m.id}`} onClick={evento => {
                          botaoDetalhes.current = evento.currentTarget
                          setSaidaId(m.tipo === 'SAIDA' ? m.id : m.saidaOrigemId)
                        }}>Ver vínculos</button> : '—'}</td>
                    </tr>)}</tbody>
                  </table>
                </div>
              )}
            </>
          )}
          {saidaId !== null && <PainelOperacao titulo={`Retirada #${saidaId} e devoluções`}
            enviando={false} aoFechar={() => setSaidaId(null)} retornarFoco={botaoDetalhes.current}>
            <p>Vínculos do histórico completo, independentemente dos filtros da consulta.</p>
            {retirada ? <>
              <h4>Retirada #{retirada.id}</h4>
              <p>{retirada.itemNome} (item #{retirada.itemId}) · Quantidade retirada: {retirada.quantidade}</p>
              <p>Responsável pela retirada: <strong>{retirada.responsavelNome} (#{retirada.responsavelId})</strong></p>
              <p><time dateTime={retirada.data}>{formatarData(retirada.data)}</time> · Horário de Brasília</p>
            </> : <p>A retirada não foi localizada no histórico carregado. Atualize a consulta.</p>}
            <h4>Devoluções vinculadas</h4>
            {devolucoes.length === 0 ? <p>Nenhuma devolução vinculada a esta retirada.</p> : <ul className="devolucoes-vinculadas">
              {devolucoes.map(m => <li key={m.id}>
                <p>Devolução #{m.id} · Empréstimo #{m.emprestimoId} · Quantidade: {m.quantidade}</p>
                <p>Autor da devolução: <strong>{m.responsavelNome} (#{m.responsavelId})</strong></p>
                <p><time dateTime={m.data}>{formatarData(m.data)}</time> · Horário de Brasília</p>
              </li>)}
            </ul>}
          </PainelOperacao>}
        </>
      )}
    </section>
  )
}
