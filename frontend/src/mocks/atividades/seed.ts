import type {
	ContextoRegistroAndamento,
	DestinoPendencia,
	EstadoAtividade,
	Estimativa,
	Prioridade,
	ResultadoAlocacao,
	SituacaoSprint,
} from '../../services/atividades/tipos.ts'
import type { Integrante, SubsistemaDemo } from '../../services/equipeTypes.ts'
import { createDemoStore } from '../equipeStore.ts'

export interface FonteEquipeBacklog {
	subsistemas: Pick<SubsistemaDemo, 'id' | 'nome' | 'ativo'>[]
	integrantes: Pick<
		Integrante,
		'id' | 'nome' | 'perfil' | 'subsistemaId' | 'ativo'
	>[]
}

/**
 * Registro interno do backlog demonstrativo. Os nomes dos responsáveis são
 * resolvidos na leitura para que a situação `ativo` acompanhe a equipe; o
 * autor do arquivamento é congelado no momento da ação.
 */
export interface ArquivamentoArmazenado {
	motivo: string
	autorId: string
	autorNome: string
	em: string
}

export interface AtividadeArmazenada {
	id: string
	titulo: string
	descricao?: string
	subsistemaIds: string[]
	responsavelIds: string[]
	prazo: string | null
	prioridade: Prioridade
	estimativa: Estimativa | null
	arquivada: boolean
	arquivamento?: ArquivamentoArmazenado | null
	estado: EstadoAtividade
	historico: RegistroArmazenado[]
	/** Alocação vigente, quando a Atividade saiu do Backlog. */
	alocacaoId?: string | null
	criadaEm: string
	atualizadaEm: string
}

/** Registro de andamento congelado no store demonstrativo. */
export interface RegistroArmazenado {
	id: string
	de: EstadoAtividade | null
	para: EstadoAtividade
	motivo?: string
	autorId: string
	autorNome: string
	em: string
	contexto: ContextoRegistroAndamento
	resultado?: ResultadoAlocacao
	destino?: DestinoPendencia
}

/** Sprint do store demonstrativo. O ciclo completo pertence à issue #98. */
export interface SprintArmazenada {
	id: string
	nome: string
	objetivo?: string | null
	situacao: SituacaoSprint
	inicioPlanejado: string
	fimPlanejado: string
	inicioEfetivo?: string | null
	fimEfetivo?: string | null
}

/** Encerramento de uma Alocação: retirada ou encerramento da Sprint. */
export interface FechamentoAlocacao {
	/** Instante ISO completo. */
	em: string
	estadoNoMomento: EstadoAtividade
	prazo: string | null
	motivo: string | null
	autorId: string
	autorNome: string
	contexto: 'retirada-sprint' | 'encerramento-sprint'
	/** Destino decidido; ausente apenas em registros históricos legados. */
	destino?: DestinoPendencia
}

/** Vínculo entre Atividade e Sprint. Uma única Alocação vigente por Atividade. */
export interface AlocacaoArmazenada {
	id: string
	atividadeId: string
	sprintId: string
	resultado?: ResultadoAlocacao
	/** Presente quando a Alocação deixou de ser vigente. */
	fechamento?: FechamentoAlocacao
}

export interface QuadroArmazenado {
	atividades: AtividadeArmazenada[]
	sprints: SprintArmazenada[]
	alocacoes: AlocacaoArmazenada[]
}

export function fonteEquipeDemo(): FonteEquipeBacklog {
	const store = createDemoStore(window.localStorage)
	const dados = store.data()
	return {
		subsistemas: dados.subsistemas,
		integrantes: dados.integrantes,
	}
}

