import { useEffect, useRef, useState, type FormEvent } from 'react'
import Estoque from './components/Estoque'
import Dashboard from './components/Dashboard'
import MinhaConta from './components/MinhaConta'
import MovimentacoesEstoque from './components/MovimentacoesEstoque'
import Emprestimos from './components/Emprestimos'
import Movimentacoes from './components/Movimentacoes'
import Usuarios from './components/Usuarios'
import ConfirmacaoDescarte from './components/ConfirmacaoDescarte'
import { avisarAntesDeSair, confirmarSaida, limparPreenchimentos } from './services/protecaoPreenchimento'
import {
  entrar,
  limparSessao,
  observarSessaoExpirada,
  sair,
  usuarioAtual,
  type Usuario,
} from './services/api'

type Tela = 'dashboard' | 'estoque' | 'usuarios' | 'conta' | 'entradas' | 'saidas' | 'emprestimos' | 'movimentacoes'
type FiltroConsulta = 'sem-estoque' | 'aberto'

const telas: Tela[] = ['dashboard', 'estoque', 'usuarios', 'conta', 'entradas', 'saidas', 'emprestimos', 'movimentacoes']

function telaDoEndereco(): Tela {
  const nome = window.location.hash.slice(2).split('?')[0]
  return telas.includes(nome as Tela) ? nome as Tela : 'dashboard'
}

function itemDoEndereco(): number | undefined {
  const tela = telaDoEndereco()
  if (tela !== 'entradas' && tela !== 'saidas') return undefined
  const parametro = new URLSearchParams(window.location.hash.split('?')[1]).get('item')
  const id = Number(parametro)
  return Number.isSafeInteger(id) && id > 0 ? id : undefined
}

function filtroDoEndereco(): FiltroConsulta | undefined {
  const parametros = new URLSearchParams(window.location.hash.split('?')[1])
  if (telaDoEndereco() === 'estoque' && parametros.get('disponibilidade') === 'sem-estoque') return 'sem-estoque'
  if (telaDoEndereco() === 'emprestimos' && parametros.get('situacao') === 'aberto') return 'aberto'
  return undefined
}

function indiceDoHistorico(): number | undefined {
  const indice = window.history.state?.indiceResgate
  return Number.isSafeInteger(indice) ? indice : undefined
}

function atualizarEndereco(tela: Tela, substituir = false, itemId?: number, filtro?: FiltroConsulta) {
  const parametros = new URLSearchParams()
  if ((tela === 'entradas' || tela === 'saidas') && itemId !== undefined) parametros.set('item', String(itemId))
  if (tela === 'estoque' && filtro === 'sem-estoque') parametros.set('disponibilidade', filtro)
  if (tela === 'emprestimos' && filtro === 'aberto') parametros.set('situacao', filtro)
  const consulta = parametros.toString()
  const endereco = '#/' + tela + (consulta ? '?' + consulta : '')
  const indice = indiceDoHistorico() ?? 0
  if (substituir) window.history.replaceState({ indiceResgate: indice }, '', endereco)
  else if (window.location.hash !== endereco) window.history.pushState({ indiceResgate: indice + 1 }, '', endereco)
}

