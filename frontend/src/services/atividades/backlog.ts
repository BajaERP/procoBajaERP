import type {
	Atividade,
	AtorBacklog,
	BacklogService,
	FiltrosBacklog,
	NovaAtividade,
} from './tipos.ts'
import { DEMO_MODE } from '../demoMode.ts'
import { DEMO_SESSION_KEY } from '../demoStorage.ts'
import { apiBacklogService } from './apiBacklog.ts'

export const DEMO_BACKLOG_CHANGED = 'proco.demo.atividades.backlog.changed'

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
	const sessaoId = lerIdentidadeDaSessao()
	if (!sessaoId) return null
	try {
		const { createDemoStore } = await import('../../mocks/equipeStore')
		const identidade = createDemoStore(window.localStorage).identity(
			sessaoId,
		)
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
		return atividade
	},
	async arquivar(value: string, motivo: string) {
		await latencia()
		;(await mockStore()).arquivar(await atorDemo(), value, motivo)
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
	},
	async simularFalhaNaProximaConsulta() {
		;(await mockStore()).simularFalhaNaProximaConsulta()
	},
	async restaurarDadosDemo() {
		;(await mockStore()).restaurar()
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
	},
}

export const backlogService: BacklogService = DEMO_MODE
	? demoBacklogService
	: apiBacklogService
