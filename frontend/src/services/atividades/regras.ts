import type { UserRole } from '../../contexts/AuthContext.ts'
import { dataIsoValida } from './datas.ts'
import {
	ESTIMATIVAS,
	PRIORIDADES,
	ROTULOS_SITUACAO_SPRINT,
	type Atividade,
	type AtorBacklog,
	type CapacidadesAtividade,
	type CapacidadesBacklog,
	type CapacidadesBacklogAtividade,
	type CapacidadesQuadro,
	type CapacidadesSprints,
	type ErrosAtividade,
	type ErrosPeriodoSprint,
	type EstadoAtividade,
	type FiltrosBacklog,
	type FiltrosQuadro,
	type ImpedimentoAlocacao,
	type NovaAtividade,
	type OpcaoPessoa,
	type AtividadeNoQuadro,
	type SituacaoSprint,
	type Sprint,
} from './tipos.ts'

export const TITULO_MAXIMO = 180
export const DESCRICAO_MAXIMA = 2000
export const MOTIVO_MAXIMO = 1000

export const CAPACIDADES_NENHUMA: CapacidadesBacklog = {
	consultar: false,
	criar: false,
	editar: false,
	arquivar: false,
}

export const CAPACIDADES_QUADRO_NENHUMA: CapacidadesQuadro = {
	consultar: false,
	atualizarAndamento: false,
	reabrir: false,
}

export interface TransicaoQuadro {
	para: EstadoAtividade
	rotulo: string
	/** Reabrir uma Concluída exige motivo. */
	exigeMotivo: boolean
}

/**
 * Transições descritas no domínio. Iniciar e retomar levam a Em andamento;
 * reabrir uma Concluída também. Pausar e concluir partem de Em andamento.
 */
export const TRANSICOES_QUADRO: Record<EstadoAtividade, TransicaoQuadro[]> = {
	'nao-iniciada': [
		{ para: 'em-andamento', rotulo: 'Iniciar', exigeMotivo: false },
	],
	'em-andamento': [
		{ para: 'pausada', rotulo: 'Pausar', exigeMotivo: false },
		{ para: 'concluida', rotulo: 'Concluir', exigeMotivo: false },
	],
	pausada: [{ para: 'em-andamento', rotulo: 'Retomar', exigeMotivo: false }],
	concluida: [{ para: 'em-andamento', rotulo: 'Reabrir', exigeMotivo: true }],
}

/** Transições que o perfil pode executar sobre a Atividade no estado atual. */
export function transicoesDisponiveis(
	estado: EstadoAtividade,
	capacidades: Pick<CapacidadesAtividade, 'atualizarAndamento' | 'reabrir'>,
): TransicaoQuadro[] {
	return TRANSICOES_QUADRO[estado].filter((transicao) =>
		transicao.exigeMotivo
			? capacidades.reabrir
			: capacidades.atualizarAndamento,
	)
}

export function transicaoPermitida(
	de: EstadoAtividade,
	para: EstadoAtividade,
): boolean {
	return TRANSICOES_QUADRO[de].some((transicao) => transicao.para === para)
}

export function rotuloTransicao(
	de: EstadoAtividade,
	para: EstadoAtividade,
): string {
	return (
		TRANSICOES_QUADRO[de].find((transicao) => transicao.para === para)
			?.rotulo ?? para
	)
}

export function capacidadesPorPerfil(
	perfil: UserRole | null | undefined,
): CapacidadesBacklog {
	if (!perfil) return { ...CAPACIDADES_NENHUMA }
	if (perfil === 'capitao' || perfil === 'gestor') {
		return { consultar: true, criar: true, editar: true, arquivar: true }
	}
	if (perfil === 'lider') {
		return { consultar: true, criar: true, editar: true, arquivar: true }
	}
	return { consultar: true, criar: false, editar: false, arquivar: false }
}

/**
 * Capacidades gerais do perfil no Quadro. A capacidade concreta depende da
 * Atividade: use `capacidadesDeAndamento`.
 */
