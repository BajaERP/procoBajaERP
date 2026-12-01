import { useEffect, useRef, useState, type FormEvent } from 'react'
import { LoaderCircle, X } from 'lucide-react'
import { quadroService } from '../../../../services/atividades/quadro'
import { MOTIVO_MAXIMO } from '../../../../services/atividades/regras'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import type { AtividadeNoQuadro } from '../../../../services/atividades/tipos'

export function ReabrirAtividadeDialog({
	atividade,
	onClose,
	onReaberta,
}: {
	atividade: AtividadeNoQuadro
	onClose: () => void
	onReaberta: (atividade: AtividadeNoQuadro) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const motivoRef = useRef<HTMLTextAreaElement>(null)
	const restaurarFoco = useRef(true)
	const [motivo, setMotivo] = useState('')
	const [erro, setErro] = useState<string | null>(null)
	const [falha, setFalha] = useState<string | null>(null)
	const [salvando, setSalvando] = useState(false)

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
				restaurarFoco.current &&
				previousFocus instanceof HTMLElement &&
				previousFocus.isConnected
			)
				previousFocus.focus()
		}
	}, [])

	async function enviar(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		if (salvando) return
		const texto = motivo.trim()
		if (!texto) {
			setErro('Informe o motivo da reabertura.')
			setFalha('Confira os campos indicados.')
			motivoRef.current?.focus()
			return
		}
		setSalvando(true)
		setErro(null)
		setFalha(null)
		try {
			const atualizada = await quadroService.transicionar(
				atividade.id,
				'em-andamento',
				texto,
			)
			// O estado deixa de ser Concluída e o botão de origem sai do painel;
			// o detalhe devolve o foco ao título depois da atualização.
			restaurarFoco.current = false
			onReaberta(atualizada)
		} catch (error) {
			if (ehErroValidacao(error)) {
				setErro(error.campos.motivo ?? error.message)
				setFalha(error.message)
			} else if (ehErroPermissao(error)) {
				setFalha(`Permissão insuficiente: ${error.message}`)
			} else if (ehErroConflito(error)) {
				setFalha(`Conflito: ${error.message}`)
			} else {
				setFalha(
					error instanceof Error
						? error.message
						: 'Não foi possível reabrir a atividade.',
				)
			}
		} finally {
			setSalvando(false)
		}
	}

	function fechar() {
		if (salvando) return
		onClose()
	}

	return (
		<dialog
			ref={dialogRef}
			aria-labelledby="reabrir-atividade-titulo"
			onCancel={(event) => {
				event.preventDefault()
				fechar()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) fechar()
			}}
			className="fixed inset-0 m-auto max-h-dvh w-full max-w-none overflow-y-auto border border-hairline bg-surface-card p-0 text-ink backdrop:bg-black/60 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[520px] sm:rounded-lg"
		>
			<header className="relative border-b border-hairline px-4 py-5 sm:px-7">
				<h2
					id="reabrir-atividade-titulo"
					className="pr-12 text-xl font-bold"
				>
					Reabrir atividade
				</h2>
				<p className="mt-1 pr-8 text-sm text-mute">
					A atividade volta para Em andamento. O motivo, o autor e a
					data serão preservados no histórico.
				</p>
				<button
					type="button"
					onClick={fechar}
					disabled={salvando}
					aria-label="Fechar reabertura"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<form onSubmit={enviar} noValidate>
				<div className="space-y-4 px-4 py-6 sm:px-7">
					<p className="break-words rounded-md border border-hairline bg-surface-soft px-3 py-2 text-sm text-body">
						{atividade.titulo}
					</p>
					<div>
						<label
							htmlFor="reabrir-motivo"
							className="mb-1.5 block text-xs font-medium text-body"
						>
							Motivo da reabertura
						</label>
						<textarea
							id="reabrir-motivo"
							ref={motivoRef}
							value={motivo}
							onChange={(event) => setMotivo(event.target.value)}
							rows={4}
							required
							maxLength={MOTIVO_MAXIMO}
							disabled={salvando}
							aria-invalid={!!erro}
							aria-describedby={
								erro
									? 'reabrir-motivo-erro reabrir-motivo-contador'
									: 'reabrir-motivo-contador'
							}
							className="w-full rounded-md border border-hairline bg-canvas px-3 py-2 text-sm text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red aria-invalid:border-state-error dark:[color-scheme:dark]"
						/>
						{erro && (
							<p
								id="reabrir-motivo-erro"
								className="mt-1 text-xs text-state-error"
							>
								{erro}
							</p>
						)}
						<p
							id="reabrir-motivo-contador"
							className="mt-1 text-right text-xs text-mute"
						>
							{motivo.length}/{MOTIVO_MAXIMO} caracteres
						</p>
					</div>
					{falha && (
						<p role="alert" className="text-sm text-state-error">
							{falha}
						</p>
					)}
				</div>
				<footer className="flex flex-col-reverse gap-2 border-t border-hairline px-4 py-5 sm:flex-row sm:justify-end sm:px-7">
					<button
						type="button"
						onClick={fechar}
						disabled={salvando}
						className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
					>
						Cancelar
					</button>
					<button
						type="submit"
						disabled={salvando}
						className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:cursor-not-allowed disabled:opacity-50"
					>
						{salvando && (
							<LoaderCircle
								size={16}
								className="animate-spin"
								aria-hidden="true"
							/>
						)}
						Reabrir atividade
					</button>
				</footer>
			</form>
		</dialog>
	)
}
