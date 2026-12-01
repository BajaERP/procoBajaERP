import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowUpRight, BellRing, ChevronDown, RotateCcw } from 'lucide-react'
import { useAuth } from '../../../../contexts/AuthContext'
import { DEMO_MODE } from '../../../../services/demoMode'
import {
	DEMO_INDICACOES_CHANGED,
	indicacoesService,
	registrarAtorIndicacoes,
} from '../../../../services/atividades/indicacoes'
import { formatarData } from '../../../../services/atividades/datas'
import {
	ROTULOS_TIPO_INDICACAO,
	TIPOS_INDICACAO,
	type GravidadeIndicacao,
	type Indicacao,
	type OpcoesIndicacoes,
	type TipoIndicacao,
} from '../../../../services/atividades/tipos'
import { IndicacaoBadge } from './IndicacaoBadge'

type EstadoPainel =
	| { status: 'loading' }
	| { status: 'ready' }
	| { status: 'error'; message: string }

interface GrupoIndicacoes {
	gravidade: GravidadeIndicacao
	indicacoes: Indicacao[]
}

const ROTULOS_GRAVIDADE: Record<GravidadeIndicacao, string> = {
	atraso: 'Atraso',
	atencao: 'Atenção',
	informativa: 'Informativa',
}

const CONTROLE =
	'min-h-11 w-full rounded-md border border-hairline bg-canvas px-3 text-sm text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red dark:[color-scheme:dark]'

const BOTAO_SECUNDARIO =
	'inline-flex min-h-11 items-center justify-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red'

function mensagemErro(error: unknown): string {
	return error instanceof Error
		? error.message
		: 'Não foi possível carregar as indicações.'
}

function agruparPorGravidade(indicacoes: Indicacao[]): GrupoIndicacoes[] {
	const grupos: GrupoIndicacoes[] = []
	for (const indicacao of indicacoes) {
		const ultimo = grupos[grupos.length - 1]
		if (ultimo && ultimo.gravidade === indicacao.gravidade) {
			ultimo.indicacoes.push(indicacao)
		} else {
			grupos.push({
				gravidade: indicacao.gravidade,
				indicacoes: [indicacao],
			})
		}
	}
	return grupos
}

/**
 * A indicação é resolvida no contexto em que o assunto aparece: a Sprint em
 * Sprints, a Atividade no Quadro quando está alocada ou no Backlog quando não
 * tem alocação vigente.
 */
function destinoDaIndicacao(
	indicacao: Indicacao,
): { to: string; rotulo: string } | null {
	if (indicacao.contexto === 'sprint' || indicacao.tipo === 'data-final')
		return { to: '/app/atividades/sprints', rotulo: 'Ver sprint' }
	if (indicacao.atividadeId)
		return {
			to: indicacao.sprintId
				? '/app/atividades/quadro'
				: '/app/atividades/backlog',
			rotulo: 'Ver atividade',
		}
	return null
}

