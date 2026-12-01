import type { UserRole } from '../../contexts/AuthContext'

export type Estimativa = 1 | 2 | 3 | 5 | 8 | 13 | 21

export const ESTIMATIVAS: readonly Estimativa[] = [1, 2, 3, 5, 8, 13, 21]

export type Prioridade = 'BAIXA' | 'MEDIA' | 'ALTA' | 'URGENTE'

export const PRIORIDADES: readonly Prioridade[] = [
	'BAIXA',
	'MEDIA',
	'ALTA',
	'URGENTE',
]

export interface CapacidadesBacklog {
	consultar: boolean
	criar: boolean
	editar: boolean
	arquivar: boolean
}

export interface CapacidadesAtividade {
	editar: boolean
	arquivar: boolean
}

export interface OpcaoResumo {
	id: string
	nome: string
}

export interface OpcaoPessoa extends OpcaoResumo {
	subsistemaId: string | null
	ativo: boolean
}

export interface EscopoOpcoes {
	subsistemas: OpcaoResumo[]
	responsaveis: OpcaoPessoa[]
}

export interface FiltrosBacklog {
	busca?: string
	subsistemaId?: string
	responsavelId?: string
	incluirArquivadas?: boolean
}

export interface ArquivamentoAtividade {
	motivo: string
	autorId: string
	autorNome: string
	em: string
}

export interface Atividade {
	id: string
	titulo: string
	descricao?: string
	subsistemaIds: string[]
	responsaveis: OpcaoPessoa[]
	prazo: string | null
	prioridade: Prioridade
	estimativa: Estimativa | null
	arquivada: boolean
	arquivamento?: ArquivamentoAtividade | null
	criadaEm: string
	atualizadaEm: string
}

export interface OpcoesBacklog {
	capacidades: CapacidadesBacklog
	/** Filtros, leitura e detalhe. */
	consulta: EscopoOpcoes
	/** `null` quando `capacidades.criar` é falso. */
	criacao: EscopoOpcoes | null
}

export interface NovaAtividade {
	titulo: string
	descricao?: string | null
	subsistemaIds: string[]
	responsavelIds?: string[]
	prazo?: string | null
	prioridade?: Prioridade | null
	estimativa?: Estimativa | null
}

export interface AlteracaoAtividade {
	titulo?: string
	descricao?: string | null
	subsistemaIds?: string[]
	responsavelIds?: string[]
	prazo?: string | null
	prioridade?: Prioridade | null
	estimativa?: Estimativa | null
}

export type CamposAtividade =
	| 'titulo'
	| 'descricao'
	| 'subsistemaIds'
	| 'responsavelIds'
	| 'prazo'
	| 'prioridade'
	| 'estimativa'

export type ErrosAtividade = Partial<Record<CamposAtividade | 'motivo', string>>

export interface AtorBacklog {
	id: string
	perfil: UserRole
	subsistemaId: string | null
}

export interface BacklogService {
	opcoes(): Promise<OpcoesBacklog>
	capacidadesDaAtividade(atividadeId: string): Promise<CapacidadesAtividade>
	opcoesEdicao(atividadeId: string): Promise<EscopoOpcoes>
	listar(filtros: FiltrosBacklog): Promise<Atividade[]>
	obter(id: string): Promise<Atividade>
	criar(entrada: NovaAtividade): Promise<Atividade>
	editar(id: string, alteracoes: AlteracaoAtividade): Promise<Atividade>
	arquivar(id: string, motivo: string): Promise<void>
	simularFalhaNaProximaConsulta?(): void | Promise<void>
	restaurarDadosDemo?(): void | Promise<void>
}
