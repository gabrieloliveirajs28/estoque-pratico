import { useEffect, useState } from 'react'
import { consultarDashboard, type Perfil, type ResumoDashboard } from '../services/api'

function Dashboard({ perfil, aoNavegar }: {
  perfil: Perfil
  aoNavegar: (destino: 'estoque' | 'entradas' | 'saidas' | 'emprestimos', filtro?: 'sem-estoque' | 'aberto') => void
}) {
  const [resumo, setResumo] = useState<ResumoDashboard | null>(null)
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState('')
  const [tentativa, setTentativa] = useState(0)
  const gerente = perfil === 'GERENTE'

  useEffect(() => {
    let ativo = true
    consultarDashboard()
      .then((dados) => { if (ativo) setResumo(dados) })
      .catch((falha: Error) => { if (ativo) setErro(falha.message) })
      .finally(() => { if (ativo) setCarregando(false) })
    return () => { ativo = false }
  }, [tentativa])

  function atualizar() {
    setCarregando(true)
    setResumo(null)
    setErro('')
    setTentativa((valor) => valor + 1)
  }

  function formatarData(data: string) {
    return new Date(data).toLocaleString('pt-BR', { timeZone: resumo?.fusoHorario })
  }

  return (
    <section className="cartao" aria-labelledby="titulo-dashboard">
      <div className="dashboard-cabecalho">
        <div>
          <h2 id="titulo-dashboard">Dashboard</h2>
          <p>Visão geral do estoque{gerente ? ', das movimentações e dos empréstimos.' : ', das suas retiradas e dos seus empréstimos.'}</p>
        </div>
        <button type="button" className="botao-secundario" disabled={carregando} onClick={atualizar}>
          Atualizar Dashboard
        </button>
      </div>

      {carregando ? <p role="status">Carregando indicadores...</p> : erro ? (
        <div>
          <p className="erro" role="alert">{erro}</p>
          <button type="button" onClick={atualizar}>Tentar novamente</button>
        </div>
      ) : resumo && (
        <>
          <p className="dashboard-referencia">Movimentações do dia {resumo.dataReferencia.split('-').reverse().join('/')}.
            {' '}Horário de Brasília. Atualizado em <time dateTime={resumo.atualizadoEm}>{formatarData(resumo.atualizadoEm)}</time>.</p>

          <dl className="dashboard-indicadores">
            <div className="dashboard-indicador">
              <dt>Itens ativos</dt>
              <dd><strong>{resumo.totalItens}</strong><p>Cadastros ativos no estoque</p></dd>
            </div>
            <div className={`dashboard-indicador${resumo.itensSemEstoque > 0 ? ' dashboard-alerta' : ''}`}>
              <dt>Itens sem estoque</dt>
              <dd><strong>{resumo.itensSemEstoque}</strong><p>Itens ativos com saldo zero</p>
                <button type="button" className="botao-secundario" onClick={() => aoNavegar('estoque', 'sem-estoque')}>
                  Ver itens sem estoque
                </button>
              </dd>
            </div>
            {gerente && <div className="dashboard-indicador">
              <dt>Entradas hoje</dt>
              <dd><strong>{resumo.entradasHoje}</strong><p>Registros de recebimento</p></dd>
            </div>}
            <div className="dashboard-indicador">
              <dt>{gerente ? 'Saídas hoje' : 'Minhas saídas hoje'}</dt>
              <dd><strong>{resumo.saidasHoje}</strong><p>{gerente ? 'Registros de retirada' : 'Registros de retirada feitos por você'}</p></dd>
            </div>
            <div className={`dashboard-indicador${resumo.emprestimosAbertos > 0 ? ' dashboard-alerta' : ''}`}>
              <dt>{gerente ? 'Empréstimos em aberto' : 'Meus empréstimos em aberto'}</dt>
              <dd><strong>{resumo.emprestimosAbertos}</strong><p>Registros de empréstimo com devolução pendente</p>
                <button type="button" className="botao-secundario" onClick={() => aoNavegar('emprestimos', 'aberto')}>
                  Ver empréstimos em aberto
                </button>
              </dd>
            </div>
            <div className="dashboard-indicador">
              <dt>{gerente ? 'Unidades pendentes' : 'Minhas unidades pendentes'}</dt>
              <dd><strong>{resumo.unidadesPendentes}</strong><p>Soma das unidades ainda a devolver</p>
                <button type="button" className="botao-secundario" onClick={() => aoNavegar('emprestimos', 'aberto')}>
                  Consultar unidades pendentes
                </button>
              </dd>
            </div>
          </dl>
          <p>{gerente ? 'Pendências de todos os responsáveis, considerando todas as datas de retirada.'
            : 'Pendências somente dos seus empréstimos, considerando todas as datas de retirada.'}</p>
          {resumo.totalItens === 0 && <p>Nenhum item ativo.{gerente
            ? ' Abra o Estoque para cadastrar ou reativar um item.' : ' Solicite o cadastro ou a reativação ao Gerente.'}</p>}
          {resumo.itensSemEstoque > 0 && <p className="dashboard-aviso">
            Há itens sem quantidade disponível. Use Ver itens sem estoque para identificá-los.
          </p>}

          <div className="acoes-formulario dashboard-acoes" aria-label="Ações do Dashboard">
            <button type="button" onClick={() => aoNavegar('estoque')}>Consultar estoque</button>
            {gerente && <button type="button" className="botao-secundario" onClick={() => aoNavegar('entradas')}>Registrar entrada</button>}
            <button type="button" className="botao-secundario" onClick={() => aoNavegar('saidas')}>Registrar saída</button>
          </div>

          {gerente && <>
            <h3>Movimentações recentes</h3>
            <p>Até cinco registros mais recentes, incluindo dias anteriores.</p>
            {resumo.movimentacoesRecentes.length === 0 ? <p>Nenhuma movimentação registrada.</p> : (
              <div className="tabela-container" role="region" aria-label="Movimentações recentes" tabIndex={0}>
                <table className="tabela-estoque">
                  <caption className="somente-leitor">Últimas cinco movimentações, da mais recente para a mais antiga</caption>
                  <thead><tr>
                    <th scope="col">Data e hora</th><th scope="col">Item</th><th scope="col">Tipo</th>
                    <th scope="col" className="quantidade">Quantidade</th><th scope="col">Responsável</th>
                  </tr></thead>
                  <tbody>{resumo.movimentacoesRecentes.map((movimentacao) => <tr key={movimentacao.id}>
                    <td><time dateTime={movimentacao.data}>{formatarData(movimentacao.data)}</time></td>
                    <th scope="row">{movimentacao.itemNome}</th>
                    <td>{movimentacao.tipo === 'DEVOLUCAO' ? 'Devolução' : movimentacao.tipo === 'ENTRADA' ? 'Entrada' : 'Saída'}</td>
                    <td className="quantidade">{movimentacao.quantidade}</td>
                    <td>{movimentacao.responsavelNome}</td>
                  </tr>)}</tbody>
                </table>
              </div>
            )}
          </>}
        </>
      )}
    </section>
  )
}

export default Dashboard
