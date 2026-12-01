import { useEffect, useRef, useState, type FormEvent } from 'react'
import { LoaderCircle, Save, X } from 'lucide-react'
import { toast } from 'sonner'
import { formatarData } from '../../../../services/atividades/datas'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import {
	NOME_SPRINT_MAXIMO,
	fimSugerido,
	validarPeriodoSprint,
} from '../../../../services/atividades/regras'
import { sprintsService } from '../../../../services/atividades/sprints'
import type {
	CamposSprint,
	ErrosSprint,
	NovaSprint,
	Sprint,
	SprintDetalhe,
} from '../../../../services/atividades/tipos'

const controle =
	'min-h-11 w-full rounded-md border border-hairline bg-canvas px-3 py-2 text-sm text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red aria-invalid:border-state-error dark:[color-scheme:dark]'

function ErroCampo({ id, mensagem }: { id: string; mensagem?: string }) {
	if (!mensagem) return null
	return (
		<p id={id} className="mt-1 text-xs text-state-error">
			{mensagem}
		</p>
	)
}

export function FormularioSprint({
	sprint,
	onClose,
	onSalvo,
}: {
	sprint?: Sprint
	onClose: () => void
	onSalvo: (sprint: SprintDetalhe) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const nomeRef = useRef<HTMLInputElement>(null)
	const inicioRef = useRef<HTMLInputElement>(null)
	const fimRef = useRef<HTMLInputElement>(null)
	const [nome, setNome] = useState(sprint?.nome ?? '')
	const [objetivo, setObjetivo] = useState(sprint?.objetivo ?? '')
	const [inicio, setInicio] = useState(sprint?.inicioPlanejado ?? '')
	const [fim, setFim] = useState(sprint?.fimPlanejado ?? '')
	const [erros, setErros] = useState<ErrosSprint>({})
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
				previousFocus instanceof HTMLElement &&
				previousFocus.isConnected
			)
				previousFocus.focus()
		}
	}, [])

	useEffect(() => {
		if (salvando) return
		if (erros.nome) nomeRef.current?.focus()
		else if (erros.inicioPlanejado) inicioRef.current?.focus()
		else if (erros.fimPlanejado) fimRef.current?.focus()
	}, [erros, salvando])

	/**
	 * Ao escolher o início de uma nova Sprint, sugere o término de 15 dias
	 * inclusivos. O campo continua editável e o usuário pode trocar a data.
	 */
	function aoMudarInicio(valor: string) {
		setInicio(valor)
		if (sprint || !valor) return
		setFim(fimSugerido(valor))
		setErros((atuais) => ({
			...atuais,
			inicioPlanejado: undefined,
			fimPlanejado: undefined,
		}))
	}

	const sugestao = inicio ? fimSugerido(inicio) : ''

	async function enviar(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		if (salvando) return
		const entrada: NovaSprint = {
			nome: nome.trim(),
			objetivo: objetivo.trim() || null,
			inicioPlanejado: inicio.trim(),
			fimPlanejado: fim.trim(),
		}
		const locais: ErrosSprint = {
			...validarPeriodoSprint(
				entrada.inicioPlanejado,
				entrada.fimPlanejado,
			),
		}
		if (!entrada.nome) locais.nome = 'Informe o nome da Sprint.'
		else if (entrada.nome.length > NOME_SPRINT_MAXIMO)
			locais.nome = `O nome da Sprint deve ter até ${NOME_SPRINT_MAXIMO} caracteres.`
		if (Object.keys(locais).length) {
			setErros(locais)
			setFalha('Confira os campos indicados.')
			toast.error('Confira os campos indicados.', {
				toasterId: 'atividades-sprints',
			})
			return
		}
		setSalvando(true)
		setErros({})
		setFalha(null)
		try {
			const salva = sprint
				? await sprintsService.editarSprint(sprint.id, entrada)
				: await sprintsService.criarSprint(entrada)
			toast.success(sprint ? 'Sprint atualizada.' : 'Sprint criada.', {
				toasterId: 'atividades-sprints',
			})
			onSalvo(salva)
		} catch (error) {
			if (ehErroValidacao(error)) {
				const campos: ErrosSprint = {}
				for (const campo of [
					'nome',
					'inicioPlanejado',
					'fimPlanejado',
				] as CamposSprint[]) {
					const mensagem = error.campos[campo]
					if (mensagem) campos[campo] = mensagem
				}
				setErros(campos)
				setFalha(error.message)
			} else if (ehErroPermissao(error)) {
				setFalha(`Permissão insuficiente: ${error.message}`)
			} else if (ehErroConflito(error)) {
				setFalha(`Conflito: ${error.message}`)
			} else {
				setFalha(
					error instanceof Error
						? error.message
						: 'Não foi possível salvar a Sprint.',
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
			aria-labelledby="formulario-sprint-titulo"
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
					id="formulario-sprint-titulo"
					className="pr-12 text-xl font-bold"
				>
					{sprint ? 'Editar sprint' : 'Nova sprint'}
				</h2>
				<p className="mt-1 pr-8 text-sm text-mute">
					Informe o nome e o período planejado. As datas efetivas são
					registradas no início e no encerramento.
				</p>
				<button
					type="button"
					onClick={fechar}
					disabled={salvando}
					aria-label="Fechar formulário"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:opacity-50"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<form onSubmit={enviar} noValidate>
				<fieldset
					disabled={salvando}
					className="space-y-5 px-4 py-6 sm:px-7"
				>
					<div>
						<label
							htmlFor="sprint-nome"
							className="mb-1.5 block text-xs font-medium text-body"
						>
							Nome
						</label>
						<input
							id="sprint-nome"
							name="nome"
							ref={nomeRef}
							value={nome}
							onChange={(event) => setNome(event.target.value)}
							maxLength={NOME_SPRINT_MAXIMO}
							required
							aria-invalid={!!erros.nome}
							aria-describedby={
								erros.nome ? 'sprint-nome-erro' : undefined
							}
							className={controle}
						/>
						<ErroCampo
							id="sprint-nome-erro"
							mensagem={erros.nome}
						/>
					</div>

					<div>
						<label
							htmlFor="sprint-objetivo"
							className="mb-1.5 block text-xs font-medium text-body"
						>
							Objetivo
						</label>
						<textarea
							id="sprint-objetivo"
							name="objetivo"
							value={objetivo}
							onChange={(event) =>
								setObjetivo(event.target.value)
							}
							rows={3}
							className={controle}
						/>
					</div>

					<div className="grid gap-4 sm:grid-cols-2">
						<div>
							<label
								htmlFor="sprint-inicio"
								className="mb-1.5 block text-xs font-medium text-body"
							>
								Início planejado
							</label>
							<input
								id="sprint-inicio"
								name="inicioPlanejado"
								ref={inicioRef}
								type="date"
								value={inicio}
								onChange={(event) =>
									aoMudarInicio(event.target.value)
								}
								disabled={sprint?.situacao === 'em-andamento'}
								required
								aria-invalid={!!erros.inicioPlanejado}
								aria-describedby={
									erros.inicioPlanejado
										? 'sprint-inicio-erro'
										: undefined
								}
								className={controle}
							/>
							<ErroCampo
								id="sprint-inicio-erro"
								mensagem={erros.inicioPlanejado}
							/>
						</div>
						<div>
							<label
								htmlFor="sprint-fim"
								className="mb-1.5 block text-xs font-medium text-body"
							>
								Término planejado
							</label>
							<input
								id="sprint-fim"
								name="fimPlanejado"
								ref={fimRef}
								type="date"
								value={fim}
								min={inicio || undefined}
								onChange={(event) => setFim(event.target.value)}
								required
								aria-invalid={!!erros.fimPlanejado}
								aria-describedby={
									erros.fimPlanejado
										? 'sprint-fim-erro sprint-fim-ajuda'
										: 'sprint-fim-ajuda'
								}
								className={controle}
							/>
							<ErroCampo
								id="sprint-fim-erro"
								mensagem={erros.fimPlanejado}
							/>
						</div>
					</div>

					<p id="sprint-fim-ajuda" className="text-xs text-mute">
						Sugestão de 15 dias inclusivos, contados a partir do
						início. A duração é apenas uma sugestão: ajuste o
						término quando precisar.
						{sugestao && (
							<>
								{' '}
								Para o início informado, a sugestão termina em{' '}
								<strong className="font-semibold text-body">
									{formatarData(sugestao)}
								</strong>
								.
							</>
						)}
					</p>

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
						{salvando ? (
							<LoaderCircle
								size={16}
								className="animate-spin"
								aria-hidden="true"
							/>
						) : (
							<Save size={16} aria-hidden="true" />
						)}
						{sprint ? 'Salvar alterações' : 'Criar sprint'}
					</button>
				</footer>
			</form>
		</dialog>
	)
}
