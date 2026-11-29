import { useEffect, useRef } from 'react'
import { registrarPreenchimento, removerPreenchimento } from '../services/protecaoPreenchimento'

export default function usePreenchimentoPendente(alterado: boolean, enviando: boolean) {
  const id = useRef(Symbol('formulario'))
  useEffect(() => {
    const formularioId = id.current
    registrarPreenchimento(formularioId, alterado, enviando)
    return () => removerPreenchimento(formularioId)
  }, [alterado, enviando])
}
