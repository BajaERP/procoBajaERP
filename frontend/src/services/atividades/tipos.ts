import type { UserRole } from '../../contexts/AuthContext'

export type Estimativa = 1 | 2 | 3 | 5 | 8 | 13 | 21

export type Prioridade = 'BAIXA' | 'MEDIA' | 'ALTA' | 'URGENTE'

export const PRIORIDADES: readonly Prioridade[] = [
	'BAIXA',
	'MEDIA',
	'ALTA',
	'URGENTE',
]

export const ESTIMATIVAS: readonly Estimativa[] = [1, 2, 3, 5, 8, 13, 21]

/** Estado de trabalho atual da Atividade no Quadro. */
export type EstadoAtividade =
	'nao-iniciada' | 'em-andamento' | 'pausada' | 'concluida'

export const ESTADOS_ATIVIDADE: readonly EstadoAtividade[] = [
	'nao-iniciada',
	'em-andamento',
	'pausada',
	'concluida',
]

export const ROTULOS_ESTADO: Record<EstadoAtividade, string> = {
	'nao-iniciada': 'Não iniciada',
	'em-andamento': 'Em andamento',
	pausada: 'Pausada',
	concluida: 'Concluída',
}

export type SituacaoSprint = 'planejada' | 'em-andamento' | 'encerrada'

export const SITUACOES_SPRINT: readonly SituacaoSprint[] = [
	'planejada',
	'em-andamento',
	'encerrada',
]

export const ROTULOS_SITUACAO_SPRINT: Record<SituacaoSprint, string> = {
	planejada: 'Planejada',
	'em-andamento': 'Em andamento',
	encerrada: 'Encerrada',
}

/**
 * Sprint mínima para o Quadro e para as telas de Sprints da lane 3.
 * `inicioPlanejado` e `fimPlanejado` são datas ISO (`aaaa-mm-dd`);
 * `inicioEfetivo` e `fimEfetivo` são instantes ISO completos.
 * Duração, alertas e ciclo de vida completo pertencem à issue #98.
 */
export interface Sprint {
	id: string
	nome: string
	objetivo?: string | null
	situacao: SituacaoSprint
	inicioPlanejado: string
	fimPlanejado: string
	inicioEfetivo?: string | null
	fimEfetivo?: string | null
}

/**
 * Resultado histórico de uma Alocação, gravado no encerramento da Sprint.
 * `nao-concluida` não pode ser reescrito pelo Quadro.
 */
export type ResultadoAlocacao = 'concluida' | 'nao-concluida'

/**
 * Vínculo entre uma Atividade e uma Sprint. Uma Atividade tem no máximo uma
 * Alocação vigente; planejamento, retirada e encerramento pertencem às issues
 * #98 e #141.
 */
export interface Alocacao {
	id: string
	atividadeId: string
	sprintId: string
	resultado?: ResultadoAlocacao
}

/**
 * Destino escolhido ao retirar uma Atividade da Sprint ou ao encerrá-la com
 * pendências: volta ao Backlog ou segue para outra Sprint planejada.
 */
export type DestinoPendencia =
	{ tipo: 'backlog' } | { tipo: 'sprint'; sprintId: string }

/**
 * Passagem histórica de uma Atividade por uma Sprint. Preserva a origem, o
 * estado de trabalho e o prazo do momento em que a Alocação foi encerrada,
 * inclusive quando houve retirada. A passagem vigente só aparece depois do
 * encerramento da Alocação.
 */
export interface PassagemAlocacao {
	sprintId: string
	sprintNome: string
	inicioPlanejado: string
	fimPlanejado: string
	estadoNoMomento: EstadoAtividade
	prazo: string | null
	motivo: string | null
	autorNome: string | null
	em: string
	resultado: ResultadoAlocacao | null
	/** Destino persistido no encerramento desta Alocação. */
	destino?: DestinoPendencia | null
}

