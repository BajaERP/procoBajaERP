import type {
	DestinoPendencia,
	OpcaoSprint,
} from '../../../../services/atividades/tipos'
import { periodoPlanejado } from './utils'

function classeOpcao(selecionada: boolean): string {
	return `flex min-h-11 cursor-pointer items-center gap-2 rounded-md border px-3 py-2 text-sm focus-within:outline-2 focus-within:outline-offset-2 focus-within:outline-red ${
		selecionada
			? 'border-red bg-red-tint text-ink'
			: 'border-hairline bg-canvas text-body hover:bg-surface-soft'
	}`
}

/**
 * Escolha explícita do destino de uma pendência: o Backlog ou uma Sprint
 * planejada. As Sprints em andamento e encerradas não aparecem porque o
 * serviço as recusa.
 */
export function SeletorDestino({
	id,
	legenda,
	sprints,
	valor,
	onChange,
	erro,
	desabilitado,
}: {
	id: string
	legenda: string
	sprints: OpcaoSprint[]
	valor: DestinoPendencia | null
	onChange: (destino: DestinoPendencia) => void
	erro?: string
	desabilitado?: boolean
}) {
	const erroId = `${id}-erro`
	const backlog = valor?.tipo === 'backlog'

	return (
		<fieldset
			disabled={desabilitado}
			aria-describedby={erro ? erroId : undefined}
			aria-invalid={Boolean(erro)}
			className="min-w-0"
		>
			<legend className="text-xs font-medium text-body">{legenda}</legend>
			<div className="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-2">
				<label className={classeOpcao(backlog)}>
					<input
						type="radio"
						name={id}
						value="backlog"
						checked={backlog}
						onChange={() => onChange({ tipo: 'backlog' })}
						className="size-4 shrink-0 accent-red"
					/>
					<span className="min-w-0 break-words">Backlog</span>
				</label>
				{sprints.map((sprint) => {
					const selecionada =
						valor?.tipo === 'sprint' && valor.sprintId === sprint.id
					return (
						<label
							key={sprint.id}
							className={classeOpcao(selecionada)}
						>
							<input
								type="radio"
								name={id}
								value={sprint.id}
								checked={selecionada}
								onChange={() =>
									onChange({
										tipo: 'sprint',
										sprintId: sprint.id,
									})
								}
								className="size-4 shrink-0 accent-red"
							/>
							<span className="min-w-0">
								<span className="block break-words font-semibold">
									{sprint.nome}
								</span>
								<span className="block break-words text-xs text-mute">
									{periodoPlanejado(sprint)}
								</span>
							</span>
						</label>
					)
				})}
			</div>
			{erro && (
				<p id={erroId} className="mt-1 text-xs text-state-error">
					{erro}
				</p>
			)}
		</fieldset>
	)
}
