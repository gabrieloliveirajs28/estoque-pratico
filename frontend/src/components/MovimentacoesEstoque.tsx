import { useEffect, useRef, useState, type FormEvent } from 'react'
import usePreenchimentoPendente from '../hooks/usePreenchimentoPendente'
import {
  listarItens, listarMovimentacoes, listarSaidas, registrarEntrada, registrarSaida,
  type Item, type Movimentacao, type Perfil, type TipoMovimentacao,
} from '../services/api'

function MovimentacoesEstoque({ tipo, perfil, itemInicialId }: {
  tipo: Exclude<TipoMovimentacao, 'DEVOLUCAO'>
  perfil: Perfil
  itemInicialId?: number
}) {
  const entrada = tipo === 'ENTRADA'
  const titulo = entrada ? 'Entradas de estoque' : 'Saídas de estoque'
  const tituloHistorico = entrada ? 'Histórico de entradas' : 'Histórico de saídas'
  const operacao = entrada ? 'entrada' : 'saída'
  const [itens, setItens] = useState<Item[]>([])
  const [movimentacoes, setMovimentacoes] = useState<Movimentacao[]>([])
  const [carregando, setCarregando] = useState(true)
  const [tentativa, setTentativa] = useState(0)
  const [erroCarregamento, setErroCarregamento] = useState('')
  const [itemId, setItemId] = useState(itemInicialId?.toString() ?? '')
  const [quantidade, setQuantidade] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [erro, setErro] = useState('')
  const [mensagem, setMensagem] = useState('')
  const envioEmCurso = useRef(false)
  const itemDeOrigem = useRef(itemInicialId?.toString() ?? '')
  usePreenchimentoPendente(itemId !== itemDeOrigem.current || quantidade.trim() !== '', enviando)

  useEffect(() => {
    let ativo = true
    setCarregando(true)
    setErroCarregamento('')
    Promise.all([listarItens(), entrada ? listarMovimentacoes() : listarSaidas()])
      .then(([listaItens, historico]) => {
        if (ativo) {
          setItens(listaItens)
          setMovimentacoes(historico.filter((movimentacao) => movimentacao.tipo === tipo))
          if (itemId && !listaItens.some((item) => item.id === Number(itemId))) {
            itemDeOrigem.current = ''
            setItemId('')
            setErro('O item indicado não foi encontrado. Selecione outro item da lista.')
          }
        }
      })
      .catch((falha: Error) => {
        if (ativo) setErroCarregamento(falha instanceof TypeError
          ? 'Não foi possível conectar ao servidor. Confira a conexão e tente novamente.'
          : falha.message)
      })
      .finally(() => { if (ativo) setCarregando(false) })
    return () => { ativo = false }
  }, [tentativa, entrada, tipo])

  const itemSelecionado = itens.find((item) => item.id === Number(itemId))
  const limiteQuantidade = entrada
    ? 2147483647 - (itemSelecionado?.quantidadeDisponivel ?? 0)
    : (itemSelecionado?.quantidadeDisponivel ?? 0)
  const semEstoque = !entrada && itemSelecionado?.quantidadeDisponivel === 0
  const quantidadeInformada = Number(quantidade)
  const quantidadeValida = Number.isSafeInteger(quantidadeInformada)
    && quantidadeInformada > 0 && quantidadeInformada <= limiteQuantidade
  const saldoPrevisto = itemSelecionado && quantidadeValida
    ? itemSelecionado.quantidadeDisponivel + (entrada ? quantidadeInformada : -quantidadeInformada)
    : null

  function atualizar() {
    setErro('')
    setMensagem('')
    setTentativa((valor) => valor + 1)
  }

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (envioEmCurso.current) return
    setErro('')
    setMensagem('')
    const quantidadeInformada = Number(quantidade)
    if (!itemSelecionado || !Number.isSafeInteger(quantidadeInformada) || quantidadeInformada <= 0) {
      setErro('Selecione um item e informe uma quantidade inteira maior que zero.')
      return
    }
    if (quantidadeInformada > limiteQuantidade) {
      setErro(entrada ? 'A entrada ultrapassa a quantidade máxima permitida para o item.' : 'Quantidade insuficiente em estoque.')
      return
    }
    envioEmCurso.current = true
    setEnviando(true)
    try {
      const resultado = entrada
        ? await registrarEntrada(itemSelecionado.id, quantidadeInformada)
        : await registrarSaida(itemSelecionado.id, quantidadeInformada)
      setItens((lista) => lista.map((item) => item.id === resultado.item.id ? resultado.item : item))
      setMovimentacoes((lista) => [resultado.movimentacao, ...lista])
      itemDeOrigem.current = itemId
      setQuantidade('')
      const aviso = !entrada && resultado.item.retornavel ? ' Empréstimo aberto. Consulte Empréstimos e devoluções.' : ''
      setMensagem(`${entrada ? 'Entrada' : 'Saída'} registrada com sucesso. Saldo de ${resultado.item.nome}: ${resultado.item.quantidadeDisponivel}.${aviso}`)
    } catch (falha) {
      setErro(falha instanceof TypeError
        ? `Não foi possível confirmar a ${operacao}. Confira o estoque e o histórico antes de tentar novamente.`
        : (falha as Error).message)
    } finally {
      envioEmCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <section className="cartao" aria-labelledby="titulo-movimentacoes">
      <h2 id="titulo-movimentacoes">{titulo}</h2>
      <p>{entrada ? 'Registre materiais e equipamentos recebidos para aumentar a quantidade disponível.'
        : 'Registre a retirada de materiais e equipamentos. A quantidade será descontada do estoque.'}</p>
      {carregando ? <p role="status">Carregando itens e histórico...</p> : erroCarregamento ? (
        <div>
          <p className="erro" role="alert">{erroCarregamento}</p>
          <button type="button" onClick={atualizar}>Tentar novamente</button>
        </div>
      ) : (
        <>
          {mensagem && <p className="sucesso" role="status">{mensagem}</p>}
          <button type="button" className="botao-secundario" disabled={enviando} onClick={atualizar}>
            Atualizar saldo e histórico
          </button>
          {itens.length === 0 ? <p>{perfil === 'GERENTE'
            ? 'Cadastre um item na seção Estoque para registrar uma movimentação.'
            : 'Nenhum item cadastrado. Solicite o cadastro ao Gerente.'}</p> : (
            <form onSubmit={enviar} aria-label={`Registrar ${operacao} de estoque`}>
              <label htmlFor="item-movimentacao">Item</label>
              <select id="item-movimentacao" required disabled={enviando} value={itemId}
                onChange={(evento) => { setItemId(evento.target.value); setErro(''); setMensagem('') }}>
                <option value="">Selecione um item</option>
                {itens.map((item) => <option key={item.id} value={item.id}>{item.nome} — {item.categoria}</option>)}
              </select>
              {itemSelecionado && <p role="status">Quantidade disponível: {itemSelecionado.quantidadeDisponivel}</p>}
              {!entrada && itemSelecionado?.retornavel && <p>Este item é retornável. A saída abrirá um empréstimo em seu nome.</p>}
              {semEstoque && <p>Este item não possui quantidade disponível para retirada.</p>}
              <label htmlFor="quantidade-movimentacao">{entrada ? 'Quantidade recebida' : 'Quantidade retirada'}</label>
              <input id="quantidade-movimentacao" type="number" required min={1} max={limiteQuantidade} step={1}
                disabled={enviando} value={quantidade} onChange={(evento) => setQuantidade(evento.target.value)} />
              {saldoPrevisto !== null && <p className="previa-saldo" role="status">
                Prévia do saldo após a {operacao}: <strong>{saldoPrevisto}</strong>.
                {' '}A confirmação depende do servidor; o saldo pode mudar até o envio.
              </p>}
              {erro && <p className="erro" role="alert">{erro}</p>}
              <button type="submit" disabled={enviando || semEstoque}>{enviando ? 'Registrando...' : `Registrar ${operacao}`}</button>
            </form>
          )}

          <h3>{tituloHistorico}</h3>
          {!entrada && <p>{perfil === 'GERENTE' ? 'Todas as saídas registradas.' : 'Somente as suas retiradas aparecem neste histórico.'}</p>}
          {movimentacoes.length === 0 ? <p>Nenhuma {operacao} registrada.</p> : (
            <div className="tabela-container" role="region" aria-label={tituloHistorico} tabIndex={0}>
              <table className="tabela-estoque">
                <caption className="somente-leitor">Movimentações mais recentes primeiro</caption>
                <thead><tr>
                  <th scope="col">Data e hora</th>
                  <th scope="col">Item</th>
                  <th scope="col" className="quantidade">Quantidade</th>
                  <th scope="col">Responsável</th>
                </tr></thead>
                <tbody>
                  {movimentacoes.map((movimentacao) => <tr key={movimentacao.id}>
                    <td><time dateTime={movimentacao.data}>{new Date(movimentacao.data).toLocaleString('pt-BR')}</time></td>
                    <th scope="row">{movimentacao.itemNome}</th>
                    <td className="quantidade">{movimentacao.quantidade}</td>
                    <td>{movimentacao.responsavelNome}</td>
                  </tr>)}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </section>
  )
}

export default MovimentacoesEstoque
