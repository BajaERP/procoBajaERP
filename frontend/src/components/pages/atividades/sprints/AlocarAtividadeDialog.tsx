import { useEffect, useRef, useState } from 'react'
import { AlertTriangle, LoaderCircle, RotateCcw, X } from 'lucide-react'
import { toast } from 'sonner'
import { formatarData } from '../../../../services/atividades/datas'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import { impedimentosAlocacao } from '../../../../services/atividades/regras'
import { backlogService } from '../../../../services/atividades/backlog'
import { sprintsService } from '../../../../services/atividades/sprints'
import type {
	Atividade,
	OpcaoResumo,
	SprintDetalhe,
} from '../../../../services/atividades/tipos'
import { nomesSubsistemas } from '../quadro/utils'

function mensagemAlocacao(error: unknown): string {
	if (ehErroConflito(error)) return error.message
	if (ehErroPermissao(error))
		return `Permissão insuficiente: ${error.message}`
	if (ehErroValidacao(error)) return error.message
	return error instanceof Error
		? error.message
		: 'Não foi possível alocar a atividade.'
}

/** Motivos de recusa devolvidos pelo serviço, em pt-BR. */
function detalhesValidacao(error: unknown): string[] {
	if (!ehErroValidacao(error)) return []
	const { prazo, estimativa, responsavelIds } = error.campos
	return [prazo, estimativa, responsavelIds].filter(
		(mensagem): mensagem is string => Boolean(mensagem),
	)
}

