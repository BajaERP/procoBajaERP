import {
	ErroConflito,
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import {
	MOTIVO_MAXIMO,
	capacidadesCompletas,
	capacidadesDaAtividade as capacidadesDaAtividadePara,
	capacidadesPorPerfil,
	capacidadesQuadroPorPerfil,
	atividadeVisivelPara,
	filtrarBacklog,
	filtrarQuadro,
	podeCriarAtividade,
	transicaoPermitida,
	validarAtividade,
} from '../../services/atividades/regras.ts'
import { ROTULOS_ESTADO } from '../../services/atividades/tipos.ts'
import type {
	AlteracaoAtividade,
	Atividade,
	AtividadeNoQuadro,
	AtorBacklog,
	CapacidadesAtividade,
	CapacidadesBacklogAtividade,
	EstadoAtividade,
	EscopoOpcoes,
	FiltrosBacklog,
	FiltrosQuadro,
	NovaAtividade,
	OpcoesBacklog,
	OpcoesQuadro,
	Prioridade,
	RegistroAndamento,
} from '../../services/atividades/tipos.ts'
import {
	pessoaDaFonte,
	escopoConsulta,
	escopoCriacao,
	escopoEdicao,
} from './escopo.ts'
import { criarSeedQuadro, fonteEquipeDemo } from './seed.ts'
import type {
	AtividadeArmazenada,
	FonteEquipeBacklog,
	QuadroArmazenado,
} from './seed.ts'

export interface BacklogStoreOpcoes {
	fonteEquipe: () => FonteEquipeBacklog
	agora?: () => Date
}

/**
 * Fonte única de verdade do módulo demonstrativo: Backlog, Quadro, estado de
 * trabalho, histórico e Alocação vigente vivem aqui. Arquivar no Backlog e
 * mover no Quadro enxergam o mesmo dado.
 */
export interface BacklogStore {
	opcoes(ator: AtorBacklog | null): OpcoesBacklog
	capacidadesDaAtividade(
		ator: AtorBacklog | null,
		atividadeId: string,
	): CapacidadesBacklogAtividade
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
	opcoesQuadro(ator: AtorBacklog | null): OpcoesQuadro
	listarQuadro(
		ator: AtorBacklog | null,
		filtros: FiltrosQuadro,
	): AtividadeNoQuadro[]
	obterQuadro(ator: AtorBacklog | null, id: string): AtividadeNoQuadro
	transicionar(
		ator: AtorBacklog | null,
		id: string,
		para: EstadoAtividade,
		motivo?: string,
	): AtividadeNoQuadro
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
	dados: QuadroArmazenado,
): Atividade {
	const alocacao = atividade.alocacaoId
		? (dados.alocacoes.find((item) => item.id === atividade.alocacaoId) ??
			null)
		: null
	const sprint = alocacao
		? (dados.sprints.find((item) => item.id === alocacao.sprintId) ?? null)
		: null
	return {
		id: atividade.id,
		titulo: atividade.titulo,
		descricao: atividade.descricao,
		subsistemaIds: [...atividade.subsistemaIds],
		responsaveis: atividade.responsavelIds.map((id) =>
			pessoaDaFonte(fonte, id),
		),
		prazo: atividade.prazo,
		prioridade: atividade.prioridade ?? 'MEDIA',
		estimativa: atividade.estimativa,
		arquivada: atividade.arquivada,
		arquivamento: atividade.arquivamento
			? { ...atividade.arquivamento }
			: null,
		estado: atividade.estado,
		historico: atividade.historico.map((registro) => ({ ...registro })),
		alocacao: alocacao ? { ...alocacao } : null,
		sprint: sprint ? { ...sprint } : null,
		criadaEm: atividade.criadaEm,
		atualizadaEm: atividade.atualizadaEm,
	}
}

export function criarBacklogStore(opcoes: BacklogStoreOpcoes): BacklogStore {
	let dados = criarSeedQuadro(opcoes.fonteEquipe())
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
		const atividade = dados.atividades.find((item) => item.id === id)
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
			paraAtividade(atividade, fonte, dados),
			ator,
			ativos,
		)
	}

	function comCapacidades(
		atividade: Atividade,
		ator: AtorBacklog,
	): AtividadeNoQuadro {
		return {
			...atividade,
			capacidades: capacidadesCompletas(ator, {
				subsistemaIds: atividade.subsistemaIds,
				arquivada: atividade.arquivada,
				responsaveis: atividade.responsaveis,
				sprintEncerrada: atividade.sprint?.situacao === 'encerrada',
			}),
		}
	}

	function exigirVisivel(
		id: string,
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): AtividadeArmazenada {
		const atividade = encontrar(id)
		if (!visivel(atividade, ator, fonte))
			throw new ErroPermissao(
				'Esta atividade não está disponível para o seu perfil.',
			)
		return atividade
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

	function atualizarEstado(
		existente: AtividadeArmazenada,
		para: EstadoAtividade,
		ator: AtorBacklog,
		motivo?: string,
	) {
		const em = agora()
		const fonte = opcoes.fonteEquipe()
		const registro: RegistroAndamento = {
			id: `reg-${crypto.randomUUID()}`,
			de: existente.estado,
			para,
			autorId: ator.id,
			autorNome: pessoaDaFonte(fonte, ator.id).nome,
			em,
			contexto: 'quadro',
			...(motivo ? { motivo } : {}),
		}
		dados = {
			...dados,
			atividades: dados.atividades.map((item) =>
				item.id === existente.id
					? {
							...item,
							estado: para,
							historico: [...item.historico, registro],
							atualizadaEm: em,
						}
					: item,
			),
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
			const atividade = exigirVisivel(atividadeId, atual, fonte)
			return capacidadesDaAtividadePara(atual, atividade)
		},
		opcoesEdicao(ator, atividadeId) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const atividade = exigirVisivel(atividadeId, atual, fonte)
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
				dados.atividades
					// Atividade com Alocação vigente sai do Backlog.
					.filter((atividade) => !atividade.alocacaoId)
					.map((atividade) => paraAtividade(atividade, fonte, dados))
					.filter((atividade) =>
						atividadeVisivelPara(atividade, atual, ativos),
					),
				filtros,
			)
		},
		obter(ator, id) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const atividade = exigirVisivel(id, atual, fonte)
			return paraAtividade(atividade, fonte, dados)
		},
		criar(ator, entrada) {
			const atual = exigirAtor(ator)
			if (!capacidadesPorPerfil(atual.perfil).criar)
				throw new ErroPermissao(
					'Seu perfil não pode criar atividades no backlog.',
				)
			const fonte = opcoes.fonteEquipe()
			const nova = normalizarNova(entrada)
			const erros = validarAtividade(nova, contextoValidacao(fonte))
			if (Object.keys(erros).length)
				throw new ErroValidacao('Confira os campos indicados.', erros)
			if (!podeCriarAtividade(atual, nova.subsistemaIds))
				throw new ErroPermissao(
					nova.subsistemaIds.length > 1
						? 'Atividades compartilhadas são administradas apenas por Capitão ou Gestor.'
						: 'Você só pode criar atividades do seu próprio subsistema.',
				)
			const em = agora()
			const atividade: AtividadeArmazenada = {
				id: `atv-${crypto.randomUUID()}`,
				titulo: nova.titulo,
				descricao: nova.descricao ?? undefined,
				subsistemaIds: nova.subsistemaIds,
				responsavelIds: nova.responsavelIds ?? [],
				prazo: nova.prazo ?? null,
				prioridade: nova.prioridade as Prioridade,
				estimativa: nova.estimativa ?? null,
				arquivada: false,
				arquivamento: null,
				estado: 'nao-iniciada',
				historico: [],
				alocacaoId: null,
				criadaEm: em,
				atualizadaEm: em,
			}
			dados = {
				...dados,
				atividades: [...dados.atividades, atividade],
			}
			return paraAtividade(atividade, fonte, dados)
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
				prioridade: proposta.prioridade as Prioridade,
				estimativa: proposta.estimativa ?? null,
				atualizadaEm: agora(),
			}
			dados = {
				...dados,
				atividades: dados.atividades.map((item) =>
					item.id === id ? atualizada : item,
				),
			}
			return paraAtividade(atualizada, fonte, dados)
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
			dados = {
				...dados,
				atividades: dados.atividades.map((item) =>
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
				),
			}
		},
		opcoesQuadro(ator) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const sprint =
				dados.sprints.find(
					(item) => item.situacao === 'em-andamento',
				) ?? null
			return {
				capacidades: capacidadesQuadroPorPerfil(atual.perfil),
				consulta: escopoConsulta(atual, fonte),
				sprint: sprint ? { ...sprint } : null,
			}
		},
		listarQuadro(ator, filtros) {
			const atual = exigirAtor(ator)
			if (falharNaProximaConsulta) {
				falharNaProximaConsulta = false
				throw new Error(
					'Não foi possível carregar o quadro demonstrativo.',
				)
			}
			const fonte = opcoes.fonteEquipe()
			const ativos = new Set(
				fonte.subsistemas
					.filter((item) => item.ativo)
					.map((item) => item.id),
			)
			const itens = dados.atividades
				.filter(
					(atividade) =>
						!atividade.arquivada && !!atividade.alocacaoId,
				)
				.map((atividade) => paraAtividade(atividade, fonte, dados))
				.filter((atividade) =>
					atividadeVisivelPara(atividade, atual, ativos),
				)
				.map((atividade) => comCapacidades(atividade, atual))
			return filtrarQuadro(itens, filtros)
		},
		obterQuadro(ator, id) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const atividade = exigirVisivel(id, atual, fonte)
			if (atividade.arquivada)
				throw new ErroConflito(
					'Esta atividade está arquivada e não faz parte do Quadro.',
				)
			if (!atividade.alocacaoId)
				throw new ErroConflito(
					'Esta atividade não possui Alocação vigente e não está no Quadro.',
				)
			return comCapacidades(paraAtividade(atividade, fonte, dados), atual)
		},
		transicionar(ator, id, para, motivo) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const existente = exigirVisivel(id, atual, fonte)
			if (existente.arquivada)
				throw new ErroConflito(
					'Esta atividade está arquivada e não faz parte do Quadro.',
				)
			if (!existente.alocacaoId)
				throw new ErroConflito(
					'Esta atividade não possui Alocação vigente e não está no Quadro.',
				)
			const atividade = paraAtividade(existente, fonte, dados)
			if (atividade.sprint?.situacao === 'encerrada')
				throw new ErroConflito(
					'O resultado gravado no encerramento da Sprint não pode ser alterado pelo Quadro.',
				)
			const capacidades = capacidadesCompletas(atual, atividade)
			const exigeMotivo =
				para === 'em-andamento' && atividade.estado === 'concluida'
			if (exigeMotivo) {
				if (!capacidades.reabrir)
					throw new ErroPermissao(
						'Reabrir uma atividade concluída é exclusivo de Capitão, Gestor ou do Líder do subsistema exclusivo.',
					)
			} else if (!capacidades.atualizarAndamento) {
				throw new ErroPermissao(
					'Seu perfil não pode atualizar o andamento desta atividade.',
				)
			}
			if (atividade.estado === para)
				throw new ErroConflito(
					`A atividade já está em ${ROTULOS_ESTADO[para]}.`,
				)
			if (!transicaoPermitida(atividade.estado, para))
				throw new ErroConflito(
					`Transição inválida de ${ROTULOS_ESTADO[atividade.estado]} para ${ROTULOS_ESTADO[para]}.`,
				)
			if (exigeMotivo) {
				const texto = (motivo ?? '').trim()
				if (!texto)
					throw new ErroValidacao('Informe o motivo da reabertura.', {
						motivo: 'Informe o motivo da reabertura.',
					})
				if (texto.length > MOTIVO_MAXIMO)
					throw new ErroValidacao(
						`O motivo da reabertura deve ter até ${MOTIVO_MAXIMO} caracteres.`,
						{
							motivo: `O motivo da reabertura deve ter até ${MOTIVO_MAXIMO} caracteres.`,
						},
					)
				atualizarEstado(existente, para, atual, texto)
			} else {
				atualizarEstado(existente, para, atual)
			}
			return comCapacidades(
				paraAtividade(encontrar(id), fonte, dados),
				atual,
			)
		},
		simularFalhaNaProximaConsulta() {
			falharNaProximaConsulta = true
		},
		restaurar() {
			dados = criarSeedQuadro(opcoes.fonteEquipe())
		},
	}
}

let storeDemo: BacklogStore | null = null

export function obterBacklogStoreDemo(): BacklogStore {
	if (!storeDemo)
		storeDemo = criarBacklogStore({ fonteEquipe: fonteEquipeDemo })
	return storeDemo
}
