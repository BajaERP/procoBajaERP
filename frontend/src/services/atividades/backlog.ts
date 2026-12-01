import type {
	Atividade,
	AtorBacklog,
	BacklogService,
	FiltrosBacklog,
	NovaAtividade,
} from './tipos.ts'
import { DEMO_DATA_CHANGED } from '../equipe.ts'
import { DEMO_MODE } from '../demoMode.ts'
import { DEMO_SESSION_KEY } from '../demoStorage.ts'
import { apiBacklogService } from './apiBacklog.ts'
import { DEMO_INDICACOES_CHANGED } from './indicacoes.ts'

export const DEMO_BACKLOG_CHANGED = 'proco.demo.atividades.backlog.changed'

// A sessão demo é registrada pela aplicação para que as capacidades reflitam
// imediatamente a identidade atual, antes de o armazenamento ser atualizado.
let atorRegistrado: AtorBacklog | null = null

export function registrarAtorBacklog(ator: AtorBacklog | null) {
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

const demoBacklogService: BacklogService = {
	async opcoes() {
		await latencia()
		return (await mockStore()).opcoes(await atorDemo())
	},
	async capacidadesDaAtividade(atividadeId: string) {
		await latencia()
		return (await mockStore()).capacidadesDaAtividade(
			await atorDemo(),
			atividadeId,
		)
	},
	async opcoesEdicao(atividadeId: string) {
		await latencia()
		return (await mockStore()).opcoesEdicao(await atorDemo(), atividadeId)
	},
	async listar(filtros: FiltrosBacklog): Promise<Atividade[]> {
		await latencia()
		return (await mockStore()).listar(await atorDemo(), filtros)
	},
	async obter(value: string): Promise<Atividade> {
		await latencia()
		return (await mockStore()).obter(await atorDemo(), value)
	},
	async criar(entrada: NovaAtividade): Promise<Atividade> {
		await latencia()
		const atividade = (await mockStore()).criar(await atorDemo(), entrada)
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		return atividade
	},
	async editar(value: string, alteracoes): Promise<Atividade> {
		await latencia()
		const atividade = (await mockStore()).editar(
			await atorDemo(),
			value,
			alteracoes,
		)
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		return atividade
	},
	async arquivar(value: string, motivo: string) {
		await latencia()
		;(await mockStore()).arquivar(await atorDemo(), value, motivo)
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
	},
	async simularFalhaNaProximaConsulta() {
		;(await mockStore()).simularFalhaNaProximaConsulta()
	},
	async restaurarDadosDemo() {
		;(await mockStore()).restaurar()
		// A restauração repõe o backlog e avisa os ouvintes da demonstração,
		// que recarregam os dados derivados da equipe.
		window.dispatchEvent(new Event(DEMO_DATA_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
	},
}

export const backlogService: BacklogService = DEMO_MODE
	? demoBacklogService
	: apiBacklogService