export function criarSeedBacklog(
	fonte: FonteEquipeBacklog,
): AtividadeArmazenada[] {
	const subsistemaExiste = (id: string) =>
		fonte.subsistemas.some((item) => item.id === id)
	const pessoaAtiva = (id: string) =>
		fonte.integrantes.some((item) => item.id === id && item.ativo)
	const nomeDaPessoa = (id: string) =>
		fonte.integrantes.find((item) => item.id === id)?.nome ?? id
	const subsistemas = (...ids: string[]) => ids.filter(subsistemaExiste)
	const responsaveis = (...ids: string[]) => ids.filter(pessoaAtiva)
	const arquivamento = (autorId: string, motivo: string, em: string) => ({
		motivo,
		autorId,
		autorNome: nomeDaPessoa(autorId),
		em,
	})

	const atividades: Omit<
		AtividadeArmazenada,
		'estado' | 'historico' | 'alocacaoId' | 'prioridade'
	>[] = [
		{
			id: 'atv-suspensao-dianteira',
			titulo: 'Revisar geometria da suspensão dianteira',
			descricao:
				'Conferir pontos de fixação, folgas e alinhamento antes da montagem final.',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('diego', 'elisa'),
			prazo: '2026-12-12',
			estimativa: 8,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-12T13:10:00.000Z',
			atualizadaEm: '2026-11-28T17:20:00.000Z',
		},
		{
			id: 'atv-carenagem-compartilhada',
			titulo: 'Integrar carenagem aerodinâmica ao chassi',
			descricao:
				'Atividade compartilhada entre Chassi e Projeto para alinhar fixações e acabamento.',
			subsistemaIds: subsistemas('chassi', 'projeto'),
			responsavelIds: responsaveis('isabela', 'elisa'),
			prazo: '2026-12-19',
			estimativa: 13,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-14T11:05:00.000Z',
			atualizadaEm: '2026-11-26T18:40:00.000Z',
		},
		{
			id: 'atv-chicote-externo',
			titulo: 'Validar chicote elétrico do protótipo',
			descricao:
				'Elisa, do Chassi, acompanha a validação conduzida pela Elétrica.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('elisa'),
			prazo: '2026-12-10',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-18T09:30:00.000Z',
			atualizadaEm: '2026-11-27T14:15:00.000Z',
		},
		{
			id: 'atv-fornecedores-parafusos',
			titulo: 'Mapear fornecedores de parafusos',
			descricao:
				'Atividade sem prazo, estimativa ou responsável definidos no Backlog.',
			subsistemaIds: subsistemas('projeto'),
			responsavelIds: [],
			prazo: null,
			estimativa: null,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-20T16:45:00.000Z',
			atualizadaEm: '2026-11-20T16:45:00.000Z',
		},
		{
			id: 'atv-bateria-antiga',
			titulo: 'Substituir bateria do protótipo anterior',
			descricao: 'Registro mantido apenas no histórico do Backlog.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('gabriel'),
			prazo: '2026-11-20',
			estimativa: 2,
			arquivada: true,
			arquivamento: arquivamento(
				'ana',
				'Peça descontinuada pelo fornecedor.',
				'2026-11-22T14:05:00.000Z',
			),
			criadaEm: '2026-11-05T10:00:00.000Z',
			atualizadaEm: '2026-11-22T14:05:00.000Z',
		},
		{
			id: 'atv-freio-estacionamento',
			titulo: 'Dimensionar freio de estacionamento',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('diego'),
			prazo: '2026-12-05',
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-08T12:20:00.000Z',
			atualizadaEm: '2026-11-25T19:00:00.000Z',
		},
		{
			id: 'atv-documentacao-eletrica',
			titulo: 'Atualizar diagramas elétricos',
			descricao:
				'Elétrica e Projeto revisam juntos os diagramas antes da entrega.',
			subsistemaIds: subsistemas('eletrica', 'projeto'),
			responsavelIds: responsaveis('helena', 'isabela'),
			prazo: null,
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-21T08:50:00.000Z',
			atualizadaEm: '2026-11-29T10:30:00.000Z',
		},
		{
			id: 'atv-calibrar-sensores',
			titulo: 'Calibrar sensores de aquisição',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('helena'),
			prazo: null,
			estimativa: 2,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-23T15:10:00.000Z',
			atualizadaEm: '2026-11-23T15:10:00.000Z',
		},
		{
			id: 'atv-cronograma-testes',
			titulo: 'Organizar cronograma de testes',
			subsistemaIds: subsistemas('projeto'),
			responsavelIds: responsaveis('isabela'),
			prazo: '2026-12-15',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-16T09:00:00.000Z',
			atualizadaEm: '2026-11-24T11:25:00.000Z',
		},
		{
			id: 'atv-pintura-carenagem',
			titulo: 'Aprovar pintura da carenagem',
			subsistemaIds: subsistemas('chassi', 'projeto'),
			responsavelIds: responsaveis('isabela'),
			prazo: null,
			estimativa: 1,
			arquivada: true,
			arquivamento: arquivamento(
				'bruno',
				'Escopo absorvido pela atividade de integração.',
				'2026-11-18T16:40:00.000Z',
			),
			criadaEm: '2026-11-02T14:00:00.000Z',
			atualizadaEm: '2026-11-18T16:40:00.000Z',
		},
		{
			id: 'atv-sprint-mapa-fixacoes',
			titulo: 'Mapear pontos de fixação do subchassi',
			descricao:
				'Levantamento pronto para a Sprint 2026.3, com prazo, estimativa e responsável.',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('diego'),
			prazo: '2026-12-11',
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-26T10:20:00.000Z',
			atualizadaEm: '2026-11-29T16:05:00.000Z',
		},
		{
			id: 'atv-sprint-homologar-sensores',
			titulo: 'Homologar sensores de temperatura',
			descricao:
				'Pronta para alocar na Sprint 2026.3 e concluir antes do fim do período.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('helena'),
			prazo: '2026-12-09',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-25T11:40:00.000Z',
			atualizadaEm: '2026-11-28T13:25:00.000Z',
		},
		{
			id: 'atv-sprint-embreagem',
			titulo: 'Definir relação da embreagem',
			descricao:
				'Sem Responsável ativo: a Alocação é recusada até a reatribuição.',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: [],
			prazo: '2026-12-18',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-27T09:15:00.000Z',
			atualizadaEm: '2026-11-27T09:15:00.000Z',
		},
		{
			id: 'atv-sprint-orcamento-rodas',
			titulo: 'Levantar orçamento de rodas',
			descricao:
				'Sem estimativa de esforço: a Alocação é recusada até o preenchimento.',
			subsistemaIds: subsistemas('projeto'),
			responsavelIds: responsaveis('isabela'),
			prazo: '2026-12-16',
			estimativa: null,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-24T14:30:00.000Z',
			atualizadaEm: '2026-11-24T14:30:00.000Z',
		},
		{
			id: 'atv-sprint-cronograma-fabricacao',
			titulo: 'Revisar cronograma de fabricação',
			descricao:
				'Candidata à Sprint 2026.4, compartilhada entre Projeto e Chassi.',
			subsistemaIds: subsistemas('projeto', 'chassi'),
			responsavelIds: responsaveis('isabela', 'diego'),
			prazo: '2027-01-15',
			estimativa: 8,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-29T08:00:00.000Z',
			atualizadaEm: '2026-11-30T17:45:00.000Z',
		},
	]

	return atividades
		.filter((atividade) => atividade.subsistemaIds.length > 0)
		.map((atividade) => ({
			...atividade,
			prioridade: 'MEDIA' as const,
			estado: 'nao-iniciada' as EstadoAtividade,
			historico: [],
			alocacaoId: null,
		}))
}

