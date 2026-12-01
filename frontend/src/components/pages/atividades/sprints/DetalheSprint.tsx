import { useEffect, useRef, useState } from 'react'
import {
	CalendarClock,
	CalendarDays,
	ClipboardList,
	Flag,
	LoaderCircle,
	Lock,
	Pencil,
	Play,
	Undo2,
	UserPlus,
	Users,
	X,
} from 'lucide-react'
import { toast } from 'sonner'
import {
	formatarData,
	formatarDataHora,
} from '../../../../services/atividades/datas'
import { sprintsService } from '../../../../services/atividades/sprints'
import {
	ROTULOS_ESTADO,
	type AtividadeNoQuadro,
	type CapacidadesSprints,
	type OpcaoResumo,
	type OpcaoSprint,
	type ResultadoSprint,
	type Sprint,
	type SprintDetalhe,
} from '../../../../services/atividades/tipos'
import { AlocarAtividadeDialog } from './AlocarAtividadeDialog'
import { EncerrarSprintDialog } from './EncerrarSprintDialog'
import { IniciarSprintDialog } from './IniciarSprintDialog'
import { ResultadoSprintDialog } from './ResultadoSprintDialog'
import { RetirarAtividadeDialog } from './RetirarAtividadeDialog'
import {
	classeSituacaoSprint,
	periodoEfetivo,
	periodoPlanejado,
	rotuloAlocadas,
	rotuloSituacaoSprint,
} from './utils'
import { classeEstado, nomesResponsaveis } from '../quadro/utils'

/** Dados mínimos conhecidos antes de carregar o detalhe completo. */
export type ResumoSprint = Pick<Sprint, 'id' | 'nome' | 'situacao'>

function dataOuRotulo(
	valor: string | null | undefined,
	rotulo: string,
): string {
	return valor ? formatarData(valor) : rotulo
}

function nomeSubsistema(ids: string[], subsistemas: OpcaoResumo[]): string {
	if (ids.length === 0) return 'Sem subsistema'
	return ids
		.map((id) => subsistemas.find((item) => item.id === id)?.nome ?? id)
		.join(', ')
}

