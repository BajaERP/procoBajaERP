import type { UserRole } from '../../contexts/AuthContext.ts'
import { dataIsoValida } from './datas.ts'
import {
	ESTIMATIVAS,
	PRIORIDADES,
	type Atividade,
	type AtorBacklog,
	type CapacidadesAtividade,
	type CapacidadesBacklog,
	type ErrosAtividade,
	type FiltrosBacklog,
	type NovaAtividade,
} from './tipos.ts'

export const TITULO_MAXIMO = 180
export const DESCRICAO_MAXIMA = 2000

export const CAPACIDADES_NENHUMA: CapacidadesBacklog = {
	consultar: false,
	criar: false,
	editar: false,
	arquivar: false,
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
): CapacidadesAtividade {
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
		dados.estimativa !== null &&
		dados.estimativa !== undefined &&
		!ESTIMATIVAS.includes(dados.estimativa)
	)
		erros.estimativa = 'Use 1, 2, 3, 5, 8, 13 ou 21.'

	if (
		dados.prioridade !== null &&
		dados.prioridade !== undefined &&
		!PRIORIDADES.includes(dados.prioridade)
	)
		erros.prioridade = 'Use uma prioridade válida.'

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