function App() {
  const conteudo = useRef<HTMLElement>(null)
  const botaoMenu = useRef<HTMLButtonElement>(null)
  const [usuario, setUsuario] = useState<Usuario | null>(null)
  const [menuAberto, setMenuAberto] = useState(false)
  const [carregando, setCarregando] = useState(true)
  const [email, setEmail] = useState('')
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState('')
  const [mensagem, setMensagem] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [tela, setTela] = useState<Tela>(telaDoEndereco)
  const [itemInicialId, setItemInicialId] = useState<number | undefined>(itemDoEndereco)
  const [filtroInicial, setFiltroInicial] = useState<FiltroConsulta | undefined>(filtroDoEndereco)
  const navegacaoAtual = useRef({ hash: window.location.hash, indice: indiceDoHistorico() ?? 0,
    tela: telaDoEndereco(), itemId: itemDoEndereco(), filtro: filtroDoEndereco() })
  const restaurandoHistorico = useRef(false)
  const aguardandoNavegacao = useRef(false)

  function registrarEndereco(destino: Tela, substituir = false, itemId?: number, filtro?: FiltroConsulta) {
    atualizarEndereco(destino, substituir, itemId, filtro)
    navegacaoAtual.current = { hash: window.location.hash, indice: indiceDoHistorico() ?? 0,
      tela: destino, itemId, filtro }
  }

  useEffect(() => observarSessaoExpirada(() => {
    limparPreenchimentos()
    setUsuario(null)
    setSenha('')
    setEmail('')
    setErro('Sua sessão expirou. Entre novamente. Confira o histórico antes de repetir uma operação.')
    setMensagem('')
    setMenuAberto(false)
    setEnviando(false)
  }), [])

  useEffect(() => {
    window.history.replaceState({ indiceResgate: navegacaoAtual.current.indice }, '', window.location.href)
    async function acompanharEndereco() {
      if (aguardandoNavegacao.current) return
      const atual = navegacaoAtual.current
      const hash = window.location.hash
      if (restaurandoHistorico.current) {
        if (hash === atual.hash) restaurandoHistorico.current = false
        return
      }
      if (hash === atual.hash) {
        atual.indice = indiceDoHistorico() ?? atual.indice
        return
      }
      const destino = telaDoEndereco(), itemId = itemDoEndereco(), filtro = filtroDoEndereco()
      const indice = indiceDoHistorico()
      const descartaTela = destino !== atual.tela || itemId !== atual.itemId || filtro !== atual.filtro
      aguardandoNavegacao.current = true
      const permitir = !descartaTela || await confirmarSaida()
      aguardandoNavegacao.current = false
      if (!permitir) {
        if (indice !== undefined && indice !== atual.indice) {
          // Volta à entrada anterior sem desmontar o formulário nem perder o avanço.
          restaurandoHistorico.current = true
          window.history.go(atual.indice - indice)
        } else {
          // Endereço externo ao histórico marcado pelo aplicativo, como hash digitado.
          window.history.replaceState({ indiceResgate: atual.indice }, '',
            window.location.pathname + window.location.search + atual.hash)
        }
        return
      }
      const novoIndice = indice ?? atual.indice + 1
      window.history.replaceState({ indiceResgate: novoIndice }, '', window.location.href)
      navegacaoAtual.current = { hash, indice: novoIndice, tela: destino, itemId, filtro }
      setTela(destino)
      setItemInicialId(itemId)
      setFiltroInicial(filtro)
      setMenuAberto(false)
      conteudo.current?.focus()
    }
    window.addEventListener('popstate', acompanharEndereco)
    window.addEventListener('hashchange', acompanharEndereco)
    window.addEventListener('beforeunload', avisarAntesDeSair)
    return () => {
      window.removeEventListener('popstate', acompanharEndereco)
      window.removeEventListener('hashchange', acompanharEndereco)
      window.removeEventListener('beforeunload', avisarAntesDeSair)
    }
  }, [])

  useEffect(() => {
    usuarioAtual()
      .then(setUsuario)
      .catch((falha: Error) => setErro(falha.message))
      .finally(() => setCarregando(false))
  }, [])

  const restrita = (tela === 'usuarios' || tela === 'entradas' || tela === 'movimentacoes') && usuario?.perfil !== 'GERENTE'

  useEffect(() => {
    if (!usuario) return
    if (restrita) {
      setTela('dashboard')
      setItemInicialId(undefined)
      setFiltroInicial(undefined)
      registrarEndereco('dashboard', true)
      setErro('Você não tem permissão para acessar essa seção.')
    } else registrarEndereco(tela, true, itemInicialId, filtroInicial)
  }, [usuario, tela, restrita, itemInicialId, filtroInicial])

  async function navegar(destino: Tela, itemId?: number, filtro?: FiltroConsulta) {
    if (destino === tela && itemId === itemInicialId && filtro === filtroInicial) {
      setMenuAberto(false)
      conteudo.current?.focus()
      return
    }
    if (!await confirmarSaida()) return
    registrarEndereco(destino, false, itemId, filtro)
    setTela(destino)
    setItemInicialId(itemId)
    setFiltroInicial(filtro)
    setMenuAberto(false)
    setMensagem('')
    setErro('')
    conteudo.current?.focus()
  }

  async function fazerLogin(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    setErro('')
    setEnviando(true)
    try {
      const pessoa = await entrar(email, senha)
      limparSessao()
      setUsuario(pessoa)
      setSenha('')
      setMensagem('')
      setTela(telaDoEndereco())
      setItemInicialId(itemDoEndereco())
      setFiltroInicial(filtroDoEndereco())
      setMenuAberto(false)
    } catch (falha) {
      setErro((falha as Error).message)
    } finally {
      setEnviando(false)
    }
  }

  async function fazerLogout() {
    if (!await confirmarSaida()) return
    setErro('')
    try {
      await sair()
      limparSessao()
      limparPreenchimentos()
      setUsuario(null)
      setMensagem('')
    } catch (falha) {
      setErro((falha as Error).message)
    }
  }

  function concluirAlteracaoSenha() {
    limparPreenchimentos()
    limparSessao()
    setUsuario(null)
    setSenha('')
    setEmail(usuario?.email ?? '')
    setErro('')
    setMensagem('Senha alterada com sucesso. Entre novamente com sua nova senha.')
    setTela('dashboard')
    setItemInicialId(undefined)
    setFiltroInicial(undefined)
    registrarEndereco('dashboard', true)
  }

  function concluirEdicaoConta(atualizado: Usuario) {
    if (atualizado.id !== usuario?.id) return
    if (atualizado.email === usuario.email) {
      setUsuario(atualizado)
      return
    }
    limparPreenchimentos()
    limparSessao()
    setUsuario(null)
    setSenha('')
    setEmail(atualizado.email)
    setErro('')
    setMensagem('E-mail alterado com sucesso. Entre novamente com o novo e-mail e sua senha atual.')
    setMenuAberto(false)
    setTela('dashboard')
    registrarEndereco('dashboard', true)
  }

  if (carregando) {
    return <main className="pagina">Carregando...</main>
  }

  if (!usuario) {
    return (
      <main className="pagina pagina-login">
        <section className="cartao cartao-login">
          <p className="identificacao">Estoque Prático</p>
          <h1>Entrar</h1>
          <p>Use a conta autorizada para acessar o sistema.</p>
          {mensagem && <p className="sucesso" role="status">{mensagem}</p>}
          <form onSubmit={fazerLogin}>
            <label htmlFor="email-login">E-mail</label>
            <input id="email-login" type="email" autoComplete="username" required
              value={email} onChange={(evento) => setEmail(evento.target.value)} />
            <label htmlFor="senha-login">Senha</label>
            <input id="senha-login" type="password" autoComplete="current-password" required
              value={senha} onChange={(evento) => setSenha(evento.target.value)} />
            {erro && <p className="erro" role="alert">{erro}</p>}
            <button type="submit" disabled={enviando}>Entrar</button>
          </form>
        </section>
      </main>
    )
  }

  return (
    <div className="estrutura-app">
      <ConfirmacaoDescarte />
      <a className="pular-conteudo" href="#conteudo-principal" onClick={(evento) => { evento.preventDefault(); conteudo.current?.focus() }}>Pular para o conteúdo</a>
      <aside className="barra-lateral">
        <p className="identificacao">Estoque Prático</p>
        <p className="subtitulo-marca">Controle de estoque</p>
        <button ref={botaoMenu} className="alternar-menu" type="button" aria-expanded={menuAberto}
          aria-controls="menu-principal" onClick={() => setMenuAberto(!menuAberto)}>
          {menuAberto ? 'Fechar menu' : 'Abrir menu'}
        </button>
        <nav id="menu-principal" className={`navegacao ${menuAberto ? 'menu-aberto' : ''}`} onKeyDown={(evento) => {
          if (evento.key === 'Escape' && menuAberto) {
            setMenuAberto(false)
            botaoMenu.current?.focus()
          }
        }} aria-label="Seções do sistema">
          <button type="button" aria-current={tela === 'dashboard' ? 'page' : undefined}
            className={tela === 'dashboard' ? undefined : 'botao-secundario'}
            onClick={() => navegar('dashboard')}>Dashboard</button>
          <button type="button" aria-current={tela === 'estoque' ? 'page' : undefined}
            className={tela === 'estoque' ? undefined : 'botao-secundario'}
            onClick={() => navegar('estoque')}>Estoque</button>
          {usuario.perfil === 'GERENTE' && <button type="button"
            aria-current={tela === 'entradas' ? 'page' : undefined}
            className={tela === 'entradas' ? undefined : 'botao-secundario'}
            onClick={() => navegar('entradas')}>Entradas de estoque</button>}
          <button type="button" aria-current={tela === 'saidas' ? 'page' : undefined}
            className={tela === 'saidas' ? undefined : 'botao-secundario'}
            onClick={() => navegar('saidas')}>Saídas de estoque</button>
          <button type="button" aria-current={tela === 'emprestimos' ? 'page' : undefined}
            className={tela === 'emprestimos' ? undefined : 'botao-secundario'}
            onClick={() => navegar('emprestimos')}>Empréstimos e devoluções</button>
          {usuario.perfil === 'GERENTE' && <button type="button"
            aria-current={tela === 'movimentacoes' ? 'page' : undefined}
            className={tela === 'movimentacoes' ? undefined : 'botao-secundario'}
            onClick={() => navegar('movimentacoes')}>Movimentações</button>}
          {usuario.perfil === 'GERENTE' && <button type="button"
            aria-current={tela === 'usuarios' ? 'page' : undefined}
            className={tela === 'usuarios' ? undefined : 'botao-secundario'}
            onClick={() => navegar('usuarios')}>Usuários</button>}
          <button type="button" aria-current={tela === 'conta' ? 'page' : undefined}
            className={tela === 'conta' ? undefined : 'botao-secundario'}
            onClick={() => navegar('conta')}>Minha conta</button>
        </nav>
      </aside>
      <main ref={conteudo} className="conteudo" id="conteudo-principal" tabIndex={-1}>
        <header className="cabecalho">
          <div>
            <p className="identificacao">Estoque Prático</p>
            <h1>Olá, {usuario.nome}</h1>
            <p>Perfil: {usuario.perfil === 'GERENTE' ? 'Gerente' : 'Funcionário'}</p>
          </div>
          <button className="botao-secundario" type="button" onClick={fazerLogout}>Sair</button>
        </header>

        {erro && <p className="erro" role="alert">{erro}</p>}
        {mensagem && <p className="sucesso" role="status">{mensagem}</p>}

        {tela === 'dashboard' && <Dashboard key={usuario.id} perfil={usuario.perfil}
          aoNavegar={(destino, filtro) => navegar(destino, undefined, filtro)} />}
        {tela === 'estoque' && <Estoque key={`${usuario.id}-${filtroInicial}`} perfil={usuario.perfil}
          disponibilidadeInicial={filtroInicial === 'sem-estoque' ? filtroInicial : undefined}
          aoMovimentar={(tipo, itemId) => navegar(tipo === 'ENTRADA' ? 'entradas' : 'saidas', itemId)} />}
        {tela === 'entradas' && usuario.perfil === 'GERENTE' &&
          <MovimentacoesEstoque key={`${usuario.id}-entrada-${itemInicialId}`} tipo="ENTRADA"
            perfil={usuario.perfil} itemInicialId={itemInicialId} />}
        {tela === 'saidas' && <MovimentacoesEstoque key={`${usuario.id}-saida-${itemInicialId}`} tipo="SAIDA"
          perfil={usuario.perfil} itemInicialId={itemInicialId} />}
        {tela === 'emprestimos' && <Emprestimos key={`${usuario.id}-${filtroInicial}`} perfil={usuario.perfil}
          situacaoInicial={filtroInicial === 'aberto' ? filtroInicial : undefined} />}
        {tela === 'movimentacoes' && usuario.perfil === 'GERENTE' && <Movimentacoes key={usuario.id} />}
        {tela === 'conta' && <MinhaConta key={usuario.id} usuario={usuario} aoAlterarSenha={concluirAlteracaoSenha} />}
        {tela === 'usuarios' && usuario.perfil === 'GERENTE' && <Usuarios key={usuario.id}
          usuarioAtual={usuario} aoEditarConta={concluirEdicaoConta} />}
      </main>
    </div>
  )
}

export default App