export function capacidadesQuadroPorPerfil(
	perfil: UserRole | null | undefined,
): CapacidadesQuadro {
	if (!perfil) return { ...CAPACIDADES_QUADRO_NENHUMA }
	if (perfil === 'capitao' || perfil === 'gestor')
		return { consultar: true, atualizarAndamento: true, reabrir: true }
	if (perfil === 'lider')
		return { consultar: true, atualizarAndamento: true, reabrir: true }
	if (perfil === 'membro')
		return { consultar: true, atualizarAndamento: true, reabrir: false }
	return { consultar: true, atualizarAndamento: false, reabrir: false }
}

export function podeAdministrarCompartilhada(
	perfil: UserRole | null | undefined,
): boolean {
	return perfil === 'capitao' || perfil === 'gestor'
}

/**
 * Capacidades do perfil sobre uma atividade concreta. O líder só planeja
 * atividades exclusivas do próprio subsistema; atividades compartilhadas
 * pertencem ao Capitão e ao Gestor. Atividades arquivadas são imutáveis.
 */
export function capacidadesDaAtividade(
	ator: AtorBacklog,
	atividade: Pick<Atividade, 'subsistemaIds' | 'arquivada'>,
): CapacidadesBacklogAtividade {
	if (atividade.arquivada) return { editar: false, arquivar: false }
	if (ator.perfil === 'capitao' || ator.perfil === 'gestor')
		return { editar: true, arquivar: true }
	if (ator.perfil !== 'lider' || ator.subsistemaId === null)
		return { editar: false, arquivar: false }
	const exclusiva =
		atividade.subsistemaIds.length === 1 &&
		atividade.subsistemaIds[0] === ator.subsistemaId
	return { editar: exclusiva, arquivar: exclusiva }
}

/**
 * Capacidades de andamento sobre uma Atividade concreta.
 * - Capitão e Gestor atualizam qualquer Atividade e podem reabrir.
 * - Líder atualiza as Atividades que envolvem o seu subsistema; reabre apenas
 *   as exclusivas dele.
 * - Membro atualiza apenas aquelas pelas quais é Responsável ativo.
 * - Orientador apenas consulta.
 * Atividades arquivadas ou presas a uma Sprint encerrada são somente leitura:
 * o Quadro não reescreve o resultado gravado no encerramento.
 */
export function capacidadesDeAndamento(
	ator: AtorBacklog,
	atividade: Pick<
		Atividade,
		'subsistemaIds' | 'arquivada' | 'responsaveis'
	> & { sprintEncerrada?: boolean },
): Pick<CapacidadesAtividade, 'atualizarAndamento' | 'reabrir'> {
	if (atividade.arquivada || atividade.sprintEncerrada)
		return { atualizarAndamento: false, reabrir: false }
	if (ator.perfil === 'capitao' || ator.perfil === 'gestor')
		return { atualizarAndamento: true, reabrir: true }
	if (ator.perfil === 'lider') {
		if (ator.subsistemaId === null)
			return { atualizarAndamento: false, reabrir: false }
		const envolvido = atividade.subsistemaIds.includes(ator.subsistemaId)
		const exclusiva =
			atividade.subsistemaIds.length === 1 &&
			atividade.subsistemaIds[0] === ator.subsistemaId
		return { atualizarAndamento: envolvido, reabrir: exclusiva }
	}
	if (ator.perfil === 'membro')
		return {
			atualizarAndamento: responsavelAtivo(
				atividade.responsaveis,
				ator.id,
			),
			reabrir: false,
		}
	return { atualizarAndamento: false, reabrir: false }
}

export function responsavelAtivo(
	responsaveis: Pick<OpcaoPessoa, 'id' | 'ativo'>[],
	pessoaId: string,
): boolean {
	return responsaveis.some((item) => item.id === pessoaId && item.ativo)
}

export function capacidadesCompletas(
	ator: AtorBacklog,
	atividade: Pick<
		Atividade,
		'subsistemaIds' | 'arquivada' | 'responsaveis'
	> & { sprintEncerrada?: boolean },
): CapacidadesAtividade {
	return {
		...capacidadesDaAtividade(ator, atividade),
		...capacidadesDeAndamento(ator, atividade),
	}
}