export function IndicacoesPainel() {
	const { user, dataRevision } = useAuth()
	const [aberto, setAberto] = useState(false)
	const [tipo, setTipo] = useState<TipoIndicacao | ''>('')
	const [opcoes, setOpcoes] = useState<OpcoesIndicacoes | null>(null)
	const [indicacoes, setIndicacoes] = useState<Indicacao[]>([])
	const [estado, setEstado] = useState<EstadoPainel>({ status: 'loading' })
	const [tentativa, setTentativa] = useState(0)

	useEffect(() => {
		registrarAtorIndicacoes(
			user
				? {
						id: user.id,
						perfil: user.role,
						subsistemaId: user.subsistemaId,
					}
				: null,
		)
	}, [user?.id, user?.role, user?.subsistemaId])

	useEffect(() => {
		let ativo = true
		setEstado({ status: 'loading' })
		Promise.all([
			indicacoesService.opcoesIndicacoes(),
			indicacoesService.listarIndicacoes(tipo ? { tipo } : {}),
		])
			.then(([contagens, lista]) => {
				if (!ativo) return
				setOpcoes(contagens)
				setIndicacoes(lista)
				setEstado({ status: 'ready' })
			})
			.catch((error: unknown) => {
				if (ativo)
					setEstado({
						status: 'error',
						message: mensagemErro(error),
					})
			})
		return () => {
			ativo = false
		}
	}, [
		tipo,
		tentativa,
		dataRevision,
		user?.id,
		user?.role,
		user?.subsistemaId,
	])

	useEffect(() => {
		const recarregar = () => setTentativa((valor) => valor + 1)
		window.addEventListener(DEMO_INDICACOES_CHANGED, recarregar)
		return () =>
			window.removeEventListener(DEMO_INDICACOES_CHANGED, recarregar)
	}, [])

	const grupos = useMemo(() => agruparPorGravidade(indicacoes), [indicacoes])

	return (
		<section aria-labelledby="indicacoes-titulo" className="mt-6 min-w-0">
			<div className="min-w-0 rounded-lg border border-hairline bg-surface-card">
				<div className="flex min-w-0 flex-wrap items-start justify-between gap-3 px-4 py-3">
					<div className="min-w-0 flex-1">
						<h2
							id="indicacoes-titulo"
							className="flex items-center gap-2 text-sm font-semibold text-ink"
						>
							<BellRing
								size={16}
								className="shrink-0 text-mute"
								aria-hidden="true"
							/>
							Indicações
						</h2>
						{opcoes ? (
							<ul
								aria-label="Contagem de indicações"
								className="mt-2 flex min-w-0 flex-wrap items-center gap-1.5"
							>
								<li>
									<span className="inline-flex rounded-full border border-hairline bg-surface-raised px-2 py-0.5 text-[11px] font-semibold text-ink">
										Total: {opcoes.total}
									</span>
								</li>
								{TIPOS_INDICACAO.map((item) => (
									<li key={item}>
										<span className="inline-flex rounded-full border border-hairline bg-surface-raised px-2 py-0.5 text-[11px] font-medium text-body">
											{ROTULOS_TIPO_INDICACAO[item]}:{' '}
											{opcoes.porTipo[item]}
										</span>
									</li>
								))}
							</ul>
						) : estado.status === 'error' ? (
							<p className="mt-2 text-xs text-mute">
								Contagens indisponíveis
							</p>
						) : (
							<p className="mt-2 text-xs text-mute">
								Carregando contagens...
							</p>
						)}
					</div>
					<button
						type="button"
						aria-expanded={aberto}
						aria-controls="indicacoes-conteudo"
						onClick={() => setAberto((valor) => !valor)}
						className="inline-flex min-h-11 shrink-0 items-center gap-1.5 rounded-md px-3 text-xs font-semibold text-body hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
					>
						{aberto ? 'Recolher indicações' : 'Ver indicações'}
						<ChevronDown
							size={16}
							aria-hidden="true"
							className={`transition-transform motion-reduce:transition-none ${aberto ? 'rotate-180' : ''}`}
						/>
					</button>
				</div>

				<div
					id="indicacoes-conteudo"
					hidden={!aberto}
					className="min-w-0 border-t border-hairline px-4 py-4"
				>
					<div className="flex min-w-0 flex-wrap items-end justify-between gap-3">
						<div className="w-full min-w-0 sm:w-64">
							<label
								htmlFor="indicacoes-tipo"
								className="mb-1.5 block text-xs font-medium text-body"
							>
								Tipo
							</label>
							<select
								id="indicacoes-tipo"
								value={tipo}
								onChange={(event) =>
									setTipo(
										event.target.value as
											TipoIndicacao | '',
									)
								}
								className={CONTROLE}
							>
								<option value="">Todos os tipos</option>
								{TIPOS_INDICACAO.map((item) => (
									<option key={item} value={item}>
										{ROTULOS_TIPO_INDICACAO[item]}
									</option>
								))}
							</select>
						</div>
						{DEMO_MODE && (
							<button
								type="button"
								onClick={() => {
									void indicacoesService.simularFalhaNaProximaConsulta?.()
									setTentativa((valor) => valor + 1)
								}}
								className="inline-flex min-h-11 items-center text-xs text-mute underline underline-offset-4 hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
							>
								Simular falha na próxima consulta
							</button>
						)}
					</div>

					{estado.status === 'loading' ? (
						<p
							role="status"
							aria-live="polite"
							className="mt-4 text-sm text-mute"
						>
							Carregando indicações...
						</p>
					) : estado.status === 'error' ? (
						<div
							role="alert"
							className="mt-4 rounded-md border border-state-error bg-state-error-bg p-4 text-state-error"
						>
							<p className="text-sm font-semibold">
								Falha ao carregar as indicações
							</p>
							<p className="mt-1 break-words text-sm">
								{estado.message}
							</p>
							<button
								type="button"
								onClick={() =>
									setTentativa((valor) => valor + 1)
								}
								className={`mt-3 ${BOTAO_SECUNDARIO}`}
							>
								<RotateCcw size={16} aria-hidden="true" />
								Tentar novamente
							</button>
						</div>
					) : indicacoes.length === 0 ? (
						<p
							role="status"
							className="mt-4 rounded-md border border-dashed border-hairline px-4 py-6 text-center text-sm text-mute"
						>
							Nenhuma indicação no momento
						</p>
					) : (
						<div className="mt-4 min-w-0 space-y-4">
							{grupos.map((grupo) => {
								const tituloId = `indicacoes-grupo-${grupo.gravidade}`
								return (
									<section
										key={grupo.gravidade}
										aria-labelledby={tituloId}
										className="min-w-0"
									>
										<h3
											id={tituloId}
											className="text-xs font-semibold uppercase tracking-wide text-mute"
										>
											{ROTULOS_GRAVIDADE[grupo.gravidade]}
										</h3>
										<ul className="mt-2 min-w-0 space-y-2">
											{grupo.indicacoes.map(
												(indicacao) => {
													const destino =
														destinoDaIndicacao(
															indicacao,
														)
													return (
														<li
															key={indicacao.id}
															className="min-w-0 rounded-md border border-hairline bg-canvas p-3"
														>
															<div className="flex min-w-0 flex-wrap items-center justify-between gap-2">
																<IndicacaoBadge
																	indicacao={
																		indicacao
																	}
																/>
																{indicacao.prazo && (
																	<span className="text-xs text-mute">
																		Prazo:{' '}
																		{formatarData(
																			indicacao.prazo,
																		)}
																	</span>
																)}
															</div>
															{indicacao.titulo && (
																<p className="mt-2 break-words text-sm font-semibold text-ink">
																	{
																		indicacao.titulo
																	}
																</p>
															)}
															<p className="mt-1 break-words text-sm text-body">
																{
																	indicacao.mensagem
																}
															</p>
															{destino && (
																<Link
																	to={
																		destino.to
																	}
																	className="mt-2 inline-flex min-h-11 items-center gap-1.5 text-xs font-semibold text-link underline underline-offset-4 hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
																>
																	{
																		destino.rotulo
																	}
																	<ArrowUpRight
																		size={
																			14
																		}
																		aria-hidden="true"
																	/>
																</Link>
															)}
														</li>
													)
												},
											)}
										</ul>
									</section>
								)
							})}
						</div>
					)}
				</div>
			</div>
		</section>
	)
}