export function DetalheSprint({
	sprint,
	capacidades,
	sprints,
	sprintsDisponiveis,
	subsistemas,
	onClose,
	onEditar,
	onAtualizada,
}: {
	sprint: ResumoSprint
	capacidades: CapacidadesSprints
	/** Todas as Sprints, para destinos e nomes no resultado. */
	sprints: OpcaoSprint[]
	sprintsDisponiveis: OpcaoSprint[]
	subsistemas: OpcaoResumo[]
	onClose: () => void
	onEditar: (detalhe: SprintDetalhe) => void
	onAtualizada: (detalhe: SprintDetalhe) => void
}) {
	const painelRef = useRef<HTMLDialogElement>(null)
	const tituloRef = useRef<HTMLHeadingElement>(null)
	const atividadesRef = useRef<HTMLHeadingElement>(null)
	const [detalhe, setDetalhe] = useState<SprintDetalhe | null>(null)
	const [carregando, setCarregando] = useState(true)
	const [erro, setErro] = useState<string | null>(null)
	const [tentativa, setTentativa] = useState(0)
	const [iniciando, setIniciando] = useState(false)
	const [alocando, setAlocando] = useState(false)
	const [retirando, setRetirando] = useState<AtividadeNoQuadro | null>(null)
	const [encerrando, setEncerrando] = useState(false)
	const [resultadoAberto, setResultadoAberto] = useState(false)

	useEffect(() => {
		const dialog = painelRef.current!
		const previousFocus = document.activeElement
		const previousOverflow = document.body.style.overflow
		dialog.showModal()
		document.body.style.overflow = 'hidden'
		return () => {
			dialog.close()
			document.body.style.overflow = previousOverflow
			if (
				previousFocus instanceof HTMLElement &&
				previousFocus.isConnected
			)
				previousFocus.focus()
		}
	}, [])

	useEffect(() => {
		let ativo = true
		setCarregando(true)
		setErro(null)
		sprintsService
			.obterSprint(sprint.id)
			.then((carregada) => {
				if (ativo) {
					setDetalhe(carregada)
					setCarregando(false)
				}
			})
			.catch((error: unknown) => {
				if (ativo) {
					setErro(
						error instanceof Error
							? error.message
							: 'Não foi possível carregar a Sprint.',
					)
					setCarregando(false)
				}
			})
		return () => {
			ativo = false
		}
	}, [sprint.id, tentativa])

	const situacao = detalhe?.situacao ?? sprint.situacao
	const podeEditar = capacidades.editar && situacao !== 'encerrada'
	const podeIniciar = capacidades.iniciar && situacao === 'planejada'
	const podeAlocar =
		capacidades.alocar &&
		situacao !== 'encerrada' &&
		sprintsDisponiveis.some((item) => item.id === sprint.id)
	const podeRetirar = capacidades.retirar && situacao !== 'encerrada'
	const podeEncerrar = capacidades.encerrar && situacao === 'em-andamento'
	const efetivo = detalhe ? periodoEfetivo(detalhe) : null

	function aoIniciada(atualizada: SprintDetalhe) {
		setIniciando(false)
		setDetalhe(atualizada)
		onAtualizada(atualizada)
		toast.success(`Sprint iniciada: ${atualizada.nome}.`, {
			toasterId: 'atividades-sprints',
		})
		window.requestAnimationFrame(() =>
			tituloRef.current?.focus({ preventScroll: true }),
		)
	}

	function aoAlocada(atualizada: SprintDetalhe) {
		setDetalhe(atualizada)
		onAtualizada(atualizada)
	}

	function aoRetirada(atualizada: SprintDetalhe) {
		setRetirando(null)
		setDetalhe(atualizada)
		onAtualizada(atualizada)
		toast.success('Atividade retirada da sprint.', {
			toasterId: 'atividades-sprints',
		})
		window.requestAnimationFrame(() =>
			atividadesRef.current?.focus({ preventScroll: true }),
		)
	}

	function aoEncerrada(resultado: ResultadoSprint) {
		setEncerrando(false)
		setResultadoAberto(true)
		toast.success(`Sprint encerrada: ${resultado.sprint.nome}.`, {
			toasterId: 'atividades-sprints',
		})
		if (detalhe) {
			const encerrada: SprintDetalhe = {
				...detalhe,
				situacao: resultado.sprint.situacao,
				fimEfetivo: resultado.sprint.fimEfetivo ?? detalhe.fimEfetivo,
			}
			setDetalhe(encerrada)
			onAtualizada(encerrada)
		}
		// As pendências saíram para o destino escolhido; recarrega em segundo
		// plano para a lista refletir as alocações vigentes.
		void sprintsService
			.obterSprint(sprint.id)
			.then((atualizada) => setDetalhe(atualizada))
			.catch(() => {
				// A Sprint já aparece como encerrada mesmo sem a releitura.
			})
	}

	return (
		<dialog
			ref={painelRef}
			aria-labelledby="detalhe-sprint-titulo"
			onCancel={(event) => {
				event.preventDefault()
				onClose()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) onClose()
			}}
			className="fixed inset-0 m-0 flex h-dvh max-h-dvh w-full max-w-none flex-col overflow-hidden border-0 bg-surface-card p-0 text-ink shadow-xl backdrop:bg-black/60 md:inset-y-0 md:left-auto md:right-0 md:h-dvh md:w-[min(42vw,620px)] md:min-w-[420px] md:border-l md:border-hairline"
		>
			<header className="flex shrink-0 items-start justify-between gap-4 border-b border-hairline px-5 py-4 md:px-7">
				<div className="min-w-0">
					<p className="text-xs font-semibold uppercase tracking-wide text-mute">
						Atividades e sprints
					</p>
					<h2
						ref={tituloRef}
						id="detalhe-sprint-titulo"
						tabIndex={-1}
						className="mt-1 break-words text-lg font-bold text-ink"
					>
						{detalhe?.nome ?? sprint.nome}
					</h2>
					<div className="mt-2 flex flex-wrap gap-2">
						<span
							className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${classeSituacaoSprint(situacao)}`}
						>
							{rotuloSituacaoSprint(situacao)}
						</span>
					</div>
					{detalhe?.objetivo && (
						<p className="mt-3 whitespace-pre-wrap text-sm text-body">
							{detalhe.objetivo}
						</p>
					)}
				</div>
				<button
					type="button"
					onClick={onClose}
					aria-label="Fechar detalhes da sprint"
					className="inline-flex size-11 shrink-0 items-center justify-center rounded-md text-mute hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
				>
					<X size={19} aria-hidden="true" />
				</button>
			</header>

			<div className="min-h-0 flex-1 overflow-y-auto px-5 py-6 md:px-7">
				{carregando ? (
					<p
						role="status"
						className="flex items-center gap-2 text-sm text-mute"
					>
						<LoaderCircle
							size={16}
							className="animate-spin motion-reduce:animate-none"
							aria-hidden="true"
						/>
						Carregando sprint...
					</p>
				) : erro ? (
					<div
						role="alert"
						className="rounded-md border border-state-error bg-state-error-bg p-4"
					>
						<p className="break-words text-sm text-state-error">
							{erro}
						</p>
						<button
							type="button"
							onClick={() => setTentativa((valor) => valor + 1)}
							className="mt-3 inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							Tentar novamente
						</button>
					</div>
				) : detalhe ? (
					<>
						<section aria-labelledby="detalhe-sprint-dados">
							<h3
								id="detalhe-sprint-dados"
								className="text-xs font-semibold uppercase tracking-wide text-mute"
							>
								Dados da sprint
							</h3>
							<dl className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
								<div className="rounded-md border border-hairline bg-surface-soft p-3">
									<dt className="text-xs text-mute">
										Situação
									</dt>
									<dd className="mt-1 text-sm font-semibold text-ink">
										{rotuloSituacaoSprint(detalhe.situacao)}
									</dd>
								</div>
								<div className="rounded-md border border-hairline bg-surface-soft p-3">
									<dt className="text-xs text-mute">
										Atividades alocadas
									</dt>
									<dd className="mt-1 text-sm font-semibold text-ink">
										{detalhe.atividades.length === 1
											? '1 atividade'
											: `${detalhe.atividades.length} atividades`}
									</dd>
								</div>
							</dl>

							<div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
								<div className="rounded-md border border-hairline bg-canvas p-3">
									<p className="flex items-center gap-1.5 text-xs font-semibold text-mute">
										<CalendarDays
											size={14}
											aria-hidden="true"
										/>
										Planejamento
									</p>
									<dl className="mt-2 space-y-2 text-sm">
										<div>
											<dt className="text-xs text-mute">
												Início planejado
											</dt>
											<dd className="font-semibold text-ink">
												{formatarData(
													detalhe.inicioPlanejado,
												)}
											</dd>
										</div>
										<div>
											<dt className="text-xs text-mute">
												Término planejado
											</dt>
											<dd className="font-semibold text-ink">
												{formatarData(
													detalhe.fimPlanejado,
												)}
											</dd>
										</div>
									</dl>
								</div>
								<div className="rounded-md border border-hairline bg-surface-soft p-3">
									<p className="flex items-center gap-1.5 text-xs font-semibold text-body">
										<CalendarClock
											size={14}
											aria-hidden="true"
										/>
										Execução
									</p>
									<dl className="mt-2 space-y-2 text-sm">
										<div>
											<dt className="text-xs text-mute">
												Início efetivo
											</dt>
											<dd className="font-semibold text-ink">
												{dataOuRotulo(
													detalhe.inicioEfetivo,
													'Ainda não iniciada',
												)}
											</dd>
										</div>
										<div>
											<dt className="text-xs text-mute">
												Término efetivo
											</dt>
											<dd className="font-semibold text-ink">
												{dataOuRotulo(
													detalhe.fimEfetivo,
													detalhe.situacao ===
														'em-andamento'
														? 'Em andamento'
														: '—',
												)}
											</dd>
										</div>
									</dl>
									{efetivo && (
										<p className="mt-2 break-words text-xs text-mute">
											Período efetivo: {efetivo}
										</p>
									)}
								</div>
							</div>
						</section>

						{detalhe.situacao === 'encerrada' && (
							<p className="mt-6 flex items-start gap-3 rounded-md border border-state-warning bg-state-warning-bg px-4 py-3 text-sm text-state-warning">
								<Lock
									size={18}
									className="mt-0.5 shrink-0"
									aria-hidden="true"
								/>
								<span>
									Sprint encerrada: os dados e as atividades
									alocadas são somente leitura nesta tela.
								</span>
							</p>
						)}

						{detalhe.situacao === 'em-andamento' && (
							<p className="mt-6 rounded-md border border-state-info bg-state-info-bg px-4 py-3 text-sm text-state-info">
								Sprint em andamento: esta tela permite consultar
								os dados, alocar e retirar atividades. O
								encerramento grava o resultado histórico e
								define o destino das pendências.
							</p>
						)}

						<section
							aria-labelledby="detalhe-sprint-atividades"
							className="mt-6"
						>
							<h3
								ref={atividadesRef}
								id="detalhe-sprint-atividades"
								tabIndex={-1}
								className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-mute"
							>
								<Users size={14} aria-hidden="true" />
								Atividades alocadas
							</h3>
							{detalhe.atividades.length === 0 ? (
								<p className="mt-2 text-sm text-mute">
									Nenhuma atividade alocada nesta sprint.
								</p>
							) : (
								<>
									<p className="mt-1 text-xs text-mute">
										{rotuloAlocadas(
											detalhe.atividades.length,
										)}
									</p>
									<ul className="mt-3 space-y-2">
										{detalhe.atividades.map((atividade) => (
											<li
												key={atividade.id}
												className="rounded-md border border-hairline bg-surface-soft p-3"
											>
												<div className="flex min-w-0 flex-wrap items-start justify-between gap-2">
													<p className="min-w-0 break-words text-sm font-semibold text-ink">
														{atividade.titulo}
													</p>
													<span
														className={`inline-flex shrink-0 rounded-full px-2 py-0.5 text-[11px] font-semibold ${classeEstado(atividade.estado)}`}
													>
														{
															ROTULOS_ESTADO[
																atividade.estado
															]
														}
													</span>
												</div>
												<p className="mt-1 break-words text-xs text-mute">
													{nomeSubsistema(
														atividade.subsistemaIds,
														subsistemas,
													)}
												</p>
												<p className="mt-1 break-words text-xs text-body">
													Responsáveis:{' '}
													{nomesResponsaveis(
														atividade,
													)}
												</p>
												<p className="mt-1 text-xs text-mute">
													Prazo:{' '}
													{atividade.prazo
														? formatarData(
																atividade.prazo,
															)
														: 'sem prazo'}
												</p>
												{podeRetirar &&
													atividade.estado !==
														'concluida' && (
														<div className="mt-2 flex justify-end">
															<button
																type="button"
																onClick={() =>
																	setRetirando(
																		atividade,
																	)
																}
																aria-label={`Retirar ${atividade.titulo} da sprint`}
																className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md border border-hairline bg-canvas px-3 text-sm font-semibold text-ink hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
															>
																<Undo2
																	size={16}
																	aria-hidden="true"
																/>{' '}
																Retirar
															</button>
														</div>
													)}
											</li>
										))}
									</ul>
								</>
							)}
						</section>

						{!podeEditar &&
							!podeIniciar &&
							!podeAlocar &&
							!podeRetirar &&
							!podeEncerrar &&
							detalhe.situacao !== 'encerrada' && (
								<p className="mt-6 rounded-md border border-state-info bg-state-info-bg px-4 py-3 text-sm text-state-info">
									Seu perfil pode consultar esta sprint, mas
									não pode editar, iniciar, alocar, retirar ou
									encerrar.
								</p>
							)}

						<p className="mt-6 border-t border-hairline-soft pt-3 text-xs text-mute">
							{detalhe.inicioEfetivo
								? `Iniciada em ${formatarDataHora(detalhe.inicioEfetivo)}.`
								: 'Sprint ainda não iniciada.'}
							{detalhe.fimEfetivo
								? ` Encerrada em ${formatarDataHora(detalhe.fimEfetivo)}.`
								: ''}
						</p>
					</>
				) : null}
			</div>

			<footer className="shrink-0 border-t border-hairline px-5 py-4 md:px-7">
				<div className="flex flex-col-reverse gap-2 sm:flex-row sm:flex-wrap sm:justify-end">
					<button
						type="button"
						onClick={onClose}
						className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
					>
						Fechar
					</button>
					{detalhe && (
						<button
							type="button"
							onClick={() => setResultadoAberto(true)}
							className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<ClipboardList size={16} aria-hidden="true" /> Ver
							resultado
						</button>
					)}
					{podeEditar && detalhe && (
						<button
							type="button"
							onClick={() => onEditar(detalhe)}
							className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<Pencil size={16} aria-hidden="true" /> Editar
						</button>
					)}
					{podeAlocar && detalhe && (
						<button
							type="button"
							onClick={() => setAlocando(true)}
							className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<UserPlus size={16} aria-hidden="true" /> Alocar
							atividade
						</button>
					)}
					{podeEncerrar && detalhe && (
						<button
							type="button"
							onClick={() => setEncerrando(true)}
							className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<Flag size={16} aria-hidden="true" /> Encerrar
							sprint
						</button>
					)}
					{podeIniciar && detalhe && (
						<button
							type="button"
							onClick={() => setIniciando(true)}
							className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<Play size={16} aria-hidden="true" /> Iniciar sprint
						</button>
					)}
				</div>
			</footer>

			{iniciando && detalhe && (
				<IniciarSprintDialog
					sprint={detalhe}
					onClose={() => setIniciando(false)}
					onIniciada={aoIniciada}
				/>
			)}

			{alocando && detalhe && (
				<AlocarAtividadeDialog
					sprint={detalhe}
					subsistemas={subsistemas}
					onClose={() => setAlocando(false)}
					onAlocada={aoAlocada}
				/>
			)}

			{retirando && detalhe && (
				<RetirarAtividadeDialog
					sprint={detalhe}
					atividade={retirando}
					sprints={sprints}
					onClose={() => setRetirando(null)}
					onRetirada={aoRetirada}
				/>
			)}

			{encerrando && detalhe && (
				<EncerrarSprintDialog
					sprint={detalhe}
					sprints={sprints}
					onClose={() => setEncerrando(false)}
					onEncerrada={aoEncerrada}
				/>
			)}

			{resultadoAberto && detalhe && (
				<ResultadoSprintDialog
					sprint={detalhe}
					sprints={sprints}
					onClose={() => setResultadoAberto(false)}
				/>
			)}
		</dialog>
	)
}