export type ContextoRegistroAndamento =
	'quadro' | 'retirada-sprint' | 'encerramento-sprint'

/**
 * Entrada do histórico de andamento. `de` é `null` quando a Atividade ainda
 * não tinha estado registrado. No encerramento da Sprint o estado de trabalho
 * é preservado, então `para` repete `de` e `resultado` registra a decisão.
 * `autorNome` é denormalizado para não depender da lista de pessoas ativas.
 */
export interface RegistroAndamento {
	id: string
	de: EstadoAtividade | null
	para: EstadoAtividade
	motivo?: string
	autorId: string
	autorNome: string
	em: string
	contexto: ContextoRegistroAndamento
	resultado?: ResultadoAlocacao
	/** Destino decidido na retirada ou no encerramento da Sprint. */
	destino?: DestinoPendencia
}

export interface CapacidadesBacklog {
	consultar: boolean
	criar: boolean
	editar: boolean
	arquivar: boolean
}

/** Capacidades de planejamento usadas pelo Backlog. */
export interface CapacidadesBacklogAtividade {
	editar: boolean
	arquivar: boolean
}

/** Capacidades completas de uma Atividade concreta. */
export interface CapacidadesAtividade extends CapacidadesBacklogAtividade {
	atualizarAndamento: boolean
	reabrir: boolean
}

/** Capacidades gerais do perfil no Quadro. */
export interface CapacidadesQuadro {
	consultar: boolean
	atualizarAndamento: boolean
	reabrir: boolean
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
	estado: EstadoAtividade
	historico: RegistroAndamento[]
	/** Alocação vigente; `null` quando a Atividade está no Backlog. */
	alocacao: Alocacao | null
	/** Dados da Sprint da Alocação vigente, quando houver. */
	sprint: Sprint | null
	criadaEm: string
	atualizadaEm: string
}

