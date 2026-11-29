import { useState, type FormEvent } from 'react'
import usePreenchimentoPendente from '../hooks/usePreenchimentoPendente'
import { alterarSenha, type AlteracaoSenha, type Usuario } from '../services/api'

const formularioInicial: AlteracaoSenha = { senhaAtual: '', novaSenha: '', confirmacaoSenha: '' }

function MinhaConta({ usuario, aoAlterarSenha }: { usuario: Usuario; aoAlterarSenha: () => void }) {
  const [dados, setDados] = useState<AlteracaoSenha>(formularioInicial)
  const [enviando, setEnviando] = useState(false)
  const [erro, setErro] = useState('')
  usePreenchimentoPendente(Boolean(dados.senhaAtual || dados.novaSenha || dados.confirmacaoSenha), enviando)

  async function enviar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    setErro('')
    if (!dados.senhaAtual.trim() || !dados.novaSenha.trim() || !dados.confirmacaoSenha.trim()) {
      setErro('Preencha a senha atual, a nova senha e a confirmação.')
      return
    }
    if (dados.novaSenha !== dados.confirmacaoSenha) {
      setErro('A confirmação não corresponde à nova senha.')
      return
    }
    setEnviando(true)
    try {
      await alterarSenha(dados)
      setDados(formularioInicial)
      aoAlterarSenha()
    } catch (falha) {
      setErro(falha instanceof TypeError
        ? 'Não foi possível conectar ao servidor. Confira a conexão e tente novamente.'
        : (falha as Error).message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <section className="cartao" aria-labelledby="titulo-minha-conta">
      <h2 id="titulo-minha-conta">Minha conta</h2>
      <p><strong>{usuario.nome}</strong><br />{usuario.email}</p>
      <h3>Alterar senha</h3>
      <p>Informe sua senha atual e escolha a nova senha. Depois de salvar, você precisará entrar novamente.</p>
      <form onSubmit={enviar}>
        <label htmlFor="senha-atual">Senha atual</label>
        <input id="senha-atual" type="password" autoComplete="current-password" required
          disabled={enviando} value={dados.senhaAtual}
          onChange={(evento) => setDados({ ...dados, senhaAtual: evento.target.value })} />
        <label htmlFor="nova-senha">Nova senha</label>
        <input id="nova-senha" type="password" autoComplete="new-password" required maxLength={72}
          disabled={enviando} value={dados.novaSenha}
          onChange={(evento) => setDados({ ...dados, novaSenha: evento.target.value })} />
        <label htmlFor="confirmacao-senha">Confirmar nova senha</label>
        <input id="confirmacao-senha" type="password" autoComplete="new-password" required maxLength={72}
          disabled={enviando} value={dados.confirmacaoSenha}
          onChange={(evento) => setDados({ ...dados, confirmacaoSenha: evento.target.value })} />
        {erro && <p className="erro" role="alert">{erro}</p>}
        <button type="submit" disabled={enviando}>{enviando ? 'Salvando...' : 'Salvar nova senha'}</button>
      </form>
    </section>
  )
}

export default MinhaConta
