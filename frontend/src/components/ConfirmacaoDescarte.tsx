import { useEffect, useId, useRef, useState } from 'react'
import { configurarAviso } from '../services/protecaoPreenchimento'

export default function ConfirmacaoDescarte() {
  const [aviso, setAviso] = useState<{ enviando: boolean } | null>(null)
  const painel = useRef<HTMLDialogElement>(null)
  const continuar = useRef<HTMLButtonElement>(null)
  const resolver = useRef<((resposta: boolean) => void) | null>(null)
  const focoAnterior = useRef<HTMLElement | null>(null)
  const tituloId = useId()

  useEffect(() => {
    const parar = configurarAviso(enviando => {
      if (resolver.current) return Promise.resolve(false)
      focoAnterior.current = document.activeElement instanceof HTMLElement ? document.activeElement : null
      return new Promise<boolean>(resolve => {
        resolver.current = resolve
        setAviso({ enviando })
      })
    })
    return () => { parar(); resolver.current?.(false); resolver.current = null }
  }, [])

  useEffect(() => {
    if (!aviso) return
    painel.current?.showModal()
    continuar.current?.focus()
  }, [aviso])

  function responder(descartar: boolean) {
    painel.current?.close()
    setAviso(null)
    const concluir = resolver.current
    resolver.current = null
    concluir?.(descartar)
    const anterior = focoAnterior.current
    requestAnimationFrame(() => { if (anterior?.isConnected) anterior.focus() })
  }

  if (!aviso) return null
  return (
    <dialog ref={painel} className="painel-operacao" aria-labelledby={tituloId}
      onCancel={evento => { evento.preventDefault(); responder(false) }}>
      <h3 id={tituloId}>{aviso.enviando ? 'Envio em andamento' : 'Descartar preenchimento?'}</h3>
      <p>{aviso.enviando ? 'Aguarde a conclusão do envio antes de sair ou descartar o preenchimento.'
        : 'Há alterações não salvas. Você pode continuar editando ou descartar o que preencheu.'}</p>
      <div className="acoes-formulario">
        <button ref={continuar} type="button" className="botao-secundario" onClick={() => responder(false)}>
          {aviso.enviando ? 'Continuar aguardando' : 'Continuar editando'}
        </button>
        {!aviso.enviando && <button type="button" onClick={() => responder(true)}>Descartar preenchimento</button>}
      </div>
    </dialog>
  )
}
