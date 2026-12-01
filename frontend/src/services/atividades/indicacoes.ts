import type {
	AtorBacklog,
	FiltrosIndicacoes,
	Indicacao,
	IndicacoesService,
	OpcoesIndicacoes,
} from './tipos.ts'
import { DEMO_DATA_CHANGED } from '../equipe.ts'
import { DEMO_MODE } from '../demoMode.ts'
import { DEMO_SESSION_KEY } from '../demoStorage.ts'
import { apiIndicacoesService } from './apiIndicacoes.ts'

export const DEMO_INDICACOES_CHANGED =
	'proco.demo.atividades.indicacoes.changed'

// A sessão demo é registrada pela página para que as capacidades reflitam
// imediatamente a identidade atual, antes de o armazenamento ser atualizado.
let atorRegistrado: AtorBacklog | null = null

export function registrarAtorIndicacoes(ator: AtorBacklog | null) {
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

const demoIndicacoesService: IndicacoesService = {
	async opcoesIndicacoes(): Promise<OpcoesIndicacoes> {
		await latencia()
		return (await mockStore()).opcoesIndicacoes(await atorDemo())
	},
	async listarIndicacoes(filtros: FiltrosIndicacoes): Promise<Indicacao[]> {
		await latencia()
		return (await mockStore()).listarIndicacoes(await atorDemo(), filtros)
	},
	async simularFalhaNaProximaConsulta() {
		;(await mockStore()).simularFalhaNaProximaConsulta()
	},
	async restaurarDadosDemo() {
		;(await mockStore()).restaurar()
		// As indicações são derivadas: restaurar a semente muda todas as listas.
		window.dispatchEvent(new Event(DEMO_DATA_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
	},
}

export const indicacoesService: IndicacoesService = DEMO_MODE
	? demoIndicacoesService
	: apiIndicacoesService
