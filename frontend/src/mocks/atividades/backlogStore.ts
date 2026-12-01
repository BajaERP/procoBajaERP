import {
	ErroConflito,
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import {
	atividadeVisivelPara,
	capacidadesPorPerfil,
	filtrarBacklog,
	podeArquivarAtividade,
	podeCriarAtividade,
	podeEditarAtividade,
	validarAtividade,
} from '../../services/atividades/regras.ts'
import type {
	AlteracaoAtividade,
	Atividade,
	AtorBacklog,
	FiltrosBacklog,
	NovaAtividade,
	OpcoesBacklog,
} from '../../services/atividades/tipos.ts'
import { criarSeedBacklog, fonteEquipeDemo } from './seed.ts'
import type { FonteEquipeBacklog } from './seed.ts'

export interface BacklogStoreOpcoes {
	fonteEquipe: () => FonteEquipeBacklog
	agora?: () => Date
}

export interface BacklogStore {
	opcoes(ator: AtorBacklog | null): OpcoesBacklog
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

function copiar(atividade: Atividade): Atividade {
	return {
		...atividade,
		subsistemaIds: [...atividade.subsistemaIds],
		responsavelIds: [...atividade.responsavelIds],
		arquivamento: atividade.arquivamento
			? { ...atividade.arquivamento }
			: null,
	}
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
		estimativa: entrada.estimativa ?? null,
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

	function encontrar(id: string): Atividade {
		const atividade = atividades.find((item) => item.id === id)
		if (!atividade)
			throw new ErroConflito('A atividade não foi encontrada.')
		return atividade
	}

	function contextoValidacao(fonte: FonteEquipeBacklog) {
		return {
			subsistemaIds: new Set(fonte.subsistemas.map((item) => item.id)),
			responsavelIds: new Set(
				fonte.integrantes
					.filter((item) => item.ativo)
					.map((item) => item.id),
			),
		}
	}

	return {
		opcoes(ator) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			return {
				capacidades: capacidadesPorPerfil(atual.perfil),
				subsistemas: fonte.subsistemas.map(({ id, nome }) => ({
					id,
					nome,
				})),
				responsaveis: fonte.integrantes
					.filter((item) => item.ativo)
					.map(({ id, nome, subsistemaId }) => ({
						id,
						nome,
						subsistemaId,
					})),
			}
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
				atividades.filter((atividade) =>
					atividadeVisivelPara(atividade, atual, ativos),
				),
				filtros,
			).map(copiar)
		},
		obter(ator, id) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const ativos = new Set(
				fonte.subsistemas
					.filter((item) => item.ativo)
					.map((item) => item.id),
			)
			const atividade = encontrar(id)
			if (!atividadeVisivelPara(atividade, atual, ativos))
				throw new ErroPermissao(
					'Esta atividade não está disponível para o seu perfil.',
				)
			return copiar(atividade)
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
			const atividade: Atividade = {
				id: `atv-${crypto.randomUUID()}`,
				titulo: dados.titulo,
				descricao: dados.descricao ?? undefined,
				subsistemaIds: dados.subsistemaIds,
				responsavelIds: dados.responsavelIds ?? [],
				prazo: dados.prazo ?? null,
				estimativa: dados.estimativa ?? null,
				arquivada: false,
				arquivamento: null,
				criadaEm: em,
				atualizadaEm: em,
			}
			atividades = [...atividades, atividade]
			return copiar(atividade)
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
			if (!podeEditarAtividade(atual, existente))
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
				estimativa:
					alteracoes.estimativa !== undefined
						? alteracoes.estimativa
						: existente.estimativa,
			})
			const erros = validarAtividade(proposta, contextoValidacao(fonte))
			if (Object.keys(erros).length)
				throw new ErroValidacao('Confira os campos indicados.', erros)
			if (!podeCriarAtividade(atual, proposta.subsistemaIds))
				throw new ErroPermissao(
					'Atividades compartilhadas são administradas apenas por Capitão ou Gestor.',
				)
			const atualizada: Atividade = {
				...existente,
				titulo: proposta.titulo,
				descricao: proposta.descricao ?? undefined,
				subsistemaIds: proposta.subsistemaIds,
				responsavelIds: proposta.responsavelIds ?? [],
				prazo: proposta.prazo ?? null,
				estimativa: proposta.estimativa ?? null,
				atualizadaEm: agora(),
			}
			atividades = atividades.map((item) =>
				item.id === id ? atualizada : item,
			)
			return copiar(atualizada)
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
			if (!podeArquivarAtividade(atual, existente))
				throw new ErroPermissao(
					'Atividades compartilhadas e de outros subsistemas são arquivadas apenas por Capitão ou Gestor.',
				)
			const texto = motivo.trim()
			if (!texto)
				throw new ErroValidacao('Informe o motivo do arquivamento.', {
					motivo: 'Informe o motivo do arquivamento.',
				})
			const em = agora()
			atividades = atividades.map((item) =>
				item.id === id
					? {
							...item,
							arquivada: true,
							arquivamento: {
								motivo: texto,
								autorId: atual.id,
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
