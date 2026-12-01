import { useEffect, useRef, useState, type FormEvent } from 'react'
import { LoaderCircle, Undo2, X } from 'lucide-react'
import { formatarData } from '../../../../services/atividades/datas'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import { MOTIVO_MAXIMO } from '../../../../services/atividades/regras'
import { sprintsService } from '../../../../services/atividades/sprints'
import {
	ROTULOS_ESTADO,
	type AtividadeNoQuadro,
	type DestinoPendencia,
	type OpcaoSprint,
	type SprintDetalhe,
} from '../../../../services/atividades/tipos'
import { SeletorDestino } from './SeletorDestino'
import { sprintsPlanejadas } from './utils'

const controle =
	'min-h-11 w-full rounded-md border border-hairline bg-canvas px-3 py-2 text-sm text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red aria-invalid:border-state-error dark:[color-scheme:dark]'

function mensagemRetirada(error: unknown): string {
	if (ehErroConflito(error)) return error.message
	if (ehErroPermissao(error))
		return `Permissão insuficiente: ${error.message}`
	if (ehErroValidacao(error)) return error.message
	return error instanceof Error
		? error.message
		: 'Não foi possível retirar a atividade.'
}

export function RetirarAtividadeDialog({
	sprint,
	atividade,
	sprints,
	onClose,
	onRetirada,
}: {
	sprint: SprintDetalhe
	atividade: AtividadeNoQuadro
	sprints: OpcaoSprint[]
	onClose: () => void
	onRetirada: (detalhe: SprintDetalhe) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const [motivo, setMotivo] = useState('')
	const [destino, setDestino] = useState<DestinoPendencia | null>(null)
	const [erros, setErros] = useState<{
		motivo?: string
		destino?: string
	}>({})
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

	async function enviar(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		if (enviando) return
		// A validação local evita a chamada quando falta o motivo ou o destino;
		// as mesmas mensagens do serviço são usadas para manter o padrão.
		const locais: { motivo?: string; destino?: string } = {}
		if (!motivo.trim()) locais.motivo = 'Informe o motivo da retirada.'
		if (!destino) locais.destino = 'Selecione o destino da pendência.'
		if (Object.keys(locais).length > 0) {
			setErros(locais)
			setFalha(null)
			return
		}
		setEnviando(true)
		setErros({})
		setFalha(null)
		try {
			const detalhe = await sprintsService.retirarAtividade(
				sprint.id,
				atividade.id,
				{ motivo: motivo.trim(), destino: destino! },
			)
			onRetirada(detalhe)
		} catch (error) {
			if (ehErroValidacao(error)) {
				setErros({
					motivo: error.campos.motivo,
					destino: error.campos.destino,
				})
			}
			setFalha(mensagemRetirada(error))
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
			aria-labelledby="retirar-atividade-titulo"
			onCancel={(event) => {
				event.preventDefault()
				fechar()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) fechar()
			}}
			className="fixed inset-0 m-auto max-h-dvh w-full max-w-none overflow-y-auto border border-hairline bg-surface-card p-0 text-ink backdrop:bg-black/60 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[560px] sm:rounded-lg"
		>
			<header className="relative border-b border-hairline px-4 py-5 sm:px-7">
				<h2
					id="retirar-atividade-titulo"
					className="pr-12 text-xl font-bold"
				>
					Retirar atividade
				</h2>
				<p className="mt-1 pr-8 text-sm text-mute">
					A retirada preserva o motivo, o autor e a data no histórico.
					A atividade não volta a ser pendência desta Sprint.
				</p>
				<button
					type="button"
					onClick={fechar}
					disabled={enviando}
					aria-label="Fechar retirada de atividade"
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
					<div className="rounded-md border border-hairline bg-surface-soft px-3 py-3">
						<p className="break-words text-sm font-semibold text-ink">
							{atividade.titulo}
						</p>
						<div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-mute">
							<span className="inline-flex rounded-full bg-surface-raised px-2 py-0.5 text-[11px] font-semibold text-body">
								{ROTULOS_ESTADO[atividade.estado]}
							</span>
							<span>Prazo: {formatarData(atividade.prazo)}</span>
							<span className="break-words">
								Sprint: {sprint.nome}
							</span>
						</div>
					</div>

					<div>
						<label
							htmlFor="retirar-motivo"
							className="mb-1.5 block text-xs font-medium text-body"
						>
							Motivo da retirada
						</label>
						<textarea
							id="retirar-motivo"
							value={motivo}
							onChange={(event) => {
								setMotivo(event.target.value)
								setErros((atuais) => ({
									...atuais,
									motivo: undefined,
								}))
							}}
							rows={4}
							maxLength={MOTIVO_MAXIMO}
							required
							aria-invalid={!!erros.motivo}
							aria-describedby={
								erros.motivo
									? 'retirar-motivo-erro retirar-motivo-contador'
									: 'retirar-motivo-contador'
							}
							className={controle}
						/>
						<div className="mt-1 flex flex-wrap items-start justify-between gap-2">
							{erros.motivo ? (
								<p
									id="retirar-motivo-erro"
									className="text-xs text-state-error"
								>
									{erros.motivo}
								</p>
							) : (
								<span />
							)}
							<p
								id="retirar-motivo-contador"
								className="text-xs text-mute"
							>
								{motivo.length}/{MOTIVO_MAXIMO} caracteres
							</p>
						</div>
					</div>

					<SeletorDestino
						id="retirar-destino"
						legenda="Destino da atividade"
						sprints={planejadas}
						valor={destino}
						onChange={(escolhido) => {
							setDestino(escolhido)
							setErros((atuais) => ({
								...atuais,
								destino: undefined,
							}))
						}}
						erro={erros.destino}
						desabilitado={enviando}
					/>

					{planejadas.length === 0 && (
						<p className="text-xs text-mute">
							Nenhuma Sprint planejada disponível: o destino pode
							ser o Backlog.
						</p>
					)}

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
						disabled={enviando}
						className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:cursor-not-allowed disabled:opacity-50"
					>
						{enviando ? (
							<LoaderCircle
								size={16}
								className="animate-spin motion-reduce:animate-none"
								aria-hidden="true"
							/>
						) : (
							<Undo2 size={16} aria-hidden="true" />
						)}
						Retirar atividade
					</button>
				</footer>
			</form>
		</dialog>
	)
}
