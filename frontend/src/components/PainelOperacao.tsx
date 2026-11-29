import { useEffect, useId, useRef, type ReactNode } from 'react'

// O dialog nativo mantém o foco no painel e torna o conteúdo de fundo inativo.
export default function PainelOperacao({ titulo, enviando, aoFechar, retornarFoco, children }: {
  titulo: string
  enviando: boolean
  aoFechar: () => void
  retornarFoco: HTMLButtonElement | null
  children: ReactNode
}) {
  const painel = useRef<HTMLDialogElement>(null)
  const tituloId = useId()

  useEffect(() => {
    const dialog = painel.current
    dialog?.showModal()
    dialog?.querySelector('input')?.focus()
    return () => {
      dialog?.close()
      // Aguarda o React remover o painel antes de focar o botão da lista.
      queueMicrotask(() => { if (retornarFoco?.isConnected) retornarFoco.focus() })
    }
  }, [retornarFoco])

  return (
    <dialog ref={painel} className="painel-operacao" aria-labelledby={tituloId}
      onCancel={(evento) => {
        evento.preventDefault()
        if (!enviando) aoFechar()
      }}>
      <div className="painel-cabecalho">
        <h3 id={tituloId}>{titulo}</h3>
        <button type="button" className="botao-secundario" disabled={enviando} onClick={aoFechar}>Fechar</button>
      </div>
      {children}
    </dialog>
  )
}
