export type Perfil = 'GERENTE' | 'FUNCIONARIO'

export interface Usuario {
  id: number
  nome: string
  email: string
  perfil: Perfil
  ativo: boolean
}

export interface DadosUsuario {
  nome: string
  email: string
  perfil: Perfil
}

export interface NovoUsuario {
  nome: string
  email: string
  senha: string
  perfil: Perfil
}

export interface Item {
  id: number
  nome: string
  categoria: string
  quantidadeDisponivel: number
  retornavel: boolean
  arquivado: boolean
}

export type SituacaoItens = 'ativos' | 'arquivados' | 'todos'

export interface DadosItem {
  nome: string
  categoria: string
  retornavel: boolean
}

export interface AlteracaoSenha {
  senhaAtual: string
  novaSenha: string
  confirmacaoSenha: string
}

export type TipoMovimentacao = 'ENTRADA' | 'SAIDA' | 'DEVOLUCAO'

export interface Movimentacao {
  id: number
  itemId: number
  itemNome: string
  tipo: TipoMovimentacao
  quantidade: number
  data: string
  responsavelNome: string
  responsavelId: number
  emprestimoId: number | null
  saidaOrigemId: number | null
}

export interface ResultadoMovimentacao {
  item: Item
  movimentacao: Movimentacao
}

export interface Emprestimo {
  id: number
  itemId: number
  itemNome: string
  responsavelNome: string
  responsavelId: number
  dataRetirada: string
  quantidadeRetirada: number
  quantidadeDevolvida: number
  quantidadePendente: number
  aberto: boolean
}

interface ResultadoDevolucao extends ResultadoMovimentacao {
  emprestimo: Emprestimo
}

export interface ResumoDashboard {
  dataReferencia: string
  fusoHorario: string
  atualizadoEm: string
  totalItens: number
  itensSemEstoque: number
  entradasHoje: number | null
  saidasHoje: number
  movimentacoesRecentes: Movimentacao[]
  emprestimosAbertos: number
  unidadesPendentes: number
}

// Cada sessão usa uma geração para descartar respostas de consultas anteriores.
let geracaoSessao = 0
let aoExpirar: (() => void) | undefined

export function observarSessaoExpirada(acao: () => void): () => void {
  aoExpirar = acao
  return () => { aoExpirar = undefined }
}

export function limparSessao(): void {
  geracaoSessao++
}

async function consultarProtegido(url: string, opcoes?: RequestInit): Promise<Response> {
  const geracao = geracaoSessao
  const resposta = await fetch(url, opcoes)
  if (geracao !== geracaoSessao) throw new Error('A sessão anterior foi encerrada.')
  if (resposta.status === 401) {
    limparSessao()
    aoExpirar?.()
    throw new Error('Sua sessão expirou. Entre novamente. Confira o histórico antes de repetir uma operação.')
  }
  return resposta
}

export async function consultarDashboard(): Promise<ResumoDashboard> {
  const resposta = await consultarProtegido('/api/dashboard')
  if (resposta.status === 403) throw new Error('Você não tem permissão para consultar o Dashboard.')
  if (!resposta.ok) throw new Error('Não foi possível consultar o Dashboard. Tente novamente.')
  return resposta.json()
}

interface CsrfToken {
  headerName: string
  token: string
}

async function tokenCsrf(): Promise<CsrfToken> {
  const geracao = geracaoSessao
  const resposta = await consultarProtegido('/api/auth/csrf')
  if (geracao !== geracaoSessao) throw new Error('A sessão anterior foi encerrada.')
  if (!resposta.ok) {
    throw new Error('Não foi possível iniciar a conexão com o backend.')
  }
  return resposta.json()
}

export async function usuarioAtual(): Promise<Usuario | null> {
  const resposta = await fetch('/api/auth/me')
  if (resposta.status === 401) return null
  if (!resposta.ok) throw new Error('Não foi possível consultar a sessão.')
  return resposta.json()
}