export function AlocarAtividadeDialog({
	sprint,
	subsistemas,
	onClose,
	onAlocada,
}: {
	sprint: SprintDetalhe
	subsistemas: OpcaoResumo[]
	onClose: () => void
	onAlocada: (detalhe: SprintDetalhe) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const tituloListaRef = useRef<HTMLHeadingElement>(null)
	const [atividades, setAtividades] = useState<Atividade[] | null>(null)
	const [erroCarga, setErroCarga] = useState<string | null>(null)
	const [tentativa, setTentativa] = useState(0)
	const [alocandoId, setAlocandoId] = useState<string | null>(null)
	const [falha, setFalha] = useState<{
		mensagem: string
		detalhes: string[]
	} | null>(null)
	const [recusas, setRecusas] = useState<Record<string, string[]>>({})

	useEffect(() => {
		const dialog = dialogRef.current!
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
		setErroCarga(null)
		setAtividades(null)
		backlogService
			.listar({})
			.then((lista) => {
				if (!ativo) return
				setAtividades(
					lista.filter(
						(atividade) =>
							!atividade.arquivada && !atividade.alocacao,
					),
				)
			})
			.catch((error: unknown) => {
				if (ativo)
					setErroCarga(
						error instanceof Error
							? error.message
							: 'Não foi possível carregar as atividades do Backlog.',
					)
			})
		return () => {
			ativo = false
		}
	}, [tentativa])

	const ocupado = alocandoId !== null
	const disponiveis = atividades ?? []

	function motivosDaAtividade(atividade: Atividade): string[] {
		return [
			...impedimentosAlocacao(atividade).map(
				(impedimento) => impedimento.mensagem,
			),
			...(recusas[atividade.id] ?? []),
		]
	}

	async function alocar(atividade: Atividade) {
		if (ocupado) return
		setAlocandoId(atividade.id)
		setFalha(null)
		try {
			const detalhe = await sprintsService.alocarAtividade(
				sprint.id,
				atividade.id,
			)
			setAtividades(
				(atual) =>
					atual?.filter((item) => item.id !== atividade.id) ?? [],
			)
			setRecusas((atual) => {
				const proximo = { ...atual }
				delete proximo[atividade.id]
				return proximo
			})
			toast.success(`Atividade alocada em ${sprint.nome}.`, {
				toasterId: 'atividades-sprints',
			})
			onAlocada(detalhe)
			window.requestAnimationFrame(() =>
				tituloListaRef.current?.focus({ preventScroll: true }),
			)
		} catch (error) {
			const detalhes = detalhesValidacao(error)
			setFalha({ mensagem: mensagemAlocacao(error), detalhes })
			if (detalhes.length > 0)
				setRecusas((atual) => ({
					...atual,
					[atividade.id]: detalhes,
				}))
		} finally {
			setAlocandoId(null)
		}
	}

	function fechar() {
		if (ocupado) return
		onClose()
	}

	return (
		<dialog
			ref={dialogRef}
			aria-labelledby="alocar-atividade-titulo"
			onCancel={(event) => {
				event.preventDefault()
				fechar()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) fechar()
			}}
			className="fixed inset-0 m-auto max-h-dvh w-full max-w-none overflow-y-auto border border-hairline bg-surface-card p-0 text-ink backdrop:bg-black/60 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[620px] sm:rounded-lg"
		>
			<header className="relative border-b border-hairline px-4 py-5 sm:px-7">
				<h2
					id="alocar-atividade-titulo"
					className="pr-12 text-xl font-bold"
				>
					Alocar atividade
				</h2>
				<p className="mt-1 pr-8 break-words text-sm text-mute">
					Escolha uma atividade do Backlog para {sprint.nome}.
				</p>
				<button
					type="button"
					onClick={fechar}
					disabled={ocupado}
					aria-label="Fechar seleção de atividade"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<div className="px-4 py-6 sm:px-7">
				<h3
					ref={tituloListaRef}
					tabIndex={-1}
					className="text-xs font-semibold uppercase tracking-wide text-mute"
				>
					Atividades disponíveis
				</h3>

				{falha && (
					<div
						role="alert"
						className="mt-3 rounded-md border border-state-error bg-state-error-bg px-3 py-2 text-sm text-state-error"
					>
						<p>{falha.mensagem}</p>
						{falha.detalhes.length > 0 && (
							<ul className="mt-1 list-disc space-y-1 pl-5 text-xs">
								{falha.detalhes.map((detalhe) => (
									<li key={detalhe}>{detalhe}</li>
								))}
							</ul>
						)}
					</div>
				)}

				{erroCarga ? (
					<div
						role="alert"
						className="mt-3 rounded-md border border-state-error bg-state-error-bg p-4"
					>
						<p className="text-sm text-state-error">{erroCarga}</p>
						<button
							type="button"
							onClick={() => setTentativa((valor) => valor + 1)}
							className="mt-3 inline-flex min-h-11 items-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<RotateCcw size={16} aria-hidden="true" /> Tentar
							novamente
						</button>
					</div>
				) : atividades === null ? (
					<p role="status" className="mt-3 text-sm text-mute">
						Carregando atividades do Backlog...
					</p>
				) : disponiveis.length === 0 ? (
					<p
						role="status"
						className="mt-3 rounded-md border border-hairline bg-surface-soft px-3 py-6 text-center text-sm text-mute"
					>
						Nenhuma atividade disponível no Backlog.
					</p>
				) : (
					<ul className="mt-3 space-y-2">
						{disponiveis.map((atividade) => {
							const motivos = motivosDaAtividade(atividade)
							const bloqueada = motivos.length > 0
							const motivosId = `alocar-motivos-${atividade.id}`
							return (
								<li
									key={atividade.id}
									className="overflow-hidden rounded-md border border-hairline bg-canvas"
								>
									<button
										type="button"
										onClick={() => void alocar(atividade)}
										disabled={bloqueada || ocupado}
										aria-describedby={
											bloqueada ? motivosId : undefined
										}
										className="flex min-h-11 w-full flex-col gap-1 px-3 py-3 text-left hover:bg-surface-soft focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-red disabled:cursor-not-allowed disabled:hover:bg-canvas"
									>
										<span className="flex min-w-0 flex-wrap items-start justify-between gap-2">
											<span className="min-w-0 break-words text-sm font-semibold text-ink">
												{atividade.titulo}
											</span>
											<span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-surface-raised px-2 py-0.5 text-[11px] font-semibold text-body">
												{alocandoId === atividade.id ? (
													<LoaderCircle
														size={12}
														className="animate-spin"
														aria-hidden="true"
													/>
												) : null}
												{formatarData(atividade.prazo)}
											</span>
										</span>
										<span className="min-w-0 break-words text-xs text-mute">
											{nomesSubsistemas(
												atividade,
												subsistemas,
											)}
										</span>
										<span className="min-w-0 break-words text-xs text-body">
											Responsáveis:{' '}
											{atividade.responsaveis.length
												? atividade.responsaveis
														.map(
															(pessoa) =>
																pessoa.nome,
														)
														.join(', ')
												: 'sem responsável'}
										</span>
									</button>
									{bloqueada && (
										<div
											id={motivosId}
											className="border-t border-state-warning bg-state-warning-bg px-3 py-2"
										>
											<p className="flex items-center gap-1.5 text-xs font-semibold text-state-warning">
												<AlertTriangle
													size={13}
													aria-hidden="true"
												/>
												Não pode ser alocada
											</p>
											<ul className="mt-1 list-disc space-y-1 pl-5 text-xs text-state-warning">
												{motivos.map((motivo) => (
													<li key={motivo}>
														{motivo}
													</li>
												))}
											</ul>
										</div>
									)}
								</li>
							)
						})}
					</ul>
				)}
			</div>

			<footer className="flex justify-end border-t border-hairline px-4 py-5 sm:px-7">
				<button
					type="button"
					onClick={fechar}
					disabled={ocupado}
					className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
				>
					Fechar
				</button>
			</footer>
		</dialog>
	)
}