/** Atividade já resolvida para o perfil atual, com as capacidades calculadas. */
export interface AtividadeNoQuadro extends Atividade {
	capacidades: CapacidadesAtividade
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

export type ErrosAtividade = Partial<
	Record<
		CamposAtividade | 'motivo' | 'confirmacao' | 'destino' | CamposSprint,
		string
	>
> & {
	/** Erros por Atividade, usados na retirada e no encerramento. */
	[campo: string]: string | undefined
}

/** Campos de formulário do planejamento de Sprint. */
export type CamposSprint = 'nome' | 'inicioPlanejado' | 'fimPlanejado'

export type ErrosSprint = Partial<
	Record<CamposSprint | 'destino' | 'motivo' | 'confirmacao', string>
> & {
	/** Erros por pendência, chaveados pelo id da Atividade. */
	[campo: string]: string | undefined
}

/** Erros de período: somente as datas planejadas. */
export type ErrosPeriodoSprint = Partial<
	Record<'inicioPlanejado' | 'fimPlanejado', string>
>

export interface AtorBacklog {
	id: string
	perfil: UserRole
	subsistemaId: string | null
}

export interface FiltrosQuadro {
	subsistemaId?: string
	responsavelId?: string
}

export interface OpcoesQuadro {
	capacidades: CapacidadesQuadro
	/** Filtros, leitura e detalhe. */
	consulta: EscopoOpcoes
	/** Sprint em andamento no momento da consulta, quando houver. */
	sprint: Sprint | null
}

export interface QuadroService {
	opcoesQuadro(): Promise<OpcoesQuadro>
	listarQuadro(filtros: FiltrosQuadro): Promise<AtividadeNoQuadro[]>
	obterQuadro(id: string): Promise<AtividadeNoQuadro>
	transicionar(
		id: string,
		para: EstadoAtividade,
		motivo?: string,
	): Promise<AtividadeNoQuadro>
	simularFalhaNaProximaConsulta?(): void | Promise<void>
	restaurarDadosDemo?(): void | Promise<void>
}

export interface BacklogService {
	opcoes(): Promise<OpcoesBacklog>
	capacidadesDaAtividade(
		atividadeId: string,
	): Promise<CapacidadesBacklogAtividade>
	opcoesEdicao(atividadeId: string): Promise<EscopoOpcoes>
	listar(filtros: FiltrosBacklog): Promise<Atividade[]>
	obter(id: string): Promise<Atividade>
	criar(entrada: NovaAtividade): Promise<Atividade>
	editar(id: string, alteracoes: AlteracaoAtividade): Promise<Atividade>
	arquivar(id: string, motivo: string): Promise<void>
	simularFalhaNaProximaConsulta?(): void | Promise<void>
	restaurarDadosDemo?(): void | Promise<void>
}

/** Capacidades do perfil no planejamento de Sprints e na Alocação. */
export interface CapacidadesSprints {
	consultar: boolean
	criar: boolean
	editar: boolean
	iniciar: boolean
	alocar: boolean
	retirar: boolean
	encerrar: boolean
}

export interface FiltrosSprints {
	busca?: string
	situacao?: SituacaoSprint
}

/** Sprint resumida para listagens e seleções, com a contagem de Atividades. */
export interface OpcaoSprint extends Sprint {
	/** Atividades visíveis ao ator e não arquivadas alocadas nesta Sprint. */
	totalAtividades: number
}

/** Sprint com as Atividades alocadas e as capacidades de cada uma. */
export interface SprintDetalhe extends Sprint {
	atividades: AtividadeNoQuadro[]
}

/**
 * Pendência do encerramento: Atividade ainda alocada na Sprint e não
 * concluída. O destino é decidido antes de encerrar.
 */
export interface PendenciaSprint {
	atividade: AtividadeNoQuadro
}

/** Retirada registrada no histórico da Alocação. */
export interface RetiradaPendencia {
	motivo: string
	autorNome: string
	em: string
	destino: DestinoPendencia
}

/**
 * Item do resultado de uma Sprint. `estadoAtual` é o estado de trabalho de
 * hoje; `resultado` é a decisão histórica gravada no encerramento e `retirada`
 * separa a saída voluntária da pendência não concluída.
 */
export interface ItemResultadoSprint {
	atividadeId: string
	titulo: string
	estadoAtual: EstadoAtividade
	resultado: ResultadoAlocacao | null
	retirada: RetiradaPendencia | null
	passagens: PassagemAlocacao[]
	prazo: string | null
	destino: DestinoPendencia | null
}

/**
 * Resultado da Sprint: final quando encerrada, parcial enquanto em andamento.
 */
export interface ResultadoSprint {
	sprint: Sprint
	itens: ItemResultadoSprint[]
}

/** Entrada da retirada de uma Atividade durante a Sprint. */
export interface EntradaRetiradaSprint {
	motivo: string
	destino: DestinoPendencia
}

/** Entrada do encerramento: confirmação e destino de cada pendência. */
export interface EntradaEncerramentoSprint {
	confirmado: boolean
	destinos: Record<string, DestinoPendencia>
}

export interface NovaSprint {
	nome: string
	objetivo?: string | null
	inicioPlanejado: string
	fimPlanejado: string
}

export interface AlteracaoSprint {
	nome?: string
	objetivo?: string | null
	inicioPlanejado?: string
	fimPlanejado?: string
}

/** Confirmação explícita exigida para iniciar uma Sprint. */
export interface ConfirmacaoSprint {
	confirmado: boolean
}

/** Motivo, em pt-BR, que impede a Alocação de uma Atividade. */
export type CampoImpedimentoAlocacao = 'prazo' | 'estimativa' | 'responsavel'

export interface ImpedimentoAlocacao {
	campo: CampoImpedimentoAlocacao
	mensagem: string
}

export interface OpcoesSprints {
	capacidades: CapacidadesSprints
	/** Todas as Sprints, ordenadas para a listagem. */
	sprints: OpcaoSprint[]
	/** Sprints que aceitam Alocação: planejadas e em andamento. */
	disponiveis: OpcaoSprint[]
}

export interface SprintsService {
	opcoesSprints(): Promise<OpcoesSprints>
	listarSprints(filtros: FiltrosSprints): Promise<OpcaoSprint[]>
	obterSprint(id: string): Promise<SprintDetalhe>
	criarSprint(entrada: NovaSprint): Promise<SprintDetalhe>
	editarSprint(
		id: string,
		alteracoes: AlteracaoSprint,
	): Promise<SprintDetalhe>
	iniciarSprint(
		id: string,
		confirmacao: ConfirmacaoSprint,
	): Promise<SprintDetalhe>
	alocarAtividade(
		sprintId: string,
		atividadeId: string,
	): Promise<SprintDetalhe>
	listarPendencias(sprintId: string): Promise<PendenciaSprint[]>
	retirarAtividade(
		sprintId: string,
		atividadeId: string,
		entrada: EntradaRetiradaSprint,
	): Promise<SprintDetalhe>
	encerrarSprint(
		sprintId: string,
		entrada: EntradaEncerramentoSprint,
	): Promise<ResultadoSprint>
	obterResultado(sprintId: string): Promise<ResultadoSprint>
	simularFalhaNaProximaConsulta?(): void | Promise<void>
	restaurarDadosDemo?(): void | Promise<void>
}

/** Indicações de andamento e prazo do módulo de Atividades e Sprints. */
export type TipoIndicacao =
	| 'pouco-progresso'
	| 'atraso'
	| 'data-final'
	| 'transferida'
	| 'sem-responsavel'

export const TIPOS_INDICACAO: readonly TipoIndicacao[] = [
	'pouco-progresso',
	'atraso',
	'data-final',
	'transferida',
	'sem-responsavel',
]

export const ROTULOS_TIPO_INDICACAO: Record<TipoIndicacao, string> = {
	'pouco-progresso': 'Pouco progresso',
	atraso: 'Atraso',
	'data-final': 'Data final',
	transferida: 'Transferida',
	'sem-responsavel': 'Sem responsável ativo',
}

/** 'atraso' é o mais grave; 'informativa' apenas contextualiza. */
export type GravidadeIndicacao = 'atencao' | 'atraso' | 'informativa'

/** Onde a indicação é resolvida na navegação. */
export type ContextoIndicacao = 'quadro' | 'atividade' | 'sprint'

/**
 * Indicação derivada das regras de andamento e prazo. O `id` é estável para
 * que a interface reconciliar a lista sem perder a posição; `titulo` é o
 * rótulo curto do assunto (Atividade ou Sprint) usado na ordenação.
 */
export interface Indicacao {
	id: string
	tipo: TipoIndicacao
	gravidade: GravidadeIndicacao
	contexto: ContextoIndicacao
	/** Mensagem pronta em pt-BR. */
	mensagem: string
	titulo?: string
	atividadeId?: string
	sprintId?: string
	/** Sprint de origem de uma transferência entre Sprints. */
	origem?: string
	/** Destino da transferência: nome da Sprint. */
	destino?: string
	prazo?: string | null
}

export interface FiltrosIndicacoes {
	tipo?: TipoIndicacao
	sprintId?: string
	subsistemaId?: string
	responsavelId?: string
}

/** Contagens das indicações visíveis ao perfil, para abas e resumos. */
export interface OpcoesIndicacoes {
	total: number
	porTipo: Record<TipoIndicacao, number>
}

export interface IndicacoesService {
	opcoesIndicacoes(): Promise<OpcoesIndicacoes>
	listarIndicacoes(filtros: FiltrosIndicacoes): Promise<Indicacao[]>
	simularFalhaNaProximaConsulta?(): void | Promise<void>
	restaurarDadosDemo?(): void | Promise<void>
}
