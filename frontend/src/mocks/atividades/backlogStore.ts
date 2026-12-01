import {
	ErroConflito,
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import {
	atividadeVisivelPara,
	capacidadesDaAtividade as capacidadesDaAtividadePara,
	capacidadesPorPerfil,
	filtrarBacklog,
	podeCriarAtividade,
	validarAtividade,
} from '../../services/atividades/regras.ts'
import type {
	AlteracaoAtividade,
	Atividade,
	AtorBacklog,
	CapacidadesAtividade,
	EscopoOpcoes,
	FiltrosBacklog,
	NovaAtividade,
	OpcoesBacklog,
} from '../../services/atividades/tipos.ts'
import {
	pessoaDaFonte,
	escopoConsulta,
	escopoCriacao,
	escopoEdicao,
} from './escopo.ts'
import { criarSeedBacklog, fonteEquipeDemo } from './seed.ts'
import type { AtividadeArmazenada, FonteEquipeBacklog } from './seed.ts'

export interface BacklogStoreOpcoes {
	fonteEquipe: () => FonteEquipeBacklog
	agora?: () => Date
}

export interface BacklogStore {
	opcoes(ator: AtorBacklog | null): OpcoesBacklog
	capacidadesDaAtividade(
		ator: AtorBacklog | null,
		atividadeId: string,
	): CapacidadesAtividade
	opcoesEdicao(ator: AtorBacklog | null, atividadeId: string): EscopoOpcoes
	listar(ator: AtorBacklog | null, filtros: FiltrosBacklog): Atividade[]
	obter(ator: AtorBacklog | null, id: string): Atividade
	criar(ator: AtorBacklog | null, entrada: NovaAtividade): Atividade
	editar(
		ator: AtorBacklog | null,
		id: string,
		alteracoes: AlteracaoAtividade,
	): Atividade
	arquivar(ator: AtorBacklog | null, id: string, motivo: string): void
	simularFalhaNaProximaConsulta(): void
	restaurar(): void
}

function semDuplicatas(valores: string[] | undefined): string[] {
	return [...new Set(valores ?? [])]
}

function normalizarNova(entrada: NovaAtividade): NovaAtividade {
	return {
		titulo: (entrada.titulo ?? '').trim(),
		descricao: entrada.descricao?.trim() || null,
		subsistemaIds: semDuplicatas(entrada.subsistemaIds),
		responsavelIds: semDuplicatas(entrada.responsavelIds),
		prazo: entrada.prazo?.trim() || null,
		prioridade: entrada.prioridade ?? 'MEDIA',
		estimativa: entrada.estimativa ?? null,
	}
}

function paraAtividade(
	atividade: AtividadeArmazenada,
	fonte: FonteEquipeBacklog,
): Atividade {
	return {
		id: atividade.id,
		titulo: atividade.titulo,
		descricao: atividade.descricao,
		subsistemaIds: [...atividade.subsistemaIds],
		responsaveis: atividade.responsavelIds.map((id) =>
			pessoaDaFonte(fonte, id),
		),
		prazo: atividade.prazo,
		prioridade: atividade.prioridade,
		estimativa: atividade.estimativa,
		arquivada: atividade.arquivada,
		arquivamento: atividade.arquivamento
			? { ...atividade.arquivamento }
			: null,
		criadaEm: atividade.criadaEm,
		atualizadaEm: atividade.atualizadaEm,
	}
}

export function criarBacklogStore(opcoes: BacklogStoreOpcoes): BacklogStore {
	let atividades = criarSeedBacklog(opcoes.fonteEquipe())
	let falharNaProximaConsulta = false

	const agora = () => (opcoes.agora ?? (() => new Date()))().toISOString()

	function exigirAtor(ator: AtorBacklog | null): AtorBacklog {
		if (!ator)
			throw new ErroPermissao(
				'A identidade atual não está disponível para consultar o backlog.',
			)
		if (!capacidadesPorPerfil(ator.perfil).consultar)
			throw new ErroPermissao(
				'Seu perfil não pode consultar o backlog de atividades.',
			)
		return ator
	}

	function encontrar(id: string): AtividadeArmazenada {
		const atividade = atividades.find((item) => item.id === id)
		if (!atividade)
			throw new ErroConflito('A atividade não foi encontrada.')
		return atividade
	}

	function visivel(
		atividade: AtividadeArmazenada,
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): boolean {
		const ativos = new Set(
			fonte.subsistemas
				.filter((item) => item.ativo)
				.map((item) => item.id),
		)
		return atividadeVisivelPara(
			paraAtividade(atividade, fonte),
			ator,
			ativos,
		)
	}

	function contextoValidacao(
		fonte: FonteEquipeBacklog,
		extras: { subsistemaIds?: string[]; responsavelIds?: string[] } = {},
	) {
		return {
			subsistemaIds: new Set([
				...fonte.subsistemas.map((item) => item.id),
				...(extras.subsistemaIds ?? []),
			]),
			responsavelIds: new Set([
				...fonte.integrantes
					.filter((item) => item.ativo)
					.map((item) => item.id),
				...(extras.responsavelIds ?? []),
			]),
		}
	}

	return {
		opcoes(ator) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			return {
				capacidades: capacidadesPorPerfil(atual.perfil),
				consulta: escopoConsulta(atual, fonte),
				criacao: escopoCriacao(atual, fonte),
			}
		},
		capacidadesDaAtividade(ator, atividadeId) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const atividade = encontrar(atividadeId)
			if (!visivel(atividade, atual, fonte))
				throw new ErroPermissao(
					'Esta atividade não está disponível para o seu perfil.',
				)
			return capacidadesDaAtividadePara(atual, atividade)
		},
		opcoesEdicao(ator, atividadeId) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const atividade = encontrar(atividadeId)
			if (!visivel(atividade, atual, fonte))
				throw new ErroPermissao(
					'Esta atividade não está disponível para o seu perfil.',
				)
			return escopoEdicao(atual, fonte, atividade)
		},
		listar(ator, filtros) {
			const atual = exigirAtor(ator)
			if (falharNaProximaConsulta) {
				falharNaProximaConsulta = false
				throw new Error(
					'Não foi possível carregar o backlog demonstrativo.',
				)
			}
			const fonte = opcoes.fonteEquipe()
			const ativos = new Set(
				fonte.subsistemas
					.filter((item) => item.ativo)
					.map((item) => item.id),
			)
			return filtrarBacklog(
				atividades
					.map((atividade) => paraAtividade(atividade, fonte))
					.filter((atividade) =>
						atividadeVisivelPara(atividade, atual, ativos),
					),
				filtros,
			)
		},
		obter(ator, id) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const atividade = encontrar(id)
			if (!visivel(atividade, atual, fonte))
				throw new ErroPermissao(
					'Esta atividade não está disponível para o seu perfil.',
				)
			return paraAtividade(atividade, fonte)
		},
		criar(ator, entrada) {
			const atual = exigirAtor(ator)
			if (!capacidadesPorPerfil(atual.perfil).criar)
				throw new ErroPermissao(
					'Seu perfil não pode criar atividades no backlog.',
				)
			const fonte = opcoes.fonteEquipe()
			const dados = normalizarNova(entrada)
			const erros = validarAtividade(dados, contextoValidacao(fonte))
			if (Object.keys(erros).length)
				throw new ErroValidacao('Confira os campos indicados.', erros)
			if (!podeCriarAtividade(atual, dados.subsistemaIds))
				throw new ErroPermissao(
					dados.subsistemaIds.length > 1
						? 'Atividades compartilhadas são administradas apenas por Capitão ou Gestor.'
						: 'Você só pode criar atividades do seu próprio subsistema.',
				)
			const em = agora()
			const atividade: AtividadeArmazenada = {
				id: `atv-${crypto.randomUUID()}`,
				titulo: dados.titulo,
				descricao: dados.descricao ?? undefined,
				subsistemaIds: dados.subsistemaIds,
				responsavelIds: dados.responsavelIds ?? [],
				prazo: dados.prazo ?? null,
				prioridade: dados.prioridade ?? 'MEDIA',
				estimativa: dados.estimativa ?? null,
				arquivada: false,
				arquivamento: null,
				criadaEm: em,
				atualizadaEm: em,
			}
			atividades = [...atividades, atividade]
			return paraAtividade(atividade, fonte)
		},
		editar(ator, id, alteracoes) {
			const atual = exigirAtor(ator)
			const existente = encontrar(id)
			if (existente.arquivada)
				throw new ErroConflito(
					'Atividades arquivadas não podem ser editadas.',
				)
			if (!capacidadesPorPerfil(atual.perfil).editar)
				throw new ErroPermissao(
					'Seu perfil não pode editar atividades no backlog.',
				)
			if (!capacidadesDaAtividadePara(atual, existente).editar)
				throw new ErroPermissao(
					'Atividades compartilhadas e de outros subsistemas são administradas apenas por Capitão ou Gestor.',
				)
			const fonte = opcoes.fonteEquipe()
			const proposta = normalizarNova({
				titulo: alteracoes.titulo ?? existente.titulo,
				descricao:
					alteracoes.descricao !== undefined
						? alteracoes.descricao
						: existente.descricao,
				subsistemaIds:
					alteracoes.subsistemaIds ?? existente.subsistemaIds,
				responsavelIds:
					alteracoes.responsavelIds ?? existente.responsavelIds,
				prazo:
					alteracoes.prazo !== undefined
						? alteracoes.prazo
						: existente.prazo,
				prioridade:
					alteracoes.prioridade !== undefined
						? alteracoes.prioridade
						: existente.prioridade,
				estimativa:
					alteracoes.estimativa !== undefined
						? alteracoes.estimativa
						: existente.estimativa,
			})
			const erros = validarAtividade(
				proposta,
				contextoValidacao(fonte, {
					subsistemaIds: existente.subsistemaIds,
					responsavelIds: existente.responsavelIds,
				}),
			)
			if (Object.keys(erros).length)
				throw new ErroValidacao('Confira os campos indicados.', erros)
			if (!podeCriarAtividade(atual, proposta.subsistemaIds))
				throw new ErroPermissao(
					'Atividades compartilhadas são administradas apenas por Capitão ou Gestor.',
				)
			const atualizada: AtividadeArmazenada = {
				...existente,
				titulo: proposta.titulo,
				descricao: proposta.descricao ?? undefined,
				subsistemaIds: proposta.subsistemaIds,
				responsavelIds: proposta.responsavelIds ?? [],
				prazo: proposta.prazo ?? null,
				prioridade: proposta.prioridade ?? 'MEDIA',
				estimativa: proposta.estimativa ?? null,
				atualizadaEm: agora(),
			}
			atividades = atividades.map((item) =>
				item.id === id ? atualizada : item,
			)
			return paraAtividade(atualizada, fonte)
		},
		arquivar(ator, id, motivo) {
			const atual = exigirAtor(ator)
			if (!capacidadesPorPerfil(atual.perfil).arquivar)
				throw new ErroPermissao(
					'Seu perfil não pode arquivar atividades no backlog.',
				)
			const existente = encontrar(id)
			if (existente.arquivada)
				throw new ErroConflito('Esta atividade já está arquivada.')
			if (!capacidadesDaAtividadePara(atual, existente).arquivar)
				throw new ErroPermissao(
					'Atividades compartilhadas e de outros subsistemas são arquivadas apenas por Capitão ou Gestor.',
				)
			const texto = motivo.trim()
			if (!texto)
				throw new ErroValidacao('Informe o motivo do arquivamento.', {
					motivo: 'Informe o motivo do arquivamento.',
				})
			const fonte = opcoes.fonteEquipe()
			const autor = fonte.integrantes.find((item) => item.id === atual.id)
			const em = agora()
			atividades = atividades.map((item) =>
				item.id === id
					? {
							...item,
							arquivada: true,
							arquivamento: {
								motivo: texto,
								autorId: atual.id,
								autorNome:
									autor?.nome ??
									pessoaDaFonte(fonte, atual.id).nome,
								em,
							},
							atualizadaEm: em,
						}
					: item,
			)
		},
		simularFalhaNaProximaConsulta() {
			falharNaProximaConsulta = true
		},
		restaurar() {
			atividades = criarSeedBacklog(opcoes.fonteEquipe())
		},
	}
}

let storeDemo: BacklogStore | null = null

export function obterBacklogStoreDemo(): BacklogStore {
	if (!storeDemo)
		storeDemo = criarBacklogStore({ fonteEquipe: fonteEquipeDemo })
	return storeDemo
}
