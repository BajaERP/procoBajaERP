import type {
	AlteracaoSprint,
	AtorBacklog,
	ConfirmacaoSprint,
	EntradaEncerramentoSprint,
	EntradaRetiradaSprint,
	FiltrosSprints,
	NovaSprint,
	OpcaoSprint,
	OpcoesSprints,
	PendenciaSprint,
	ResultadoSprint,
	SprintDetalhe,
	SprintsService,
} from './tipos.ts'
import { DEMO_DATA_CHANGED } from '../equipe.ts'
import { DEMO_MODE } from '../demoMode.ts'
import { DEMO_SESSION_KEY } from '../demoStorage.ts'
import { DEMO_BACKLOG_CHANGED } from './backlog.ts'
import { DEMO_QUADRO_CHANGED } from './quadro.ts'
import { apiSprintsService } from './apiSprints.ts'
import { DEMO_INDICACOES_CHANGED } from './indicacoes.ts'

export const DEMO_SPRINTS_CHANGED = 'proco.demo.atividades.sprints.changed'

// A sessão demo é registrada pela página para que as capacidades reflitam
// imediatamente a identidade atual, antes de o armazenamento ser atualizado.
let atorRegistrado: AtorBacklog | null = null

export function registrarAtorSprints(ator: AtorBacklog | null) {
	atorRegistrado = ator
}

async function mockStore() {
	const { obterBacklogStoreDemo } =
		await import('../../mocks/atividades/backlogStore')
	return obterBacklogStoreDemo()
}

function lerIdentidadeDaSessao(): string | null {
	try {
		const raw = window.localStorage.getItem(DEMO_SESSION_KEY)
		if (!raw) return null
		const parsed: unknown = JSON.parse(raw)
		if (
			parsed &&
			typeof parsed === 'object' &&
			'id' in parsed &&
			typeof parsed.id === 'string'
		)
			return parsed.id
	} catch {
		// A sessão demonstrativa pode estar indisponível.
	}
	return null
}

async function atorDemo(): Promise<AtorBacklog | null> {
	if (atorRegistrado) return atorRegistrado
	const sessaoId = lerIdentidadeDaSessao()
	try {
		const { createDemoStore } = await import('../../mocks/equipeStore')
		const store = createDemoStore(window.localStorage)
		const identidade = sessaoId
			? store.identity(sessaoId)
			: store.defaultIdentity()
		if (!identidade) return null
		return {
			id: identidade.id,
			perfil: identidade.role,
			subsistemaId: identidade.subsistemaId,
		}
	} catch {
		return null
	}
}

function latencia(): Promise<void> {
	return new Promise((resolve) => setTimeout(resolve, 160))
}

const demoSprintsService: SprintsService = {
	async opcoesSprints(): Promise<OpcoesSprints> {
		await latencia()
		return (await mockStore()).opcoesSprints(await atorDemo())
	},
	async listarSprints(filtros: FiltrosSprints): Promise<OpcaoSprint[]> {
		await latencia()
		return (await mockStore()).listarSprints(await atorDemo(), filtros)
	},
	async obterSprint(value: string): Promise<SprintDetalhe> {
		await latencia()
		return (await mockStore()).obterSprint(await atorDemo(), value)
	},
	async criarSprint(entrada: NovaSprint): Promise<SprintDetalhe> {
		await latencia()
		const sprint = (await mockStore()).criarSprint(
			await atorDemo(),
			entrada,
		)
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		return sprint
	},
	async editarSprint(
		value: string,
		alteracoes: AlteracaoSprint,
	): Promise<SprintDetalhe> {
		await latencia()
		const sprint = (await mockStore()).editarSprint(
			await atorDemo(),
			value,
			alteracoes,
		)
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		return sprint
	},
	async iniciarSprint(
		value: string,
		confirmacao: ConfirmacaoSprint,
	): Promise<SprintDetalhe> {
		await latencia()
		const sprint = (await mockStore()).iniciarSprint(
			await atorDemo(),
			value,
			confirmacao,
		)
		// A Sprint em andamento define o contexto do Quadro.
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		return sprint
	},
	async alocarAtividade(
		sprintId: string,
		atividadeId: string,
	): Promise<SprintDetalhe> {
		await latencia()
		const sprint = (await mockStore()).alocarAtividade(
			await atorDemo(),
			sprintId,
			atividadeId,
		)
		// Alocar tira a Atividade do Backlog e a coloca no Quadro.
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		return sprint
	},
	async listarPendencias(sprintId: string): Promise<PendenciaSprint[]> {
		await latencia()
		return (await mockStore()).listarPendencias(await atorDemo(), sprintId)
	},
	async retirarAtividade(
		sprintId: string,
		atividadeId: string,
		entrada: EntradaRetiradaSprint,
	): Promise<SprintDetalhe> {
		await latencia()
		const sprint = (await mockStore()).retirarAtividade(
			await atorDemo(),
			sprintId,
			atividadeId,
			entrada,
		)
		// Retirar move a Atividade para o Backlog ou para outra Sprint.
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		return sprint
	},
	async encerrarSprint(
		sprintId: string,
		entrada: EntradaEncerramentoSprint,
	): Promise<ResultadoSprint> {
		await latencia()
		const resultado = (await mockStore()).encerrarSprint(
			await atorDemo(),
			sprintId,
			entrada,
		)
		// Encerrar grava o resultado e move todas as pendências de destino.
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		return resultado
	},
	async obterResultado(sprintId: string): Promise<ResultadoSprint> {
		await latencia()
		return (await mockStore()).obterResultado(await atorDemo(), sprintId)
	},
	async simularFalhaNaProximaConsulta() {
		;(await mockStore()).simularFalhaNaProximaConsulta()
	},
	async restaurarDadosDemo() {
		;(await mockStore()).restaurar()
		window.dispatchEvent(new Event(DEMO_DATA_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		window.dispatchEvent(new Event(DEMO_SPRINTS_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
	},
}

export const sprintsService: SprintsService = DEMO_MODE
	? demoSprintsService
	: apiSprintsService
