import type {
	AtividadeNoQuadro,
	AtorBacklog,
	EstadoAtividade,
	FiltrosQuadro,
	OpcoesQuadro,
	QuadroService,
} from './tipos.ts'
import { DEMO_DATA_CHANGED } from '../equipe.ts'
import { DEMO_MODE } from '../demoMode.ts'
import { DEMO_SESSION_KEY } from '../demoStorage.ts'
import { DEMO_BACKLOG_CHANGED } from './backlog.ts'
import { apiQuadroService } from './apiQuadro.ts'
import { DEMO_INDICACOES_CHANGED } from './indicacoes.ts'

export const DEMO_QUADRO_CHANGED = 'proco.demo.atividades.quadro.changed'

// A sessão demo é registrada pela página para que as capacidades reflitam
// imediatamente a identidade atual, antes de o armazenamento ser atualizado.
let atorRegistrado: AtorBacklog | null = null

export function registrarAtorQuadro(ator: AtorBacklog | null) {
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

const demoQuadroService: QuadroService = {
	async opcoesQuadro(): Promise<OpcoesQuadro> {
		await latencia()
		return (await mockStore()).opcoesQuadro(await atorDemo())
	},
	async listarQuadro(filtros: FiltrosQuadro): Promise<AtividadeNoQuadro[]> {
		await latencia()
		return (await mockStore()).listarQuadro(await atorDemo(), filtros)
	},
	async obterQuadro(value: string): Promise<AtividadeNoQuadro> {
		await latencia()
		return (await mockStore()).obterQuadro(await atorDemo(), value)
	},
	async transicionar(
		value: string,
		para: EstadoAtividade,
		motivo?: string,
	): Promise<AtividadeNoQuadro> {
		await latencia()
		const atividade = (await mockStore()).transicionar(
			await atorDemo(),
			value,
			para,
			motivo,
		)
		// O estado e o histórico vivem no store compartilhado: o Backlog também
		// precisa saber que a Atividade mudou.
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
		return atividade
	},
	async simularFalhaNaProximaConsulta() {
		;(await mockStore()).simularFalhaNaProximaConsulta()
	},
	async restaurarDadosDemo() {
		;(await mockStore()).restaurar()
		window.dispatchEvent(new Event(DEMO_DATA_CHANGED))
		window.dispatchEvent(new Event(DEMO_BACKLOG_CHANGED))
		window.dispatchEvent(new Event(DEMO_QUADRO_CHANGED))
		window.dispatchEvent(new Event(DEMO_INDICACOES_CHANGED))
	},
}

export const quadroService: QuadroService = DEMO_MODE
	? demoQuadroService
	: apiQuadroService