const SPRINTS_DEMO: SprintArmazenada[] = [
	{
		id: 'spr-2026-1',
		nome: 'Sprint 2026.1',
		situacao: 'encerrada',
		inicioPlanejado: '2026-10-19',
		fimPlanejado: '2026-11-02',
		inicioEfetivo: '2026-10-19T12:00:00.000Z',
		fimEfetivo: '2026-11-02T21:00:00.000Z',
	},
	{
		id: 'spr-2026-2',
		nome: 'Sprint 2026.2',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-16',
		fimPlanejado: '2026-12-01',
		inicioEfetivo: '2026-11-16T12:00:00.000Z',
		fimEfetivo: null,
	},
	{
		id: 'spr-2026-3',
		nome: 'Sprint 2026.3',
		situacao: 'planejada',
		inicioPlanejado: '2026-12-07',
		fimPlanejado: '2026-12-21',
		inicioEfetivo: null,
		fimEfetivo: null,
	},
	{
		id: 'spr-2026-4',
		nome: 'Sprint 2026.4',
		situacao: 'planejada',
		inicioPlanejado: '2027-01-04',
		fimPlanejado: '2027-01-18',
		inicioEfetivo: null,
		fimEfetivo: null,
	},
]

/**
 * Atividades já alocadas, que saem do Backlog e alimentam o Quadro. A
 * distribuição cobre os quatro estados, uma Atividade compartilhada, um
 * responsável de fora dos subsistemas e o resultado preservado de uma Sprint
 * encerrada.
 */