export async function entrar(email: string, senha: string): Promise<Usuario> {
  const csrf = await tokenCsrf()
  const resposta = await fetch('/api/auth/login', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      [csrf.headerName]: csrf.token,
    },
    body: new URLSearchParams({ email, password: senha }),
  })

  if (resposta.status === 401) throw new Error('E-mail ou senha inválidos.')
  if (!resposta.ok) throw new Error('Não foi possível entrar no sistema.')

  const usuario = await usuarioAtual()
  if (!usuario) throw new Error('A sessão não foi criada.')
  return usuario
}

export async function sair(): Promise<void> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido('/api/auth/logout', {
    method: 'POST',
    headers: { [csrf.headerName]: csrf.token },
  })
  if (!resposta.ok) throw new Error('Não foi possível encerrar a sessão.')
}

export async function alterarSenha(dados: AlteracaoSenha): Promise<void> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido('/api/auth/senha', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      [csrf.headerName]: csrf.token,
    },
    body: JSON.stringify(dados),
  })

  if (resposta.status === 403) throw new Error('Não foi possível validar a sessão. Atualize a página e tente novamente.')
  if (resposta.status === 400) {
    const erro = await resposta.json().catch(() => null)
    throw new Error(typeof erro?.detail === 'string' ? erro.detail : 'Preencha a senha atual, a nova senha e a confirmação.')
  }
  if (!resposta.ok) throw new Error('Não foi possível alterar a senha. Tente novamente.')
}

export async function listarUsuarios(): Promise<Usuario[]> {
  const resposta = await consultarProtegido('/api/usuarios')
  if (resposta.status === 403) throw new Error('Você não tem permissão para consultar os usuários.')
  if (!resposta.ok) throw new Error('Não foi possível consultar os usuários.')
  return resposta.json()
}

export async function criarUsuario(dados: NovoUsuario): Promise<Usuario> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido('/api/usuarios', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      [csrf.headerName]: csrf.token,
    },
    body: JSON.stringify(dados),
  })

  if (resposta.status === 409) throw new Error('Este e-mail já está cadastrado.')
  if (resposta.status === 400) throw new Error('Confira os dados informados.')
  if (resposta.status === 403) throw new Error('Seu perfil não pode cadastrar usuários.')
  if (!resposta.ok) throw new Error('Não foi possível cadastrar o usuário.')
  return resposta.json()
}

async function gravarAlteracaoUsuario(caminho: string, dados: DadosUsuario | { ativo: boolean }): Promise<Usuario> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido(caminho, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify(dados),
  })
  if (resposta.status === 403) throw new Error('A administração exige um gerente ativo.')
  if (resposta.status === 404) throw new Error('Usuário não encontrado. Atualize a lista.')
  if (resposta.status === 400) throw new Error('Confira o nome, o e-mail e o perfil informados.')
  if (!resposta.ok) {
    const erro = await resposta.json().catch(() => null)
    throw new Error(resposta.status === 409 && typeof erro?.detail === 'string' ? erro.detail
      : 'Não foi possível confirmar a alteração. Atualize a lista antes de tentar novamente.')
  }
  return resposta.json()
}

export function atualizarUsuario(id: number, dados: DadosUsuario): Promise<Usuario> {
  return gravarAlteracaoUsuario(`/api/usuarios/${id}`, dados)
}

export function definirUsuarioAtivo(id: number, ativo: boolean): Promise<Usuario> {
  return gravarAlteracaoUsuario(`/api/usuarios/${id}/situacao`, { ativo })
}

async function conferirRespostaItens(resposta: Response): Promise<void> {
  if (resposta.status === 403) throw new Error('Você não tem permissão para esta operação.')
  if (resposta.status === 400) throw new Error('Confira o nome e a categoria do item.')
  if (resposta.status === 404) throw new Error('Item não encontrado. Atualize a página para consultar o estoque.')
  if (resposta.status === 409) {
    const erro = await resposta.json().catch(() => null)
    throw new Error(typeof erro?.detail === 'string' ? erro.detail : 'O item não permite esta operação. Atualize o estoque.')
  }
  if (!resposta.ok) throw new Error('Não foi possível acessar o estoque. Tente novamente.')
}

