import { useEffect, useRef, useState, type FormEvent } from 'react'
import PainelOperacao from './PainelOperacao'
import usePreenchimentoPendente from '../hooks/usePreenchimentoPendente'
import { confirmarDescarte } from '../services/protecaoPreenchimento'
import { definirItemArquivado, listarItens, salvarItem, type DadosItem, type Item, type Perfil, type SituacaoItens } from '../services/api'
import { baixarCsv } from '../services/csv'

const formularioInicial: DadosItem = { nome: '', categoria: '', retornavel: false }

function Estoque({ perfil, aoMovimentar, disponibilidadeInicial }: {
  perfil: Perfil
  aoMovimentar: (tipo: 'ENTRADA' | 'SAIDA', itemId: number) => void
  disponibilidadeInicial?: 'sem-estoque'
}) {
  const [itens, setItens] = useState<Item[]>([])
  const [carregando, setCarregando] = useState(true)
  const [tentativa, setTentativa] = useState(0)
  const [erroLista, setErroLista] = useState('')
  const [busca, setBusca] = useState('')
  const [categoria, setCategoria] = useState('')
  const [retornavel, setRetornavel] = useState<'todos' | 'sim' | 'nao'>('todos')
  const [situacao, setSituacao] = useState<SituacaoItens>('ativos')
  const [disponibilidade, setDisponibilidade] = useState<'todos' | 'com-saldo' | 'sem-estoque'>(disponibilidadeInicial ?? 'todos')
  const [dados, setDados] = useState<DadosItem>(formularioInicial)
  const [itemEmEdicao, setItemEmEdicao] = useState<Item | null>(null)
  const [itemParaArquivamento, setItemParaArquivamento] = useState<Item | null>(null)
  const [erroArquivamento, setErroArquivamento] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [erroFormulario, setErroFormulario] = useState('')
  const [mensagem, setMensagem] = useState('')
  const envioEmCurso = useRef(false)
  const botaoEdicao = useRef<HTMLButtonElement | null>(null)
  const botaoArquivamento = useRef<HTMLButtonElement | null>(null)
  const gerente = perfil === 'GERENTE'
  const origem = itemEmEdicao ?? formularioInicial
  const alterado = gerente && (dados.nome.trim() !== origem.nome.trim()
    || dados.categoria.trim() !== origem.categoria.trim() || dados.retornavel !== origem.retornavel)
  usePreenchimentoPendente(alterado, enviando)

  useEffect(() => {
    let ativo = true
    setCarregando(true)
    setErroLista('')
    listarItens('todos')
      .then((lista) => { if (ativo) setItens(lista) })
      .catch((falha: Error) => {
        if (ativo) setErroLista(falha instanceof TypeError
          ? 'Não foi possível carregar o estoque. Confira a conexão e tente novamente.'
          : falha.message)
      })
      .finally(() => { if (ativo) setCarregando(false) })
    return () => { ativo = false }
  }, [tentativa])

  async function editarItem(item: Item, botao: HTMLButtonElement) {
    if (!await confirmarDescarte(alterado, enviando)) return
    botaoEdicao.current = botao
    setItemEmEdicao(item)
    setDados({ nome: item.nome, categoria: item.categoria, retornavel: item.retornavel })
    setErroFormulario('')
    setMensagem('')
  }

  async function cancelarEdicao() {
    if (!await confirmarDescarte(alterado, enviando)) return
    setItemEmEdicao(null)
    setDados(formularioInicial)
    setErroFormulario('')
    setMensagem('')
  }

  async function prepararArquivamento(item: Item, botao: HTMLButtonElement) {
    if (!await confirmarDescarte(alterado, enviando)) return
    setItemEmEdicao(null)
    setDados(formularioInicial)
    setErroFormulario('')
    setErroArquivamento('')
    setMensagem('')
    botaoArquivamento.current = botao
    setItemParaArquivamento(item)
  }

  async function confirmarArquivamento(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (!itemParaArquivamento || envioEmCurso.current) return
    envioEmCurso.current = true
    setEnviando(true)
    setErroArquivamento('')
    try {
      const salvo = await definirItemArquivado(itemParaArquivamento.id, !itemParaArquivamento.arquivado)
      setItens((lista) => lista.map((item) => item.id === salvo.id ? salvo : item))
      setMensagem(salvo.arquivado ? 'Item arquivado. Consulte-o pelo filtro de situação.' : 'Item reativado. Ele está disponível nas operações do estoque.')
      setItemParaArquivamento(null)
    } catch (falha) {
      setErroArquivamento(falha instanceof TypeError
        ? 'Não foi possível conectar ao servidor. Confira a conexão e tente novamente.'
        : (falha as Error).message)
    } finally {
      envioEmCurso.current = false
      setEnviando(false)
    }
  }

  function limparFiltros() {
    setBusca('')
    setCategoria('')
    setRetornavel('todos')
    setDisponibilidade('todos')
    setSituacao('ativos')
  }

  async function enviarItem(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (envioEmCurso.current) return
    setErroFormulario('')
    setMensagem('')
    const dadosLimpos = { ...dados, nome: dados.nome.trim(), categoria: dados.categoria.trim() }
    if (!dadosLimpos.nome || !dadosLimpos.categoria) {
      setErroFormulario('Preencha o nome e a categoria do item.')
      return
    }
    envioEmCurso.current = true
    setEnviando(true)
    try {
      const salvo = await salvarItem(dadosLimpos, itemEmEdicao?.id)
      setItens((lista) => {
        const atualizada = itemEmEdicao
          ? lista.map((item) => item.id === salvo.id ? salvo : item)
          : [...lista, salvo]
        return atualizada.sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'))
      })
      setMensagem(itemEmEdicao ? 'Item atualizado com sucesso.' : 'Item cadastrado com sucesso.')
      setItemEmEdicao(null)
      setDados(formularioInicial)
      limparFiltros()
    } catch (falha) {
      setErroFormulario(falha instanceof TypeError
        ? 'Não foi possível conectar ao servidor. Confira a conexão e tente novamente.'
        : (falha as Error).message)
    } finally {
      envioEmCurso.current = false
      setEnviando(false)
    }
  }

  const termo = busca.trim().toLocaleLowerCase('pt-BR')
  const categorias = [...new Set(itens.map((item) => item.categoria))]
    .sort((a, b) => a.localeCompare(b, 'pt-BR'))
  const itensVisiveis = itens.filter((item) => {
    const correspondeSituacao = situacao === 'todos' || item.arquivado === (situacao === 'arquivados')
    const correspondeBusca = item.nome.toLocaleLowerCase('pt-BR').includes(termo)
      || item.categoria.toLocaleLowerCase('pt-BR').includes(termo)
    const correspondeCategoria = categoria === '' || item.categoria === categoria
    const correspondeRetornavel = retornavel === 'todos'
      || item.retornavel === (retornavel === 'sim')
    const correspondeDisponibilidade = disponibilidade === 'todos'
      || (disponibilidade === 'com-saldo' && item.quantidadeDisponivel > 0)
      || (disponibilidade === 'sem-estoque' && item.quantidadeDisponivel === 0)
    return correspondeSituacao && correspondeBusca && correspondeCategoria && correspondeRetornavel && correspondeDisponibilidade
  })

  const formularioItem = (
    <form className="formulario-item" onSubmit={enviarItem} aria-label={itemEmEdicao ? 'Editar item' : 'Cadastrar item'}>
      <h3 hidden={!!itemEmEdicao}>Cadastrar item</h3>
      <p>{itemEmEdicao
        ? `Editando: ${itemEmEdicao.nome}. Quantidade disponível: ${itemEmEdicao.quantidadeDisponivel}.`
        : 'Novos itens começam com quantidade disponível zero.'}</p>
      <label htmlFor="nome-item">Nome</label>
      <input id="nome-item" required maxLength={255} disabled={enviando}
        value={dados.nome} onChange={(evento) => setDados({ ...dados, nome: evento.target.value })} />
      <label htmlFor="categoria-item">Categoria</label>
      <input id="categoria-item" list="categorias-existentes" required maxLength={255} disabled={enviando}
        value={dados.categoria} onChange={(evento) => setDados({ ...dados, categoria: evento.target.value })} />
      <datalist id="categorias-existentes">
        {categorias.map((nome) => <option key={nome} value={nome} />)}
      </datalist>
      <label className="opcao-item">
        <input type="checkbox" checked={dados.retornavel} disabled={enviando}
          onChange={(evento) => setDados({ ...dados, retornavel: evento.target.checked })} />
        Item retornável (as saídas geram empréstimos)
      </label>
      {erroFormulario && <p className="erro" role="alert">{erroFormulario}</p>}
      <div className="acoes-formulario">
        <button type="submit" disabled={enviando}>
          {enviando ? 'Salvando...' : itemEmEdicao ? 'Salvar alterações' : 'Cadastrar item'}
        </button>
        {itemEmEdicao && <button type="button" className="botao-secundario"
          disabled={enviando} onClick={cancelarEdicao}>Cancelar edição</button>}
      </div>
    </form>
  )

  return (
    <section className="cartao" aria-labelledby="titulo-estoque">
      <h2 id="titulo-estoque">Estoque</h2>
      <p>Consulte os materiais e equipamentos e suas quantidades disponíveis.</p>
      <p>Itens arquivados continuam no histórico. Novas entradas, saídas e edições exigem reativação pelo Gerente.</p>
      {mensagem && <p className="sucesso" role="status">{mensagem}</p>}

      {carregando ? <p role="status">Carregando estoque...</p> : erroLista ? (
        <div>
          <p className="erro" role="alert">{erroLista}</p>
          <button type="button" onClick={() => setTentativa((valor) => valor + 1)}>Tentar novamente</button>
        </div>
      ) : (
        <>
          <fieldset className="filtros-estoque">
            <legend>Filtrar estoque</legend>
            <div>
              <label htmlFor="filtro-situacao">Situação</label>
              <select id="filtro-situacao" value={situacao}
                onChange={(evento) => setSituacao(evento.target.value as SituacaoItens)}>
                <option value="ativos">Ativos</option>
                <option value="arquivados">Arquivados</option>
                <option value="todos">Todos</option>
              </select>
            </div>
            <div className="busca-estoque">
              <label htmlFor="busca-item">Buscar por nome ou categoria</label>
              <input id="busca-item" type="search" value={busca}
                onChange={(evento) => setBusca(evento.target.value)} />
            </div>
            <div>
              <label htmlFor="filtro-categoria">Categoria</label>
              <select id="filtro-categoria" value={categoria}
                onChange={(evento) => setCategoria(evento.target.value)}>
                <option value="">Todas as categorias</option>
                {categorias.map((nome) => <option key={nome} value={nome}>{nome}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="filtro-retornavel">Retornável</label>
              <select id="filtro-retornavel" value={retornavel}
                onChange={(evento) => setRetornavel(evento.target.value as typeof retornavel)}>
                <option value="todos">Todos</option>
                <option value="sim">Sim</option>
                <option value="nao">Não</option>
              </select>
            </div>
            <div>
              <label htmlFor="filtro-disponibilidade">Disponibilidade</label>
              <select id="filtro-disponibilidade" value={disponibilidade}
                onChange={(evento) => setDisponibilidade(evento.target.value as typeof disponibilidade)}>
                <option value="todos">Todos</option>
                <option value="com-saldo">Com saldo</option>
                <option value="sem-estoque">Sem estoque</option>
              </select>
            </div>
            <button type="button" className="botao-secundario" onClick={limparFiltros}>Limpar filtros</button>
          </fieldset>
          <p className="resumo-estoque" role="status">
            Exibindo {itensVisiveis.length} de {itens.length} {itens.length === 1 ? 'item' : 'itens'}
          </p>
          <button type="button" className="botao-secundario" disabled={itensVisiveis.length === 0}
            aria-describedby="exportacao-estoque" onClick={() => baixarCsv('resgate-estoque.csv',
              ['Número do item', 'Nome', 'Categoria', 'Quantidade disponível', 'Retornável', 'Situação'],
              itensVisiveis.map(item => [item.id, item.nome, item.categoria,
                item.quantidadeDisponivel, item.retornavel ? 'Sim' : 'Não', item.arquivado ? 'Arquivado' : 'Ativo']))}>
            Exportar estoque em CSV
          </button>
          <p id="exportacao-estoque">O CSV inclui todo o resultado filtrado, na ordem exibida.</p>
          {itens.length === 0 ? (
            <p>Nenhum item cadastrado.{gerente ? ' Use o formulário abaixo para cadastrar o primeiro item.' : ''}</p>
          ) : itensVisiveis.length === 0 ? (
            <p>Nenhum item encontrado para a busca e os filtros selecionados.</p>
          ) : (
            <div className="tabela-container" role="region" aria-label="Lista de itens" tabIndex={0}>
              <table className="tabela-estoque">
                <caption className="somente-leitor">Materiais e equipamentos em estoque</caption>
                <thead>
                  <tr>
                    <th scope="col">Nome</th>
                    <th scope="col">Categoria</th>
                    <th scope="col" className="quantidade">Quantidade disponível</th>
                    <th scope="col">Ações</th>
                  </tr>
                </thead>
                <tbody>
                  {itensVisiveis.map((item) => (
                    <tr key={item.id} className={itemEmEdicao?.id === item.id ? 'item-em-edicao' : undefined}>
                      <th scope="row">{item.nome}{item.retornavel && <small className="nota-item">Retornável</small>}
                        {item.arquivado && <small className="nota-item">Arquivado</small>}</th>
                      <td>{item.categoria}</td>
                      <td className="quantidade">
                        {item.quantidadeDisponivel}
                        <span className={`situacao-estoque ${item.quantidadeDisponivel === 0 ? 'sem-estoque' : 'com-saldo'}`}>
                          {item.quantidadeDisponivel === 0 ? 'Sem estoque' : 'Com saldo'}
                        </span>
                      </td>
                      <td><div className="acoes-item">
                        {!item.arquivado && <button type="button" disabled={enviando} aria-label={`Registrar saída de ${item.nome}`}
                          onClick={() => aoMovimentar('SAIDA', item.id)}>Registrar saída</button>}
                        {gerente && !item.arquivado && <>
                          <button type="button" className="botao-secundario" disabled={enviando}
                            aria-label={`Registrar entrada de ${item.nome}`}
                            onClick={() => aoMovimentar('ENTRADA', item.id)}>Registrar entrada</button>
                          <button type="button" className="botao-secundario" disabled={enviando}
                            aria-label={`Editar ${item.nome}`} onClick={(evento) => editarItem(item, evento.currentTarget)}>Editar</button>
                        </>}
                        {gerente && <button type="button" className="botao-secundario" disabled={enviando}
                          aria-label={`${item.arquivado ? 'Reativar' : 'Arquivar'} ${item.nome}`}
                          onClick={(evento) => prepararArquivamento(item, evento.currentTarget)}>
                          {item.arquivado ? 'Reativar' : 'Arquivar'}</button>}
                        {!gerente && item.arquivado && <span>Reativação pelo Gerente</span>}
                      </div></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {gerente && (
            itemEmEdicao ? <PainelOperacao titulo={`Editar ${itemEmEdicao.nome}`}
              enviando={enviando} aoFechar={cancelarEdicao} retornarFoco={botaoEdicao.current}>
              {formularioItem}</PainelOperacao> : formularioItem
          )}
          {gerente && itemParaArquivamento && <PainelOperacao
            titulo={`${itemParaArquivamento.arquivado ? 'Reativar' : 'Arquivar'} ${itemParaArquivamento.nome}`}
            enviando={enviando} aoFechar={() => { if (!envioEmCurso.current) setItemParaArquivamento(null) }}
            retornarFoco={botaoArquivamento.current}>
            <form onSubmit={confirmarArquivamento}>
              <p>{itemParaArquivamento.arquivado
                ? 'A reativação permite novas entradas, saídas e edições deste item.'
                : 'Para arquivar, o item precisa estar com saldo zero e sem empréstimos abertos. Novas entradas, saídas e edições ficarão bloqueadas até a reativação.'}</p>
              <p>O histórico, o saldo e a possibilidade de receber devoluções antigas são preservados.</p>
              {erroArquivamento && <p className="erro" role="alert">{erroArquivamento}</p>}
              <div className="acoes-formulario">
                <button type="submit" disabled={enviando}>
                  {enviando ? 'Salvando...' : itemParaArquivamento.arquivado ? 'Confirmar reativação' : 'Confirmar arquivamento'}
                </button>
                <button type="button" className="botao-secundario" disabled={enviando}
                  onClick={() => setItemParaArquivamento(null)}>Cancelar</button>
              </div>
            </form>
          </PainelOperacao>}
        </>
      )}
    </section>
  )
}

export default Estoque
