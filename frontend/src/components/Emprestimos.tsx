import { useEffect, useRef, useState, type FormEvent } from 'react'
import { devolverEmprestimo, listarEmprestimos, type Emprestimo, type Perfil } from '../services/api'
import PainelOperacao from './PainelOperacao'
import usePreenchimentoPendente from '../hooks/usePreenchimentoPendente'
import { confirmarDescarte } from '../services/protecaoPreenchimento'
import { baixarCsv } from '../services/csv'

function Emprestimos({ perfil, situacaoInicial }: { perfil: Perfil; situacaoInicial?: 'aberto' }) {
  const [lista, setLista] = useState<Emprestimo[]>([])
  const [tentativa, setTentativa] = useState(0)
  const [carregando, setCarregando] = useState(true)
  const [erroLista, setErroLista] = useState('')
  const [itemId, setItemId] = useState('')
  const [situacao, setSituacao] = useState(situacaoInicial ?? '')
  const [responsavelId, setResponsavelId] = useState('')
  const [selecionadoId, setSelecionadoId] = useState<number | null>(null)
  const [quantidade, setQuantidade] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [erro, setErro] = useState('')
  const [mensagem, setMensagem] = useState('')
  const envioEmCurso = useRef(false)
  const botaoDevolucao = useRef<HTMLButtonElement | null>(null)
  const avisoSucesso = useRef<HTMLParagraphElement>(null)
  const campoQuantidade = useRef<HTMLInputElement>(null)
  const selecionado = lista.find((emprestimo) => emprestimo.id === selecionadoId && emprestimo.aberto)
  const alterado = selecionadoId !== null && quantidade.trim() !== ''
  usePreenchimentoPendente(alterado, enviando)
  const itens = [...new Map(lista.map(e => [e.itemId, { id: e.itemId, nome: e.itemNome }])).values()]
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR') || a.id - b.id)
  const responsaveis = [...new Map(lista.map(e => [e.responsavelId, { id: e.responsavelId, nome: e.responsavelNome }])).values()]
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR') || a.id - b.id)
  const visiveis = lista.filter(e => (!itemId || e.itemId === Number(itemId))
    && (!situacao || e.aberto === (situacao === 'aberto'))
    && (perfil !== 'GERENTE' || !responsavelId || e.responsavelId === Number(responsavelId)))
  const valorDevolucao = Number(quantidade)
  const quantidadeValida = Boolean(selecionado && Number.isInteger(valorDevolucao)
    && valorDevolucao > 0 && valorDevolucao <= selecionado.quantidadePendente)

  function limparFiltros() {
    setItemId('')
    setSituacao('')
    setResponsavelId('')
  }

  function acaoDevolucao(emprestimo: Emprestimo) {
    return emprestimo.aberto ? <button type="button" className="botao-secundario" disabled={enviando}
      aria-label={`Devolver ${emprestimo.itemNome}, empréstimo ${emprestimo.id}`}
      onClick={(evento) => {
        botaoDevolucao.current = evento.currentTarget
        setSelecionadoId(emprestimo.id)
        setQuantidade('')
        setErro('')
        setMensagem('')
      }}>Devolver</button> : <span>Sem pendência</span>
  }

  useEffect(() => {
    let ativo = true
    listarEmprestimos()
      .then((dados) => { if (ativo) setLista(dados) })
      .catch((falha: Error) => { if (ativo) setErroLista(falha instanceof TypeError
        ? 'Não foi possível conectar ao servidor.' : falha.message) })
      .finally(() => { if (ativo) setCarregando(false) })
    return () => { ativo = false }
  }, [tentativa])

  useEffect(() => {
    if (mensagem) avisoSucesso.current?.focus()
  }, [mensagem])

  async function atualizar() {
    if (!await confirmarDescarte(alterado, enviando)) return
    setCarregando(true)
    setErroLista('')
    setSelecionadoId(null)
    setMensagem('')
    setTentativa((valor) => valor + 1)
  }

  async function fecharDevolucao() {
    if (!await confirmarDescarte(alterado, enviando)) return
    setSelecionadoId(null)
    setQuantidade('')
    setErro('')
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (!selecionado || envioEmCurso.current) return
    const valor = Number(quantidade)
    setMensagem('')
    if (!Number.isInteger(valor) || valor <= 0 || valor > selecionado.quantidadePendente) {
      setErro('Informe uma quantidade inteira entre 1 e a pendência do empréstimo.')
      return
    }
    envioEmCurso.current = true
    setEnviando(true)
    setErro('')
    try {
      const { emprestimo, item } = await devolverEmprestimo(selecionado.id, valor)
      setLista((atual) => atual.map((registro) => registro.id === emprestimo.id ? emprestimo : registro))
      setQuantidade('')
      setSelecionadoId(null)
      const situacao = emprestimo.aberto ? `Pendência: ${emprestimo.quantidadePendente}.` : 'Empréstimo encerrado.'
      setMensagem(`Devolução registrada. Saldo de ${item.nome}: ${item.quantidadeDisponivel}. ${situacao}`)
    } catch (falha) {
      setErro(falha instanceof TypeError
        ? 'Não foi possível confirmar a devolução. Atualize a lista antes de tentar novamente.' : (falha as Error).message)
    } finally {
      envioEmCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <section className="cartao" aria-labelledby="titulo-emprestimos">
      <h2 id="titulo-emprestimos">Empréstimos e devoluções</h2>
      <p>{perfil === 'GERENTE' ? 'Acompanhe os empréstimos e registre devoluções de qualquer responsável.'
        : 'Acompanhe seus empréstimos e registre a devolução dos itens retirados.'}</p>
      <button type="button" className="botao-secundario" disabled={enviando || carregando} onClick={atualizar}>
        Atualizar empréstimos
      </button>
      {carregando ? <p role="status">Carregando empréstimos...</p> : erroLista ? (
        <p role="alert" className="erro">{erroLista}</p>
      ) : (
        <>
          {mensagem && <p ref={avisoSucesso} tabIndex={-1} role="status" className="sucesso">{mensagem}</p>}
          <fieldset className="filtros-emprestimos">
            <legend>Filtrar empréstimos</legend>
            <div>
              <label htmlFor="emprestimo-item">Item</label>
              <select id="emprestimo-item" value={itemId} onChange={evento => setItemId(evento.target.value)}>
                <option value="">Todos os itens</option>
                {itens.map(item => <option key={item.id} value={item.id}>{item.nome} (#{item.id})</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="emprestimo-situacao">Situação</label>
              <select id="emprestimo-situacao" value={situacao} onChange={evento => setSituacao(evento.target.value)}>
                <option value="">Todos</option><option value="aberto">Em aberto</option><option value="encerrado">Encerrados</option>
              </select>
            </div>
            {perfil === 'GERENTE' && <div>
              <label htmlFor="emprestimo-responsavel">Responsável pela retirada</label>
              <select id="emprestimo-responsavel" value={responsavelId} onChange={evento => setResponsavelId(evento.target.value)}>
                <option value="">Todos os responsáveis</option>
                {responsaveis.map(responsavel => <option key={responsavel.id} value={responsavel.id}>
                  {responsavel.nome} (#{responsavel.id})
                </option>)}
              </select>
            </div>}
            <button type="button" className="botao-secundario" onClick={limparFiltros}>Limpar filtros</button>
          </fieldset>
          <p role="status">Exibindo {visiveis.length} de {lista.length} empréstimos.</p>
          <button type="button" className="botao-secundario" disabled={visiveis.length === 0}
            aria-describedby="exportacao-emprestimos" onClick={() => baixarCsv('resgate-emprestimos.csv',
              ['Número do empréstimo', 'Data da retirada (Brasília)', 'Número do item', 'Item',
                'Número do responsável', 'Responsável pela retirada', 'Quantidade retirada',
                'Quantidade devolvida', 'Quantidade pendente', 'Situação'],
              visiveis.map(e => [e.id, new Date(e.dataRetirada).toLocaleString('pt-BR', { timeZone: 'America/Sao_Paulo' }),
                e.itemId, e.itemNome, e.responsavelId, e.responsavelNome, e.quantidadeRetirada,
                e.quantidadeDevolvida, e.quantidadePendente, e.aberto ? 'Em aberto' : 'Encerrado']))}>
            Exportar empréstimos em CSV
          </button>
          <p id="exportacao-emprestimos">O CSV inclui todo o resultado filtrado, na ordem exibida.</p>
          <p>Retiradas mais recentes primeiro, pelo número do empréstimo. Datas e horários de Brasília.</p>
          {lista.length === 0 ? <p>Nenhum empréstimo registrado.</p> : visiveis.length === 0 ? (
            <p>Nenhum empréstimo encontrado para os filtros selecionados.</p>
          ) : <>
          <div className="tabela-container" role="region" aria-label="Lista de empréstimos" tabIndex={0}>
            <table className="tabela-estoque tabela-emprestimos">
              <caption className="somente-leitor">Empréstimos e pendências, por número decrescente</caption>
              <thead><tr>
                <th scope="col">Item e retirada</th><th scope="col">Responsável</th>
                <th scope="col">Retirado</th><th scope="col">Devolvido</th><th scope="col">Pendente</th>
                <th scope="col">Situação</th><th scope="col">Ação</th>
              </tr></thead>
              <tbody>{visiveis.map((emprestimo) => (
                <tr key={emprestimo.id} className={emprestimo.id === selecionadoId ? 'item-em-edicao' : undefined}>
                  <th scope="row">{emprestimo.itemNome}
                    <time className="nota-item" dateTime={emprestimo.dataRetirada}>
                      #{emprestimo.id} · {new Date(emprestimo.dataRetirada).toLocaleString('pt-BR', { timeZone: 'America/Sao_Paulo' })}
                    </time>
                    <small className="nota-item">Item #{emprestimo.itemId}</small>
                  </th>
                  <td>{emprestimo.responsavelNome}<small className="nota-item">Usuário #{emprestimo.responsavelId}</small></td>
                  <td>{emprestimo.quantidadeRetirada}</td><td>{emprestimo.quantidadeDevolvida}</td>
                  <td><strong className={`pendencia-emprestimo ${emprestimo.aberto ? 'em-aberto' : 'encerrado'}`}>
                    {emprestimo.quantidadePendente}
                  </strong></td>
                  <td className="situacao-emprestimo">{emprestimo.aberto ? 'Em aberto' : 'Encerrado'}</td>
                  <td>{acaoDevolucao(emprestimo)}</td>
                </tr>
              ))}</tbody>
            </table>
          </div>
          <ul className="emprestimos-mobile" aria-label="Resumo dos empréstimos">
            {visiveis.map(emprestimo => <li key={emprestimo.id}>
              <h3>{emprestimo.itemNome} <small>(item #{emprestimo.itemId})</small></h3>
              <p>Empréstimo #{emprestimo.id} · <time dateTime={emprestimo.dataRetirada}>
                {new Date(emprestimo.dataRetirada).toLocaleString('pt-BR', { timeZone: 'America/Sao_Paulo' })}
              </time></p>
              <p>Responsável pela retirada: {emprestimo.responsavelNome} (#{emprestimo.responsavelId})</p>
              <dl className="resumo-emprestimo">
                <div><dt>Retirado</dt><dd>{emprestimo.quantidadeRetirada}</dd></div>
                <div><dt>Devolvido</dt><dd>{emprestimo.quantidadeDevolvida}</dd></div>
                <div><dt>Pendente</dt><dd><strong className={`pendencia-emprestimo ${emprestimo.aberto ? 'em-aberto' : 'encerrado'}`}>
                  {emprestimo.quantidadePendente}
                </strong></dd></div>
              </dl>
              <p>Situação: <strong>{emprestimo.aberto ? 'Em aberto' : 'Encerrado'}</strong></p>
              {acaoDevolucao(emprestimo)}
            </li>)}
          </ul>
          </>}
          {selecionado && <PainelOperacao titulo={`Devolver ${selecionado.itemNome} (#${selecionado.id})`}
            enviando={enviando} aoFechar={fecharDevolucao} retornarFoco={botaoDevolucao.current}>
          <form onSubmit={enviar} aria-label="Registrar devolução">
            <p>Responsável pela retirada: {selecionado.responsavelNome} (#{selecionado.responsavelId})</p>
            <p><strong>Quantidade pendente: {selecionado.quantidadePendente}</strong></p>
            <p>Informe parte da pendência ou use o total. A confirmação depende do servidor.</p>
            <label htmlFor="quantidade-devolucao">Quantidade devolvida</label>
            <input ref={campoQuantidade} id="quantidade-devolucao" type="number" min={1} max={selecionado.quantidadePendente}
              step={1} required disabled={enviando} value={quantidade} onChange={(evento) => setQuantidade(evento.target.value)} />
            <button type="button" className="botao-secundario" disabled={enviando} onClick={() => {
              setQuantidade(String(selecionado.quantidadePendente))
              setErro('')
              campoQuantidade.current?.focus()
            }}>Usar toda a pendência ({selecionado.quantidadePendente})</button>
            {quantidadeValida && <p className="previa-saldo">
              Pendência após a devolução: {selecionado.quantidadePendente - valorDevolucao}.
              {valorDevolucao === selecionado.quantidadePendente ? ' O empréstimo será encerrado.' : ' O empréstimo continuará em aberto.'}
            </p>}
            {erro && <p role="alert" className="erro">{erro}</p>}
            <div className="acoes-formulario">
              <button type="submit" disabled={enviando}>{enviando ? 'Registrando...' : 'Registrar devolução'}</button>
              <button type="button" className="botao-secundario" disabled={enviando}
                onClick={fecharDevolucao}>Cancelar</button>
            </div>
          </form>
          </PainelOperacao>}
        </>
      )}
    </section>
  )
}

export default Emprestimos