export function atividadeCompartilhada(
	atividade: Pick<Atividade, 'subsistemaIds'>,
): boolean {
	return atividade.subsistemaIds.length > 1
}

export function normalizarTexto(valor: string): string {
	return valor
		.normalize('NFD')
		.replace(/[\u0300-\u036f]/g, '')
		.toLocaleLowerCase('pt-BR')
		.trim()
}

export function validarAtividade(
	dados: NovaAtividade,
	contexto: {
		subsistemaIds: ReadonlySet<string>
		responsavelIds: ReadonlySet<string>
	},
): ErrosAtividade {
	const erros: ErrosAtividade = {}
	const titulo = typeof dados.titulo === 'string' ? dados.titulo.trim() : ''
	if (!titulo) erros.titulo = 'Informe o título da atividade.'
	else if (titulo.length > TITULO_MAXIMO)
		erros.titulo = `O título deve ter até ${TITULO_MAXIMO} caracteres.`

	if (
		typeof dados.descricao === 'string' &&
		dados.descricao.length > DESCRICAO_MAXIMA
	)
		erros.descricao = `A descrição deve ter até ${DESCRICAO_MAXIMA} caracteres.`

	const subsistemas = Array.isArray(dados.subsistemaIds)
		? dados.subsistemaIds
		: []
	if (subsistemas.length === 0)
		erros.subsistemaIds = 'Selecione ao menos um subsistema.'
	else if (subsistemas.some((id) => !contexto.subsistemaIds.has(id)))
		erros.subsistemaIds = 'Selecione apenas subsistemas disponíveis.'

	const responsaveis = Array.isArray(dados.responsavelIds)
		? dados.responsavelIds
		: []
	if (responsaveis.some((id) => !contexto.responsavelIds.has(id)))
		erros.responsavelIds = 'Selecione apenas responsáveis disponíveis.'

	if (
		dados.prazo !== null &&
		dados.prazo !== undefined &&
		dados.prazo !== '' &&
		!dataIsoValida(dados.prazo)
	)
		erros.prazo = 'Informe uma data válida.'
	if (
		dados.prioridade != null &&
		!PRIORIDADES.includes(dados.prioridade as never)
	)
		erros.prioridade = 'Use uma prioridade válida.'

	if (
		dados.estimativa !== null &&
		dados.estimativa !== undefined &&
		!ESTIMATIVAS.includes(dados.estimativa)
	)
		erros.estimativa = 'Use 1, 2, 3, 5, 8, 13 ou 21.'

	return erros
}

export function filtrarBacklog(
	atividades: Atividade[],
	filtros: FiltrosBacklog,
): Atividade[] {
	const busca = normalizarTexto(filtros.busca ?? '')
	const subsistemaId = filtros.subsistemaId ?? ''
	const responsavelId = filtros.responsavelId ?? ''
	const incluirArquivadas = filtros.incluirArquivadas === true

	return atividades
		.filter((atividade) => incluirArquivadas || !atividade.arquivada)
		.filter(
			(atividade) =>
				!busca ||
				normalizarTexto(atividade.titulo).includes(busca) ||
				normalizarTexto(atividade.descricao ?? '').includes(busca),
		)
		.filter(
			(atividade) =>
				!subsistemaId || atividade.subsistemaIds.includes(subsistemaId),
		)
		.filter(
			(atividade) =>
				!responsavelId ||
				atividade.responsaveis.some(
					(item) => item.id === responsavelId,
				),
		)
		.sort(compararAtividades)
}

export function filtrarQuadro(
	atividades: AtividadeNoQuadro[],
	filtros: FiltrosQuadro,
): AtividadeNoQuadro[] {
	const subsistemaId = filtros.subsistemaId ?? ''
	const responsavelId = filtros.responsavelId ?? ''

	return atividades
		.filter(
			(atividade) =>
				!subsistemaId || atividade.subsistemaIds.includes(subsistemaId),
		)
		.filter(
			(atividade) =>
				!responsavelId ||
				atividade.responsaveis.some(
					(item) => item.id === responsavelId,
				),
		)
		.sort(compararQuadro)
}

