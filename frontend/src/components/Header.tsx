import { useState } from 'react'
import { ApiError } from '../api'
import { useAuth } from '../auth'
import { Avatar } from './Avatar'
import { IconeSair } from './Icons'
import { useToast } from './Toast'

export type Aba = 'sugestoes' | 'catalogo' | 'familia' | 'convites'

interface Props {
  aba: Aba
  onMudarAba: (aba: Aba) => void
  temFamilia: boolean
  convitesPendentes: number
}

export function Header({ aba, onMudarAba, temFamilia, convitesPendentes }: Props) {
  const { usuario, sair } = useAuth()
  const toast = useToast()
  const [saindo, setSaindo] = useState(false)

  async function sairDaConta() {
    setSaindo(true)
    try {
      await sair()
    } catch (falha) {
      // Antes isso estourava como promise sem tratamento: o clique em "Sair" não fazia nada.
      toast.erro(falha instanceof ApiError ? falha.message : 'Não foi possível sair. Tente de novo.')
    } finally {
      setSaindo(false)
    }
  }

  return (
    <header className="topo">
      <div className="topo__interno">
        <div className="topo__marca">
          <span className="logo" aria-hidden="true">
            <svg
              viewBox="0 0 24 24"
              width="22"
              height="22"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M7.5 8h9a4 4 0 0 1 3.9 3.1l.8 4A3 3 0 0 1 18.7 19l-1.5-2.2H6.8L5.3 19a3 3 0 0 1-3.5-3.9l.8-4A4 4 0 0 1 7.5 8Z" />
              <path d="M9.4 11.6v2.2M8.3 12.7h2.2M14.6 12.1h.01M16.2 13.8h.01" />
            </svg>
          </span>
          <span className="topo__titulo">
            Game House <strong>Family</strong>
          </span>
        </div>

        <nav className="abas" aria-label="Seções">
          {temFamilia && (
            <>
              <button
                type="button"
                className={`aba ${aba === 'sugestoes' ? 'aba--ativa' : ''}`}
                onClick={() => onMudarAba('sugestoes')}
                aria-current={aba === 'sugestoes' ? 'page' : undefined}
              >
                Sugestões
              </button>
              <button
                type="button"
                className={`aba ${aba === 'catalogo' ? 'aba--ativa' : ''}`}
                onClick={() => onMudarAba('catalogo')}
                aria-current={aba === 'catalogo' ? 'page' : undefined}
              >
                Catálogo
              </button>
            </>
          )}

          <button
            type="button"
            className={`aba ${aba === 'familia' ? 'aba--ativa' : ''}`}
            onClick={() => onMudarAba('familia')}
            aria-current={aba === 'familia' ? 'page' : undefined}
          >
            Família
          </button>

          <button
            type="button"
            className={`aba ${aba === 'convites' ? 'aba--ativa' : ''}`}
            onClick={() => onMudarAba('convites')}
            aria-current={aba === 'convites' ? 'page' : undefined}
          >
            Convites
            {convitesPendentes > 0 && (
              <span className="aba__contador" aria-label={`${convitesPendentes} convite(s) pendente(s)`}>
                {convitesPendentes}
              </span>
            )}
          </button>
        </nav>

        {usuario && (
          <div className="topo__usuario">
            <button
              type="button"
              className="topo__perfil"
              onClick={() => onMudarAba('familia')}
              title="Ver perfil e família"
            >
              <Avatar nome={usuario.displayName} url={usuario.avatarUrl} tamanho={30} />
              <span className="topo__nome">{usuario.displayName}</span>
            </button>
            <button
              type="button"
              className="botao botao--icone"
              onClick={sairDaConta}
              disabled={saindo}
              aria-busy={saindo}
              aria-label="Sair"
              title={saindo ? 'Saindo…' : 'Sair'}
            >
              <IconeSair />
            </button>
          </div>
        )}
      </div>
    </header>
  )
}
