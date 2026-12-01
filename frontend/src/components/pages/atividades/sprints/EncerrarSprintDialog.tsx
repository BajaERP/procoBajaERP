import { useEffect, useRef, useState, type FormEvent } from 'react'
import { AlertTriangle, Flag, LoaderCircle, RotateCcw, X } from 'lucide-react'
import { formatarData } from '../../../../services/atividades/datas'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import { sprintsService } from '../../../../services/atividades/sprints'
import {
	ROTULOS_ESTADO,
	type DestinoPendencia,
	type OpcaoSprint,
	type PendenciaSprint,
	type ResultadoSprint,
	type SprintDetalhe,
} from '../../../../services/atividades/tipos'
import { classeEstado } from '../quadro/utils'
import { SeletorDestino } from './SeletorDestino'
import { sprintsPlanejadas } from './utils'

function mensagemEncerramento(error: unknown): string {
	if (ehErroConflito(error)) return error.message
	if (ehErroPermissao(error))
		return `Permissão insuficiente: ${error.message}`
	if (ehErroValidacao(error)) return error.message
	return error instanceof Error
		? error.message
		: 'Não foi possível encerrar a Sprint.'
}

export function EncerrarSprintDialog({
	sprint,
	sprints,
	onClose,
	onEncerrada,
}: {
	sprint: SprintDetalhe
	sprints: OpcaoSprint[]
	onClose: () => void
	onEncerrada: (resultado: ResultadoSprint) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const [pendencias, setPendencias] = useState<PendenciaSprint[] | null>(null)
	const [erroCarga, setErroCarga] = useState<string | null>(null)
	const [tentativa, setTentativa] = useState(0)
	const [destinos, setDestinos] = useState<Record<string, DestinoPendencia>>(
		{},
	)
	const [errosDestino, setErrosDestino] = useState<Record<string, string>>({})
	const [confirmado, setConfirmado] = useState(false)
	const [erroConfirmacao, setErroConfirmacao] = useState<string | null>(null)
	const [falha, setFalha] = useState<string | null>(null)
	const [enviando, setEnviando] = useState(false)

	const planejadas = sprintsPlanejadas(sprints, sprint.id)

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
		setPendencias(null)
		setErroCarga(null)
		sprintsService
			.listarPendencias(sprint.id)
			.then((lista) => {
				if (ativo) setPendencias(lista)
			})
			.catch((error: unknown) => {
				if (ativo)
					setErroCarga(
						error instanceof Error
							? error.message
							: 'Não foi possível carregar as pendências da Sprint.',
					)
			})
		return () => {
			ativo = false
		}
	}, [sprint.id, tentativa])

	async function enviar(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		if (enviando || pendencias === null) return
		setEnviando(true)
		setFalha(null)
		setErrosDestino({})
		setErroConfirmacao(null)
		try {
			const resultado = await sprintsService.encerrarSprint(sprint.id, {
				confirmado,
				destinos,
			})
			onEncerrada(resultado)
		} catch (error) {
			// A recusa mostra os campos apontados pelo serviço e preserva as
			// escolhas já feitas no diálogo.
			if (ehErroValidacao(error)) {
				const porPendencia: Record<string, string> = {}
				for (const pendencia of pendencias) {
					const mensagem = error.campos[pendencia.atividade.id]
					if (mensagem)
						porPendencia[pendencia.atividade.id] = mensagem
				}
				setErrosDestino(porPendencia)
				setErroConfirmacao(error.campos.confirmacao ?? null)
			}
			setFalha(mensagemEncerramento(error))
		} finally {
			setEnviando(false)
		}
	}

	function fechar() {
		if (enviando) return
		onClose()
	}

	return (
		<dialog
			ref={dialogRef}
			aria-labelledby="encerrar-sprint-titulo"
			onCancel={(event) => {
				event.preventDefault()
				fechar()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) fechar()
			}}
			className="fixed inset-0 m-auto max-h-dvh w-full max-w-none overflow-y-auto border border-hairline bg-surface-card p-0 text-ink backdrop:bg-black/60 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[640px] sm:rounded-lg"
		>
			<header className="relative border-b border-hairline px-4 py-5 sm:px-7">
				<h2
					id="encerrar-sprint-titulo"
					className="pr-12 text-xl font-bold"
				>
					Encerrar sprint
				</h2>
				<p className="mt-1 pr-8 text-sm text-mute">
					Defina o destino de cada atividade pendente. O resultado
					histórico será gravado ao confirmar.
				</p>
				<button
					type="button"
					onClick={fechar}
					disabled={enviando}
					aria-label="Fechar encerramento de sprint"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<form onSubmit={enviar} noValidate>
				<fieldset
					disabled={enviando}
					className="space-y-5 px-4 py-6 sm:px-7"
				>
					<p className="rounded-md border border-hairline bg-surface-soft px-3 py-2 text-sm text-body">
						Sprint:{' '}
						<strong className="break-words font-semibold text-ink">
							{sprint.nome}
						</strong>
					</p>

					{erroCarga ? (
						<div
							role="alert"
							className="rounded-md border border-state-error bg-state-error-bg p-4"
						>
							<p className="break-words text-sm text-state-error">
								{erroCarga}
							</p>
							<button
								type="button"
								onClick={() =>
									setTentativa((valor) => valor + 1)
								}
								className="mt-3 inline-flex min-h-11 items-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
							>
								<RotateCcw size={16} aria-hidden="true" />{' '}
								Tentar novamente
							</button>
						</div>
					) : pendencias === null ? (
						<p
							role="status"
							className="flex items-center gap-2 text-sm text-mute"
						>
							<LoaderCircle
								size={16}
								className="animate-spin motion-reduce:animate-none"
								aria-hidden="true"
							/>
							Carregando pendências...
						</p>
					) : pendencias.length === 0 ? (
						<p className="flex items-start gap-2 rounded-md border border-state-success bg-state-success-bg px-3 py-3 text-sm text-state-success">
							<Flag
								size={18}
								className="mt-0.5 shrink-0"
								aria-hidden="true"
							/>
							<span>
								Não há decisões a tomar: nenhuma atividade
								alocada ficou pendente nesta Sprint. Você pode
								confirmar o encerramento.
							</span>
						</p>
					) : (
						<div>
							<h3 className="text-xs font-semibold uppercase tracking-wide text-mute">
								Pendências ({pendencias.length})
							</h3>
							<ul className="mt-3 space-y-4">
								{pendencias.map(({ atividade }) => (
									<li
										key={atividade.id}
										className="min-w-0 rounded-md border border-hairline bg-surface-soft p-3"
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
										<p className="mt-1 text-xs text-mute">
											Prazo:{' '}
											{formatarData(atividade.prazo)}
										</p>
										<div className="mt-3">
											<SeletorDestino
												id={`encerrar-destino-${atividade.id}`}
												legenda="Destino da pendência"
												sprints={planejadas}
												valor={
													destinos[atividade.id] ??
													null
												}
												onChange={(destino) => {
													setDestinos((atuais) => ({
														...atuais,
														[atividade.id]: destino,
													}))
													setErrosDestino(
														(atuais) => {
															const proximo = {
																...atuais,
															}
															delete proximo[
																atividade.id
															]
															return proximo
														},
													)
												}}
												erro={
													errosDestino[atividade.id]
												}
												desabilitado={enviando}
											/>
										</div>
									</li>
								))}
							</ul>
						</div>
					)}

					{planejadas.length === 0 && pendencias?.length ? (
						<p className="flex items-start gap-2 text-xs text-state-warning">
							<AlertTriangle
								size={14}
								className="mt-0.5 shrink-0"
								aria-hidden="true"
							/>
							Nenhuma Sprint planejada disponível: o destino das
							pendências pode ser o Backlog.
						</p>
					) : null}

					<div>
						<label className="flex min-h-11 cursor-pointer items-start gap-2 rounded-md border border-hairline bg-canvas px-3 py-2">
							<input
								type="checkbox"
								checked={confirmado}
								onChange={(event) => {
									setConfirmado(event.target.checked)
									setErroConfirmacao(null)
								}}
								aria-invalid={Boolean(erroConfirmacao)}
								aria-describedby={
									erroConfirmacao
										? 'encerrar-confirmacao-erro'
										: undefined
								}
								className="mt-0.5 size-4 shrink-0 accent-red"
							/>
							<span className="min-w-0 text-sm text-body">
								Confirmo o encerramento desta Sprint e o destino
								escolhido para cada pendência.
							</span>
						</label>
						{erroConfirmacao && (
							<p
								id="encerrar-confirmacao-erro"
								className="mt-1 text-xs text-state-error"
							>
								{erroConfirmacao}
							</p>
						)}
					</div>

					{falha && (
						<p
							role="alert"
							className="rounded-md border border-state-error bg-state-error-bg px-3 py-2 text-sm text-state-error"
						>
							{falha}
						</p>
					)}
				</fieldset>

				<footer className="flex flex-col-reverse gap-2 border-t border-hairline px-4 py-5 sm:flex-row sm:justify-end sm:px-7">
					<button
						type="button"
						onClick={fechar}
						disabled={enviando}
						className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
					>
						Cancelar
					</button>
					<button
						type="submit"
						disabled={
							enviando || pendencias === null || !!erroCarga
						}
						className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:cursor-not-allowed disabled:opacity-50"
					>
						{enviando ? (
							<LoaderCircle
								size={16}
								className="animate-spin motion-reduce:animate-none"
								aria-hidden="true"
							/>
						) : (
							<Flag size={16} aria-hidden="true" />
						)}
						Encerrar sprint
					</button>
				</footer>
			</form>
		</dialog>
	)
}