function atividadesDoQuadro(fonte: FonteEquipeBacklog): AtividadeArmazenada[] {
	const subsistemaExiste = (id: string) =>
		fonte.subsistemas.some((item) => item.id === id)
	const pessoaAtiva = (id: string) =>
		fonte.integrantes.some((item) => item.id === id && item.ativo)
	const nomeDaPessoa = (id: string) =>
		fonte.integrantes.find((item) => item.id === id)?.nome ?? id
	const subsistemas = (...ids: string[]) => ids.filter(subsistemaExiste)
	const responsaveis = (...ids: string[]) => ids.filter(pessoaAtiva)
	const registro = (
		id: string,
		autorId: string,
		de: EstadoAtividade | null,
		para: EstadoAtividade,
		em: string,
		extras: {
			motivo?: string
			contexto?: ContextoRegistroAndamento
			resultado?: ResultadoAlocacao
		} = {},
	): RegistroArmazenado => ({
		id,
		de,
		para,
		autorId,
		autorNome: nomeDaPessoa(autorId),
		em,
		contexto: extras.contexto ?? 'quadro',
		...(extras.motivo ? { motivo: extras.motivo } : {}),
		...(extras.resultado ? { resultado: extras.resultado } : {}),
	})

	const atividades: Omit<AtividadeArmazenada, 'prioridade'>[] = [
		{
			id: 'atv-quadro-suspensao',
			titulo: 'Montar suspensão dianteira',
			descricao:
				'Montagem inicial da suspensão dianteira para a primeira bateria de testes.',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('elisa'),
			prazo: '2026-11-27',
			estimativa: 8,
			arquivada: false,
			arquivamento: null,
			estado: 'nao-iniciada',
			historico: [],
			alocacaoId: 'aloc-spr-2026-2-suspensao',
			criadaEm: '2026-11-12T13:10:00.000Z',
			atualizadaEm: '2026-11-16T12:00:00.000Z',
		},
		{
			id: 'atv-quadro-carenagem',
			titulo: 'Fixar carenagem aerodinâmica',
			descricao:
				'Atividade compartilhada entre Chassi e Projeto para alinhar fixações.',
			subsistemaIds: subsistemas('chassi', 'projeto'),
			responsavelIds: responsaveis('diego', 'isabela'),
			prazo: '2026-11-30',
			estimativa: 13,
			arquivada: false,
			arquivamento: null,
			estado: 'em-andamento',
			historico: [
				registro(
					'reg-carenagem-inicio',
					'diego',
					'nao-iniciada',
					'em-andamento',
					'2026-11-18T13:00:00.000Z',
				),
			],
			alocacaoId: 'aloc-spr-2026-2-carenagem',
			criadaEm: '2026-11-14T11:05:00.000Z',
			atualizadaEm: '2026-11-18T13:00:00.000Z',
		},
		{
			id: 'atv-quadro-chicote',
			titulo: 'Revisar chicote do painel',
			descricao:
				'Elisa, do Chassi, acompanha a revisão conduzida pela Elétrica.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('elisa'),
			prazo: '2026-11-25',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			estado: 'pausada',
			historico: [
				registro(
					'reg-chicote-inicio',
					'gabriel',
					'nao-iniciada',
					'em-andamento',
					'2026-11-19T12:30:00.000Z',
				),
				registro(
					'reg-chicote-pausa',
					'elisa',
					'em-andamento',
					'pausada',
					'2026-11-21T18:10:00.000Z',
				),
			],
			alocacaoId: 'aloc-spr-2026-2-chicote',
			criadaEm: '2026-11-18T09:30:00.000Z',
			atualizadaEm: '2026-11-21T18:10:00.000Z',
		},
		{
			id: 'atv-quadro-freio',
			titulo: 'Dimensionar freio de estacionamento',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('diego'),
			prazo: '2026-11-21',
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			estado: 'concluida',
			historico: [
				registro(
					'reg-freio-inicio',
					'diego',
					'nao-iniciada',
					'em-andamento',
					'2026-11-17T12:00:00.000Z',
				),
				registro(
					'reg-freio-conclusao',
					'diego',
					'em-andamento',
					'concluida',
					'2026-11-20T19:40:00.000Z',
				),
			],
			alocacaoId: 'aloc-spr-2026-2-freio',
			criadaEm: '2026-11-08T12:20:00.000Z',
			atualizadaEm: '2026-11-20T19:40:00.000Z',
		},
		{
			id: 'atv-quadro-bancada',
			titulo: 'Montar bancada de testes',
			descricao:
				'Bancada compartilhada entre Projeto e Elétrica para validar sensores.',
			subsistemaIds: subsistemas('projeto', 'eletrica'),
			responsavelIds: responsaveis('isabela', 'helena'),
			prazo: '2026-12-04',
			estimativa: 8,
			arquivada: false,
			arquivamento: null,
			estado: 'pausada',
			historico: [
				registro(
					'reg-bancada-inicio',
					'isabela',
					'nao-iniciada',
					'em-andamento',
					'2026-11-20T12:00:00.000Z',
				),
				registro(
					'reg-bancada-pausa',
					'helena',
					'em-andamento',
					'pausada',
					'2026-11-24T20:15:00.000Z',
				),
			],
			alocacaoId: 'aloc-spr-2026-2-bancada',
			criadaEm: '2026-11-16T15:40:00.000Z',
			atualizadaEm: '2026-11-24T20:15:00.000Z',
		},
		{
			id: 'atv-quadro-telemetria',
			titulo: 'Instalar telemetria no protótipo',
			descricao:
				'Alocada na Sprint, perdeu o último responsável ativo e precisa ser reatribuída.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: [],
			prazo: '2026-12-08',
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			estado: 'nao-iniciada',
			historico: [],
			alocacaoId: 'aloc-spr-2026-2-telemetria',
			criadaEm: '2026-11-17T09:15:00.000Z',
			atualizadaEm: '2026-11-17T09:15:00.000Z',
		},
		{
			id: 'atv-quadro-bateria',
			titulo: 'Substituir bateria principal',
			descricao:
				'Pendência da Sprint encerrada, preservada no Quadro com o resultado original.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('gabriel'),
			prazo: '2026-10-30',
			estimativa: 2,
			arquivada: false,
			arquivamento: null,
			estado: 'pausada',
			historico: [
				registro(
					'reg-bateria-inicio',
					'gabriel',
					'nao-iniciada',
					'em-andamento',
					'2026-10-20T13:20:00.000Z',
				),
				registro(
					'reg-bateria-encerramento',
					'bruno',
					'pausada',
					'pausada',
					'2026-11-02T21:05:00.000Z',
					{
						motivo: 'Sprint encerrada com a atividade pendente.',
						contexto: 'encerramento-sprint',
						resultado: 'nao-concluida',
					},
				),
			],
			alocacaoId: 'aloc-spr-2026-1-bateria',
			criadaEm: '2026-10-14T10:00:00.000Z',
			atualizadaEm: '2026-11-02T21:05:00.000Z',
		},
	]
	return atividades.map((atividade) => ({
		...atividade,
		prioridade: 'MEDIA',
	}))
}

