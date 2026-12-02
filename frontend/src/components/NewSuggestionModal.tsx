import { useEffect, useRef, useState, type FormEvent } from 'react'
import { api, ApiError } from '../api'
import { rotuloOrigem } from '../format'
import type { GameSearchItem, Suggestion } from '../types'
import { useGameSearch } from '../useGameSearch'
import { Capa } from './Capa'
import { IconeBusca, IconeX } from './Icons'
import { Modal } from './Modal'
import { useToast } from './Toast'

interface Props {
  aberto: boolean
  jogoInicial: GameSearchItem | null
  /** Jogos que já têm sugestão em votação: a regra que o catálogo já aplica, aqui também. */
  jogosEmVotacao?: Set<number>
  onFechar: () => void
  onCriada: (sugestao: Suggestion) => void
}

const PRAZOS = [1, 3, 7, 14, 30]
const COPIA_MIN = 1
const COPIA_MAX = 99
const PRAZO_MIN = 1
const PRAZO_MAX = 30

/** type="number" deixa o campo vazio (ou "e") chegar como NaN: normaliza para inteiro. */
function inteiro(texto: string): number {
  const numero = Number.parseInt(texto, 10)
  return Number.isFinite(numero) ? numero : 0
}

export function NewSuggestionModal({ aberto, jogoInicial, jogosEmVotacao, onFechar, onCriada }: Props) {
  const toast = useToast()
  const [termo, setTermo] = useState('')
  const [selecionado, setSelecionado] = useState<GameSearchItem | null>(null)
  const [copies, setCopies] = useState(1)
  const [votingDays, setVotingDays] = useState(7)
  const [enviando, setEnviando] = useState(false)
  const [erros, setErros] = useState<Record<string, string>>({})
  const estavaAberto = useRef(false)

  const { resultados, buscando, erro: erroBusca } = useGameSearch(termo)

  // Só reinicia o formulário quando o modal abre — não a cada mudança de props.
  useEffect(() => {
    if (aberto && !estavaAberto.current) {
      setTermo('')
      setSelecionado(jogoInicial)
      setCopies(1)
      setVotingDays(7)
      setErros({})
    }
    estavaAberto.current = aberto
  }, [aberto, jogoInicial])

  // Os valores inválidos são barrados antes de sair da tela (e o botão desliga junto),
  // em vez de esperar o servidor responder 400.
  const copiesValido = copies >= COPIA_MIN && copies <= COPIA_MAX
  const prazoValido = votingDays >= PRAZO_MIN && votingDays <= PRAZO_MAX
  const erroCopies = erros.copies ?? (copiesValido ? null : `O número de cópias deve ser de ${COPIA_MIN} a ${COPIA_MAX}.`)
  const erroPrazo = erros.votingDays ?? (prazoValido ? null : `O prazo deve ser de ${PRAZO_MIN} a ${PRAZO_MAX} dias.`)

  function limparErro(campo: string) {
    setErros((atuais) => {
      if (!(campo in atuais)) return atuais
      const proximos = { ...atuais }
      delete proximos[campo]
      return proximos
    })
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()

    if (!selecionado) {
      setErros({ jogo: 'Escolha um jogo pela busca.' })
      return
    }
    if (!copiesValido || !prazoValido) {
      return // o botão já fica desligado nesses casos; aqui é só a rede de segurança
    }

    setEnviando(true)
    setErros({})
    try {
      const criada = await api.criarSugestao({ gameId: selecionado.gameId, copies, votingDays })
      toast.sucesso(`Sugestão de "${criada.gameName}" criada.`)
      onCriada(criada)
    } catch (falha) {
      if (falha instanceof ApiError) {
        if (falha.fields) {
          setErros(falha.fields)
        } else {
          setErros({ geral: falha.message })
        }
      } else {
        setErros({ geral: 'Não foi possível criar a sugestão.' })
      }
    } finally {
      setEnviando(false)
    }
  }

  return (
    <Modal aberto={aberto} titulo="Nova sugestão" onFechar={onFechar} largura={560}>
      {!selecionado ? (
        <div className="form">
          <div className="busca">
            <IconeBusca size={18} />
            <input
              value={termo}
              onChange={(evento) => setTermo(evento.target.value)}
              placeholder="Buscar jogo pelo nome (ex.: Elden Ring)"
              aria-label="Buscar jogo"
              autoFocus
            />
            {buscando && <span className="spinner spinner--pequeno" role="status" aria-label="Buscando" />}
          </div>

          <p className="muted dica">
            Digite o nome e escolha o jogo. Ele já fica salvo no catálogo para as próximas buscas.
          </p>

          {erroBusca && (
            <div className="alerta alerta--erro" role="alert">
              {erroBusca}
            </div>
          )}
          {erros.jogo && (
            <div className="alerta alerta--erro" role="alert">
              {erros.jogo}
            </div>
          )}

          {resultados.length > 0 && (
            <ul className="resultados">
              {resultados.map((item) => {
                const jaEmVotacao = jogosEmVotacao?.has(item.gameId) ?? false
                return (
                  <li key={item.steamAppId} className="resultado">
                    <Capa className="resultado__capa" src={item.imageUrl} alt={`Capa de ${item.name}`} nome={item.name} />
                    <div className="resultado__info">
                      <span className="resultado__nome">{item.name}</span>
                      <span className="resultado__preco">
                        {jaEmVotacao ? 'Já tem uma sugestão em votação' : rotuloOrigem(item)}
                      </span>
                    </div>
                    <button
                      type="button"
                      className="botao botao--primario botao--pequeno"
                      onClick={() => {
                        setSelecionado(item)
                        limparErro('jogo')
                      }}
                      disabled={jaEmVotacao}
                      title={jaEmVotacao ? 'Este jogo já tem uma sugestão em votação' : undefined}
                    >
                      {jaEmVotacao ? 'Em votação' : 'Escolher'}
                    </button>
                  </li>
                )
              })}
            </ul>
          )}

          {termo.trim().length > 0 && termo.trim().length < 2 && (
            <p className="muted dica">Digite pelo menos 2 letras.</p>
          )}

          {!buscando && termo.trim().length >= 2 && resultados.length === 0 && !erroBusca && (
            <p className="muted dica">Nenhum jogo encontrado com esse nome.</p>
          )}
        </div>
      ) : (
        <form className="form" onSubmit={enviar}>
          <div className="previa">
            <Capa src={selecionado.imageUrl} alt={`Capa de ${selecionado.name}`} nome={selecionado.name} />
            <div>
              <strong>{selecionado.name}</strong>
              <span className="muted">{rotuloOrigem(selecionado)}</span>
            </div>
            <button
              type="button"
              className="botao botao--fantasma botao--pequeno previa__trocar"
              onClick={() => setSelecionado(null)}
            >
              <IconeX size={14} />
              Trocar
            </button>
          </div>

          <label className="campo">
            <span>Quantas cópias?</span>
            <input
              type="number"
              min={COPIA_MIN}
              max={COPIA_MAX}
              value={copies}
              aria-invalid={erroCopies !== null}
              onChange={(evento) => {
                setCopies(inteiro(evento.target.value))
                limparErro('copies')
              }}
            />
            {erroCopies && <small className="erro-campo">{erroCopies}</small>}
          </label>

          <div className="campo">
            <span>Prazo da votação</span>
            <div className="chips-linha">
              {PRAZOS.map((dias) => (
                <button
                  key={dias}
                  type="button"
                  className={`chip ${votingDays === dias ? 'chip--ativo' : ''}`}
                  onClick={() => {
                    setVotingDays(dias)
                    limparErro('votingDays')
                  }}
                >
                  {dias} {dias === 1 ? 'dia' : 'dias'}
                </button>
              ))}
            </div>
            <input
              type="number"
              min={PRAZO_MIN}
              max={PRAZO_MAX}
              value={votingDays}
              aria-label="Prazo em dias"
              aria-invalid={erroPrazo !== null}
              onChange={(evento) => {
                setVotingDays(inteiro(evento.target.value))
                limparErro('votingDays')
              }}
            />
            {erroPrazo && <small className="erro-campo">{erroPrazo}</small>}
          </div>

          {erros.geral && (
            <div className="alerta alerta--erro" role="alert">
              {erros.geral}
            </div>
          )}

          <div className="form__acoes">
            <button type="button" className="botao botao--fantasma" onClick={onFechar} disabled={enviando}>
              Cancelar
            </button>
            <button
              type="submit"
              className="botao botao--primario"
              disabled={enviando || !copiesValido || !prazoValido}
            >
              {enviando ? 'Criando…' : 'Criar sugestão'}
            </button>
          </div>
        </form>
      )}
    </Modal>
  )
}
