import { useEffect, useRef, useState, type FormEvent } from 'react'
import usePreenchimentoPendente from '../hooks/usePreenchimentoPendente'
import { confirmarDescarte } from '../services/protecaoPreenchimento'
import { atualizarUsuario, criarUsuario, definirUsuarioAtivo, listarUsuarios,
  type DadosUsuario, type NovoUsuario, type Usuario } from '../services/api'
import PainelOperacao from './PainelOperacao'

const formularioInicial: NovoUsuario = { nome: '', email: '', senha: '', perfil: 'FUNCIONARIO' }

export default function Usuarios({ usuarioAtual, aoEditarConta }: {
  usuarioAtual: Usuario
  aoEditarConta: (usuario: Usuario) => void
}) {
  const [usuarios, setUsuarios] = useState<Usuario[]>([])
  const [novoUsuario, setNovoUsuario] = useState<NovoUsuario>(formularioInicial)
  const [painel, setPainel] = useState<{ tipo: 'editar' | 'situacao'; usuario: Usuario } | null>(null)
  const [edicao, setEdicao] = useState<DadosUsuario>({ nome: '', email: '', perfil: 'FUNCIONARIO' })
  const [erro, setErro] = useState('')
  const [erroLista, setErroLista] = useState('')
  const [mensagem, setMensagem] = useState('')
  const [enviando, setEnviando] = useState(false)
  const [carregando, setCarregando] = useState(true)
  const [tentativa, setTentativa] = useState(0)
  const envioEmCurso = useRef(false)
  const botaoAnterior = useRef<HTMLButtonElement | null>(null)
  const avisoSucesso = useRef<HTMLParagraphElement>(null)
  const cadastroAlterado = Boolean(novoUsuario.nome.trim() || novoUsuario.email.trim() || novoUsuario.senha
    || novoUsuario.perfil !== formularioInicial.perfil)
  const edicaoAlterada = painel?.tipo === 'editar' && (edicao.nome.trim() !== painel.usuario.nome
    || edicao.email.trim() !== painel.usuario.email || edicao.perfil !== painel.usuario.perfil)
  const alterado = cadastroAlterado || edicaoAlterada
  usePreenchimentoPendente(alterado, enviando)

  useEffect(() => {
    let ativo = true
    listarUsuarios()
      .then(lista => { if (ativo) setUsuarios(lista) })
      .catch((falha: Error) => { if (ativo) setErroLista(falha instanceof TypeError
        ? 'Não foi possível conectar ao servidor.' : falha.message) })
      .finally(() => { if (ativo) setCarregando(false) })
    return () => { ativo = false }
  }, [tentativa])

  useEffect(() => { if (mensagem) avisoSucesso.current?.focus() }, [mensagem])

  async function atualizar() {
    if (!await confirmarDescarte(alterado, enviando)) return
    setNovoUsuario(formularioInicial)
    setPainel(null)
    setErro('')
    setMensagem('')
    setErroLista('')
    setCarregando(true)
    setTentativa(valor => valor + 1)
  }

  async function abrir(tipo: 'editar' | 'situacao', pessoa: Usuario, botao: HTMLButtonElement) {
    if (!await confirmarDescarte(alterado, enviando)) return
    setNovoUsuario(formularioInicial)
    botaoAnterior.current = botao
    setEdicao({ nome: pessoa.nome, email: pessoa.email, perfil: pessoa.perfil })
    setErro('')
    setMensagem('')
    setPainel({ tipo, usuario: pessoa })
  }

  async function fechar() {
    if (!await confirmarDescarte(alterado, enviando)) return
    setPainel(null)
    setErro('')
  }

  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (envioEmCurso.current) return
    envioEmCurso.current = true
    setEnviando(true)
    setErro('')
    setMensagem('')
    try {
      const salvo = painel?.tipo === 'editar' ? await atualizarUsuario(painel.usuario.id, edicao)
        : painel?.tipo === 'situacao' ? await definirUsuarioAtivo(painel.usuario.id, !painel.usuario.ativo)
          : await criarUsuario(novoUsuario)
      setUsuarios(lista => [...lista.filter(u => u.id !== salvo.id), salvo]
        .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR') || a.id - b.id))
      const resultado = !painel ? 'Usuário cadastrado com sucesso.' : painel.tipo === 'editar'
        ? 'Cadastro atualizado com sucesso.' : salvo.ativo ? 'Conta reativada com sucesso.' : 'Conta desativada com sucesso.'
      setNovoUsuario(formularioInicial)
      setPainel(null)
      setMensagem(resultado)
      aoEditarConta(salvo)
    } catch (falha) {
      setErro(falha instanceof TypeError
        ? 'Não foi possível confirmar a operação. Atualize a lista antes de tentar novamente.' : (falha as Error).message)
    } finally {
      envioEmCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <section className="cartao" aria-labelledby="titulo-usuarios">
      <div className="dashboard-cabecalho">
        <div><h2 id="titulo-usuarios">Usuários</h2><p>Administre os cadastros e o acesso da equipe.</p></div>
        <button type="button" className="botao-secundario" disabled={enviando || carregando} onClick={atualizar}>
          Atualizar usuários
        </button>
      </div>
      {carregando ? <p role="status">Carregando usuários...</p> : erroLista ? <div>
        <p className="erro" role="alert">{erroLista}</p><button type="button" onClick={atualizar}>Tentar novamente</button>
      </div> : <>
        {mensagem && <p ref={avisoSucesso} tabIndex={-1} className="sucesso" role="status">{mensagem}</p>}
        <p>Contas inativas permanecem no histórico e mantêm seu e-mail reservado. Reativar mantém o perfil da conta.</p>
        <ul className="lista-usuarios" aria-label="Contas da equipe">
          {usuarios.map(pessoa => <li key={pessoa.id}>
            <div className="dados-usuario"><strong>{pessoa.nome}</strong>{pessoa.id === usuarioAtual.id && ' (sua conta)'}
              <br />{pessoa.email}<br />{pessoa.perfil === 'GERENTE' ? 'Gerente' : 'Funcionário'} · <strong>{pessoa.ativo ? 'Ativa' : 'Inativa'}</strong>
            </div>
            <div className="acoes-usuario">
              <button type="button" className="botao-secundario" disabled={enviando}
                aria-label={`Editar ${pessoa.nome}, usuário ${pessoa.id}`}
                onClick={evento => abrir('editar', pessoa, evento.currentTarget)}>Editar</button>
              <button type="button" className="botao-secundario" disabled={enviando || pessoa.id === usuarioAtual.id}
                aria-label={`${pessoa.ativo ? 'Desativar' : 'Reativar'} ${pessoa.nome}, usuário ${pessoa.id}`}
                onClick={evento => abrir('situacao', pessoa, evento.currentTarget)}>{pessoa.ativo ? 'Desativar' : 'Reativar'}</button>
            </div>
          </li>)}
        </ul>
        <p>Você não pode desativar sua conta nem alterar seu próprio perfil. É necessário manter um gerente ativo.</p>
      </>}

      <h3>Cadastrar usuário</h3>
      {!painel && erro && <p className="erro" role="alert">{erro}</p>}
      <form onSubmit={salvar} aria-label="Cadastrar usuário">
        <label htmlFor="nome-novo">Nome</label>
        <input id="nome-novo" required maxLength={255} disabled={enviando} value={novoUsuario.nome}
          onChange={evento => setNovoUsuario({ ...novoUsuario, nome: evento.target.value })} />
        <label htmlFor="email-novo">E-mail</label>
        <input id="email-novo" type="email" required maxLength={255} disabled={enviando} value={novoUsuario.email}
          onChange={evento => setNovoUsuario({ ...novoUsuario, email: evento.target.value })} />
        <label htmlFor="senha-nova">Senha</label>
        <input id="senha-nova" type="password" autoComplete="new-password" required disabled={enviando}
          value={novoUsuario.senha} onChange={evento => setNovoUsuario({ ...novoUsuario, senha: evento.target.value })} />
        <label htmlFor="perfil-novo">Perfil</label>
        <select id="perfil-novo" disabled={enviando} value={novoUsuario.perfil}
          onChange={evento => setNovoUsuario({ ...novoUsuario, perfil: evento.target.value as NovoUsuario['perfil'] })}>
          <option value="FUNCIONARIO">Funcionário</option><option value="GERENTE">Gerente</option>
        </select>
        <button type="submit" disabled={enviando}>{enviando ? 'Salvando...' : 'Cadastrar'}</button>
      </form>

      {painel && <PainelOperacao titulo={`${painel.tipo === 'editar' ? 'Editar' : painel.usuario.ativo ? 'Desativar' : 'Reativar'} ${painel.usuario.nome}`}
        enviando={enviando} aoFechar={fechar} retornarFoco={botaoAnterior.current}>
        <form onSubmit={salvar} aria-label={painel.tipo === 'editar' ? 'Editar usuário' : 'Alterar situação da conta'}>
          {painel.tipo === 'editar' ? <>
            <label htmlFor="nome-edicao-usuario">Nome</label>
            <input id="nome-edicao-usuario" required maxLength={255} disabled={enviando} value={edicao.nome}
              onChange={evento => setEdicao({ ...edicao, nome: evento.target.value })} />
            <label htmlFor="email-edicao-usuario">E-mail</label>
            <input id="email-edicao-usuario" type="email" required maxLength={255} disabled={enviando} value={edicao.email}
              onChange={evento => setEdicao({ ...edicao, email: evento.target.value })} />
            <label htmlFor="perfil-edicao-usuario">Perfil</label>
            <select id="perfil-edicao-usuario" disabled={enviando || painel.usuario.id === usuarioAtual.id} value={edicao.perfil}
              onChange={evento => setEdicao({ ...edicao, perfil: evento.target.value as DadosUsuario['perfil'] })}>
              <option value="FUNCIONARIO">Funcionário</option><option value="GERENTE">Gerente</option>
            </select>
            <p>Alterar e-mail ou perfil invalida as sessões anteriores. Alterar somente o nome mantém o acesso.</p>
            {painel.usuario.id === usuarioAtual.id && <p>Ao alterar seu e-mail, você sairá e precisará entrar com o novo endereço.</p>}
          </> : <>
            <p><strong>{painel.usuario.email}</strong> · Perfil: {painel.usuario.perfil === 'GERENTE' ? 'Gerente' : 'Funcionário'}.</p>
            <p>{painel.usuario.ativo
              ? 'Desativar impede novos logins e invalida as sessões anteriores. O histórico e os empréstimos são preservados; um gerente pode registrar as devoluções pendentes.'
              : 'Reativar permite novos logins com o perfil acima e a senha atual da conta. Sessões antigas não serão recuperadas.'}</p>
          </>}
          {erro && <p className="erro" role="alert">{erro}</p>}
          <div className="acoes-formulario">
            <button type="button" className="botao-secundario" disabled={enviando} onClick={fechar}>Cancelar</button>
            <button type="submit" disabled={enviando || (painel.tipo === 'editar' && !edicaoAlterada)}>
              {enviando ? 'Salvando...' : painel.tipo === 'editar' ? 'Salvar alterações' : painel.usuario.ativo ? 'Desativar conta' : 'Reativar conta'}
            </button>
          </div>
        </form>
      </PainelOperacao>}
    </section>
  )
}