/**
 * Alocações da demonstração. As fechadas preservam o resultado e o fechamento
 * (autor, motivo, estado, prazo e destino), inclusive as retiradas anteriores.
 */
function alocacoesDemo(fonte: FonteEquipeBacklog): AlocacaoArmazenada[] {
	const nomeDaPessoa = (id: string) =>
		fonte.integrantes.find((item) => item.id === id)?.nome ?? id
	return [
		{
			id: 'aloc-spr-2026-2-suspensao',
			atividadeId: 'atv-quadro-suspensao',
			sprintId: 'spr-2026-2',
		},
		{
			id: 'aloc-spr-2026-2-carenagem',
			atividadeId: 'atv-quadro-carenagem',
			sprintId: 'spr-2026-2',
		},
		{
			id: 'aloc-spr-2026-2-chicote',
			atividadeId: 'atv-quadro-chicote',
			sprintId: 'spr-2026-2',
		},
		{
			id: 'aloc-spr-2026-2-freio',
			atividadeId: 'atv-quadro-freio',
			sprintId: 'spr-2026-2',
		},
		{
			id: 'aloc-spr-2026-2-bancada',
			atividadeId: 'atv-quadro-bancada',
			sprintId: 'spr-2026-2',
		},
		{
			id: 'aloc-spr-2026-2-telemetria',
			atividadeId: 'atv-quadro-telemetria',
			sprintId: 'spr-2026-2',
		},
		{
			id: 'aloc-spr-2026-1-bateria',
			atividadeId: 'atv-quadro-bateria',
			sprintId: 'spr-2026-1',
			resultado: 'nao-concluida',
			fechamento: {
				em: '2026-11-02T21:05:00.000Z',
				estadoNoMomento: 'pausada',
				prazo: '2026-10-30',
				motivo: 'Sprint encerrada com a atividade pendente.',
				autorId: 'bruno',
				autorNome: nomeDaPessoa('bruno'),
				contexto: 'encerramento-sprint',
			},
		},
		{
			// Retirada passada: a bancada saiu da Sprint 2026.1 para a 2026.2,
			// preservando origem, estado e prazo. Alimenta o resultado histórico.
			id: 'aloc-spr-2026-1-bancada',
			atividadeId: 'atv-quadro-bancada',
			sprintId: 'spr-2026-1',
			resultado: 'nao-concluida',
			fechamento: {
				em: '2026-10-29T18:40:00.000Z',
				estadoNoMomento: 'nao-iniciada',
				prazo: '2026-12-04',
				motivo: 'Frente adiada para a Sprint 2026.2.',
				autorId: 'bruno',
				autorNome: nomeDaPessoa('bruno'),
				contexto: 'retirada-sprint',
				destino: { tipo: 'sprint', sprintId: 'spr-2026-2' },
			},
		},
		{
			// Retirada passada da própria Sprint em andamento: o cronograma
			// voltou ao Backlog e aparece separado de "não concluída".
			id: 'aloc-spr-2026-2-cronograma-testes',
			atividadeId: 'atv-cronograma-testes',
			sprintId: 'spr-2026-2',
			resultado: 'nao-concluida',
			fechamento: {
				em: '2026-11-25T17:10:00.000Z',
				estadoNoMomento: 'nao-iniciada',
				prazo: '2026-12-15',
				motivo: 'Retirada para revisar o escopo antes de retomar.',
				autorId: 'bruno',
				autorNome: nomeDaPessoa('bruno'),
				contexto: 'retirada-sprint',
				destino: { tipo: 'backlog' },
			},
		},
	]
}