const ORDEM_ESTADOS: Record<EstadoAtividade, number> = {
	'nao-iniciada': 0,
	'em-andamento': 1,
	pausada: 2,
	concluida: 3,
}

function compararQuadro(a: AtividadeNoQuadro, b: AtividadeNoQuadro): number {
	if (a.estado !== b.estado)
		return ORDEM_ESTADOS[a.estado] - ORDEM_ESTADOS[b.estado]
	if (a.prazo !== b.prazo) {
		if (a.prazo === null) return 1
		if (b.prazo === null) return -1
		return a.prazo.localeCompare(b.prazo)
	}
	return a.titulo.localeCompare(b.titulo, 'pt-BR')
}

function compararAtividades(a: Atividade, b: Atividade): number {
	if (a.arquivada !== b.arquivada) return a.arquivada ? 1 : -1
	if (a.prazo !== b.prazo) {
		if (a.prazo === null) return 1
		if (b.prazo === null) return -1
		return a.prazo.localeCompare(b.prazo)
	}
	return a.titulo.localeCompare(b.titulo, 'pt-BR')
}

export function atividadeVisivelPara(
	atividade: Pick<Atividade, 'subsistemaIds' | 'responsaveis'>,
	ator: AtorBacklog,
	subsistemasAtivos: ReadonlySet<string>,
): boolean {
	if (ator.perfil === 'capitao' || ator.perfil === 'gestor') return true
	if (ator.perfil === 'lider') return true
	if (ator.perfil === 'membro') {
		return (
			(ator.subsistemaId !== null &&
				atividade.subsistemaIds.includes(ator.subsistemaId)) ||
			atividade.responsaveis.some((item) => item.id === ator.id)
		)
	}
	return atividade.subsistemaIds.some((id) => subsistemasAtivos.has(id))
}

export function podeCriarAtividade(
	ator: AtorBacklog,
	subsistemaIds: string[],
): boolean {
	if (ator.perfil === 'capitao' || ator.perfil === 'gestor') return true
	if (ator.perfil !== 'lider') return false
	return (
		ator.subsistemaId !== null &&
		subsistemaIds.length === 1 &&
		subsistemaIds[0] === ator.subsistemaId
	)
}

export function podeEditarAtividade(
	ator: AtorBacklog,
	atividade: Atividade,
): boolean {
	if (ator.perfil === 'capitao' || ator.perfil === 'gestor') return true
	if (ator.perfil !== 'lider' || ator.subsistemaId === null) return false
	return (
		!atividadeCompartilhada(atividade) &&
		atividade.subsistemaIds.includes(ator.subsistemaId)
	)
}

export function podeArquivarAtividade(
	ator: AtorBacklog,
	atividade: Atividade,
): boolean {
	return podeEditarAtividade(ator, atividade)
}

/** Duração sugerida de uma Sprint em dias inclusivos: fim = início + 14. */
export const DURACAO_SUGERIDA_DIAS = 15

export const NOME_SPRINT_MAXIMO = 80

export const CAPACIDADES_SPRINTS_NENHUMA: CapacidadesSprints = {
	consultar: false,
	criar: false,
	editar: false,
	iniciar: false,
	alocar: false,
	retirar: false,
	encerrar: false,
}

/**
 * Soma dias a uma data ISO `aaaa-mm-dd` em UTC, sem depender do fuso local.
 * Datas inválidas devolvem string vazia para o chamador tratar como ausente.
 */
export function somarDiasIso(valor: string, dias: number): string {
	if (!dataIsoValida(valor)) return ''
	const [ano, mes, dia] = valor.split('-').map(Number)
	const data = new Date(Date.UTC(ano, mes - 1, dia + dias))
	return data.toISOString().slice(0, 10)
}

/** Fim sugerido para o início informado, com a duração de 15 dias inclusivos. */
export function fimSugerido(inicio: string): string {
	return somarDiasIso(inicio, DURACAO_SUGERIDA_DIAS - 1)
}

/**
 * Datas planejadas de uma Sprint. O término não pode ser anterior ao início;
 * a duração é sugerida, não obrigatória.
 */