export async function listarItens(situacao: SituacaoItens = 'ativos'): Promise<Item[]> {
  const resposta = await consultarProtegido(`/api/itens${situacao === 'ativos' ? '' : `?situacao=${situacao}`}`)
  await conferirRespostaItens(resposta)
  return resposta.json()
}

export async function salvarItem(dados: DadosItem, id?: number): Promise<Item> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido(id === undefined ? '/api/itens' : `/api/itens/${id}`, {
    method: id === undefined ? 'POST' : 'PUT',
    headers: {
      'Content-Type': 'application/json',
      [csrf.headerName]: csrf.token,
    },
    body: JSON.stringify(dados),
  })
  await conferirRespostaItens(resposta)
  return resposta.json()
}

export async function definirItemArquivado(id: number, arquivado: boolean): Promise<Item> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido(`/api/itens/${id}/arquivamento`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify({ arquivado }),
  })
  await conferirRespostaItens(resposta)
  return resposta.json()
}

async function conferirRespostaMovimentacoes(resposta: Response, mensagemPadrao: string): Promise<void> {
  if (resposta.status === 403) throw new Error('Você não tem permissão para esta operação.')
  if (resposta.status === 404) throw new Error('Item não encontrado. Atualize a página para consultar os itens.')
  if (resposta.status === 400 || resposta.status === 409) {
    const erro = await resposta.json().catch(() => null)
    throw new Error(typeof erro?.detail === 'string' ? erro.detail : 'Selecione um item e informe uma quantidade inteira maior que zero.')
  }
  if (!resposta.ok) throw new Error(mensagemPadrao)
}

export async function listarMovimentacoes(): Promise<Movimentacao[]> {
  const resposta = await consultarProtegido('/api/movimentacoes')
  await conferirRespostaMovimentacoes(resposta, 'Não foi possível consultar o histórico de movimentações.')
  return resposta.json()
}

export async function registrarEntrada(itemId: number, quantidade: number): Promise<ResultadoMovimentacao> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido('/api/movimentacoes/entrada', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify({ itemId, quantidade }),
  })
  await conferirRespostaMovimentacoes(resposta,
    'Não foi possível confirmar a entrada. Confira o estoque e o histórico antes de tentar novamente.')
  return resposta.json()
}

export async function listarSaidas(): Promise<Movimentacao[]> {
  const resposta = await consultarProtegido('/api/movimentacoes/saidas')
  await conferirRespostaMovimentacoes(resposta, 'Não foi possível consultar o histórico de saídas.')
  return resposta.json()
}

export async function registrarSaida(itemId: number, quantidade: number): Promise<ResultadoMovimentacao> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido('/api/movimentacoes/saida', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify({ itemId, quantidade }),
  })
  await conferirRespostaMovimentacoes(resposta,
    'Não foi possível confirmar a saída. Confira o estoque e o histórico antes de tentar novamente.')
  return resposta.json()
}

export async function listarEmprestimos(): Promise<Emprestimo[]> {
  const resposta = await consultarProtegido('/api/emprestimos')
  await conferirRespostaMovimentacoes(resposta, 'Não foi possível consultar os empréstimos.')
  return resposta.json()
}

export async function devolverEmprestimo(id: number, quantidade: number): Promise<ResultadoDevolucao> {
  const csrf = await tokenCsrf()
  const resposta = await consultarProtegido(`/api/emprestimos/${id}/devolucoes`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
    body: JSON.stringify({ quantidade }),
  })
  if (resposta.status === 404) throw new Error('Empréstimo não encontrado. Atualize a lista e tente novamente.')
  await conferirRespostaMovimentacoes(resposta,
    'Não foi possível confirmar a devolução. Atualize a lista antes de tentar novamente.')
  return resposta.json()
}