/** Semente única do módulo: Backlog, Quadro, Sprints e Alocações. */
export function criarSeedQuadro(fonte: FonteEquipeBacklog): QuadroArmazenado {
	const nomeDaPessoa = (id: string) =>
		fonte.integrantes.find((item) => item.id === id)?.nome ?? id
	const retirada = (
		atividadeId: string,
		motivo: string,
		em: string,
		destino: DestinoPendencia,
	): RegistroArmazenado => ({
		id: `reg-${atividadeId}-retirada`,
		de: 'nao-iniciada',
		para: 'nao-iniciada',
		motivo,
		autorId: 'bruno',
		autorNome: nomeDaPessoa('bruno'),
		em,
		contexto: 'retirada-sprint',
		resultado: 'nao-concluida',
		destino,
	})
	const atividades = [
		...criarSeedBacklog(fonte),
		...atividadesDoQuadro(fonte),
	].map((atividade) => {
		if (atividade.id === 'atv-cronograma-testes')
			return {
				...atividade,
				historico: [
					retirada(
						atividade.id,
						'Retirada para revisar o escopo antes de retomar.',
						'2026-11-25T17:10:00.000Z',
						{ tipo: 'backlog' },
					),
				],
			}
		if (atividade.id === 'atv-quadro-bancada')
			return {
				...atividade,
				historico: [
					retirada(
						atividade.id,
						'Frente adiada para a Sprint 2026.2.',
						'2026-10-29T18:40:00.000Z',
						{ tipo: 'sprint', sprintId: 'spr-2026-2' },
					),
					...atividade.historico,
				],
			}
		return atividade
	})
	const alocacoes = alocacoesDemo(fonte)
	const ids = new Set(atividades.map((item) => item.id))
	return {
		atividades,
		sprints: SPRINTS_DEMO.map((sprint) => ({ ...sprint })),
		alocacoes: alocacoes
			.filter(
				(alocacao) =>
					ids.has(alocacao.atividadeId) &&
					SPRINTS_DEMO.some(
						(sprint) => sprint.id === alocacao.sprintId,
					),
			)
			.map((alocacao) => ({ ...alocacao })),
	}
}