export function validarPeriodoSprint(
	inicioPlanejado: string,
	fimPlanejado: string,
): ErrosPeriodoSprint {
	const erros: ErrosPeriodoSprint = {}
	const inicio = (inicioPlanejado ?? '').trim()
	const fim = (fimPlanejado ?? '').trim()
	if (!dataIsoValida(inicio))
		erros.inicioPlanejado = 'Informe uma data de início válida.'
	if (!dataIsoValida(fim))
		erros.fimPlanejado = 'Informe uma data de término válida.'
	else if (dataIsoValida(inicio) && fim < inicio)
		erros.fimPlanejado =
			'O término planejado não pode ser anterior ao início planejado.'
	return erros
}

/**
 * Capacidades de planejamento de Sprints. Somente Capitão e Gestor criam,
 * editam, iniciam, alocam, retiram e encerram; os demais perfis apenas
 * consultam.
 */
export function capacidadesSprintsPorPerfil(
	perfil: UserRole | null | undefined,
): CapacidadesSprints {
	if (!perfil) return { ...CAPACIDADES_SPRINTS_NENHUMA }
	if (perfil === 'capitao' || perfil === 'gestor')
		return {
			consultar: true,
			criar: true,
			editar: true,
			iniciar: true,
			alocar: true,
			retirar: true,
			encerrar: true,
		}
	return {
		consultar: true,
		criar: false,
		editar: false,
		iniciar: false,
		alocar: false,
		retirar: false,
		encerrar: false,
	}
}

export function situacaoSprintRotulo(situacao: SituacaoSprint): string {
	return ROTULOS_SITUACAO_SPRINT[situacao]
}

/**
 * Motivos que impedem a Alocação: prazo, estimativa de esforço válida e ao
 * menos um Responsável ativo. Prazo, estimativa e Responsável são opcionais no
 * Backlog, então a recusa aponta exatamente o que falta.
 */
export function impedimentosAlocacao(
	atividade: Pick<Atividade, 'prazo' | 'estimativa' | 'responsaveis'>,
): ImpedimentoAlocacao[] {
	const impedimentos: ImpedimentoAlocacao[] = []
	if (!atividade.prazo)
		impedimentos.push({
			campo: 'prazo',
			mensagem: 'Informe o prazo antes de alocar a atividade.',
		})
	if (
		atividade.estimativa === null ||
		atividade.estimativa === undefined ||
		!ESTIMATIVAS.includes(atividade.estimativa)
	)
		impedimentos.push({
			campo: 'estimativa',
			mensagem:
				'Defina uma estimativa de 1, 2, 3, 5, 8, 13 ou 21 antes de alocar.',
		})
	if (!atividade.responsaveis.some((item) => item.ativo))
		impedimentos.push({
			campo: 'responsavel',
			mensagem:
				'Selecione ao menos um responsável ativo antes de alocar.',
		})
	return impedimentos
}

const ORDEM_SITUACAO_SPRINT: Record<SituacaoSprint, number> = {
	'em-andamento': 0,
	planejada: 1,
	encerrada: 2,
}

/**
 * Ordena Sprints para a UI: em andamento primeiro, depois as planejadas por
 * início crescente e, por fim, as encerradas pelo fim mais recente.
 */
export function ordenarSprints<
	T extends Pick<
		Sprint,
		'nome' | 'situacao' | 'inicioPlanejado' | 'fimPlanejado' | 'fimEfetivo'
	>,
>(sprints: readonly T[]): T[] {
	return [...sprints].sort((a, b) => {
		const porSituacao =
			ORDEM_SITUACAO_SPRINT[a.situacao] -
			ORDEM_SITUACAO_SPRINT[b.situacao]
		if (porSituacao !== 0) return porSituacao
		if (a.situacao === 'encerrada') {
			const fimA = a.fimEfetivo ?? a.fimPlanejado
			const fimB = b.fimEfetivo ?? b.fimPlanejado
			const porFim = fimB.localeCompare(fimA)
			if (porFim !== 0) return porFim
		} else {
			const porInicio = a.inicioPlanejado.localeCompare(b.inicioPlanejado)
			if (porInicio !== 0) return porInicio
		}
		return a.nome.localeCompare(b.nome, 'pt-BR')
	})
}
