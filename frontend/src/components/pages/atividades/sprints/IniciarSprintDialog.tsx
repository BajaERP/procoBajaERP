import { useEffect, useRef, useState } from 'react'
import { LoaderCircle, Play, X } from 'lucide-react'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import { sprintsService } from '../../../../services/atividades/sprints'
import type {
	Sprint,
	SprintDetalhe,
} from '../../../../services/atividades/tipos'
import { periodoPlanejado } from './utils'

function mensagemInicio(error: unknown): string {
	if (ehErroConflito(error)) return error.message
	if (ehErroPermissao(error))
		return `Permissão insuficiente: ${error.message}`
	if (ehErroValidacao(error)) return error.message
	return error instanceof Error
		? error.message
		: 'Não foi possível iniciar a Sprint.'
}

export function IniciarSprintDialog({
	sprint,
	onClose,
	onIniciada,
}: {
	sprint: Sprint
	onClose: () => void
	onIniciada: (detalhe: SprintDetalhe) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const [enviando, setEnviando] = useState(false)
	const [falha, setFalha] = useState<string | null>(null)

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

	async function iniciar() {
		if (enviando) return
		setEnviando(true)
		setFalha(null)
		try {
			const detalhe = await sprintsService.iniciarSprint(sprint.id, {
				confirmado: true,
			})
			onIniciada(detalhe)
		} catch (error) {
			// A recusa permanece visível no diálogo para o usuário entender o
			// conflito, por exemplo outra Sprint já em andamento.
			setFalha(mensagemInicio(error))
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
			aria-labelledby="iniciar-sprint-titulo"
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
					id="iniciar-sprint-titulo"
					className="pr-12 text-xl font-bold"
				>
					Iniciar sprint
				</h2>
				<button
					type="button"
					onClick={fechar}
					disabled={enviando}
					aria-label="Fechar confirmação"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<div className="space-y-4 px-4 py-6 sm:px-7">
				<p className="text-sm text-body">
					Confirme o início da sprint abaixo. O início efetivo será
					registrado agora.
				</p>
				<dl className="rounded-md border border-hairline bg-surface-soft px-3 py-3">
					<dt className="text-xs text-mute">Sprint</dt>
					<dd className="mt-0.5 break-words text-sm font-semibold text-ink">
						{sprint.nome}
					</dd>
					<dt className="mt-3 text-xs text-mute">
						Período planejado
					</dt>
					<dd className="mt-0.5 text-sm font-semibold text-ink">
						{periodoPlanejado(sprint)}
					</dd>
				</dl>
				<p className="rounded-md border border-state-warning bg-state-warning-bg px-3 py-2 text-sm text-state-warning">
					Apenas uma sprint pode estar em andamento. Se outra já
					estiver ativa, o início será recusado.
				</p>
				{falha && (
					<p
						role="alert"
						className="rounded-md border border-state-error bg-state-error-bg px-3 py-2 text-sm text-state-error"
					>
						{falha}
					</p>
				)}
			</div>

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
					type="button"
					onClick={() => void iniciar()}
					disabled={enviando}
					className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:cursor-not-allowed disabled:opacity-50"
				>
					{enviando ? (
						<LoaderCircle
							size={16}
							className="animate-spin"
							aria-hidden="true"
						/>
					) : (
						<Play size={16} aria-hidden="true" />
					)}
					Iniciar sprint
				</button>
			</footer>
		</dialog>
	)
}
