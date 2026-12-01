import {
	ErroConflito,
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import {
	MOTIVO_MAXIMO,
	NOME_SPRINT_MAXIMO,
	capacidadesCompletas,
	capacidadesDaAtividade as capacidadesDaAtividadePara,
	capacidadesPorPerfil,
	capacidadesQuadroPorPerfil,
	capacidadesSprintsPorPerfil,
	atividadeVisivelPara,
	filtrarBacklog,
	filtrarQuadro,
	impedimentosAlocacao,
	normalizarTexto,
	ordenarSprints,
	podeCriarAtividade,
	transicaoPermitida,
	validarAtividade,
	validarPeriodoSprint,
} from '../../services/atividades/regras.ts'
import { ROTULOS_ESTADO } from '../../services/atividades/tipos.ts'
import type {
	AlteracaoAtividade,
	AlteracaoSprint,
	Atividade,
	AtividadeNoQuadro,
	AtorBacklog,
	CapacidadesAtividade,
	CapacidadesBacklogAtividade,
	CapacidadesSprints,
	ConfirmacaoSprint,
	ErrosAtividade,
	ErrosSprint,
	EstadoAtividade,
	EscopoOpcoes,
	FiltrosBacklog,
	FiltrosQuadro,
	FiltrosSprints,
	NovaAtividade,
	NovaSprint,
	OpcaoSprint,
	OpcoesBacklog,
	OpcoesQuadro,
	Prioridade,
	OpcoesSprints,
	RegistroAndamento,
	SprintDetalhe,
} from '../../services/atividades/tipos.ts'
import {
	pessoaDaFonte,
	escopoConsulta,
	escopoCriacao,
	escopoEdicao,
} from './escopo.ts'
import { criarSeedQuadro, fonteEquipeDemo } from './seed.ts'
import type {
	AlocacaoArmazenada,
	AtividadeArmazenada,
	FonteEquipeBacklog,
	QuadroArmazenado,
	SprintArmazenada,
} from './seed.ts'

export interface BacklogStoreOpcoes {
	fonteEquipe: () => FonteEquipeBacklog
	agora?: () => Date
	/** Semente alternativa do módulo, usada apenas por testes. */
	seed?: () => QuadroArmazenado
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
	opcoesSprints(ator: AtorBacklog | null): OpcoesSprints
	listarSprints(
		ator: AtorBacklog | null,
		filtros: FiltrosSprints,
	): OpcaoSprint[]
	obterSprint(ator: AtorBacklog | null, id: string): SprintDetalhe
	criarSprint(ator: AtorBacklog | null, entrada: NovaSprint): SprintDetalhe
	editarSprint(
		ator: AtorBacklog | null,
		id: string,
		alteracoes: AlteracaoSprint,
	): SprintDetalhe
	iniciarSprint(
		ator: AtorBacklog | null,
		id: string,
		confirmacao: ConfirmacaoSprint,
	): SprintDetalhe
	alocarAtividade(
		ator: AtorBacklog | null,
		sprintId: string,
		atividadeId: string,
	): SprintDetalhe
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
	const semear = opcoes.seed ?? (() => criarSeedQuadro(opcoes.fonteEquipe()))
	let dados = semear()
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

	function ativosDaFonte(fonte: FonteEquipeBacklog): Set<string> {
		return new Set(
			fonte.subsistemas
				.filter((item) => item.ativo)
				.map((item) => item.id),
		)
	}

	function encontrarSprint(id: string): SprintArmazenada {
		const sprint = dados.sprints.find((item) => item.id === id)
		if (!sprint) throw new ErroConflito('A Sprint não foi encontrada.')
		return sprint
	}

	function validarDadosSprint(
		nome: string,
		inicioPlanejado: string,
		fimPlanejado: string,
	): ErrosSprint {
		const erros: ErrosSprint = {}
		if (!nome) erros.nome = 'Informe o nome da Sprint.'
		else if (nome.length > NOME_SPRINT_MAXIMO)
			erros.nome = `O nome da Sprint deve ter até ${NOME_SPRINT_MAXIMO} caracteres.`
		Object.assign(
			erros,
			validarPeriodoSprint(inicioPlanejado, fimPlanejado),
		)
		return erros
	}

	function exigirCapacidadeSprints(
		ator: AtorBacklog | null,
		capacidade: keyof Omit<CapacidadesSprints, 'consultar'>,
		mensagem: string,
	): AtorBacklog {
		const atual = exigirAtor(ator)
		if (!capacidadesSprintsPorPerfil(atual.perfil)[capacidade])
			throw new ErroPermissao(mensagem)
		return atual
	}

	function atividadesVisiveis(
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): Atividade[] {
		const ativos = ativosDaFonte(fonte)
		return dados.atividades
			.map((atividade) => paraAtividade(atividade, fonte, dados))
			.filter((atividade) =>
				atividadeVisivelPara(atividade, ator, ativos),
			)
	}

	function resumoDaSprint(
		sprint: SprintArmazenada,
		atividades: Atividade[],
	): OpcaoSprint {
		return {
			...sprint,
			totalAtividades: atividades.filter(
				(atividade) =>
					!atividade.arquivada && atividade.sprint?.id === sprint.id,
			).length,
		}
	}

	function resumosDeSprints(
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): OpcaoSprint[] {
		const atividades = atividadesVisiveis(ator, fonte)
		const administrador =
			ator.perfil === 'capitao' || ator.perfil === 'gestor'
		return ordenarSprints(
			dados.sprints
				.filter(
					(sprint) =>
						administrador ||
						atividades.some(
							(atividade) =>
								!atividade.arquivada &&
								atividade.sprint?.id === sprint.id,
						),
				)
				.map((sprint) => resumoDaSprint(sprint, atividades)),
		)
	}

	function detalheDaSprint(
		sprint: SprintArmazenada,
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): SprintDetalhe {
		const ativos = ativosDaFonte(fonte)
		const atividades = dados.atividades
			.map((atividade) => paraAtividade(atividade, fonte, dados))
			.filter(
				(atividade) =>
					!atividade.arquivada && atividade.sprint?.id === sprint.id,
			)
			.filter((atividade) =>
				atividadeVisivelPara(atividade, ator, ativos),
			)
			.map((atividade) => comCapacidades(atividade, ator))
		if (
			ator.perfil !== 'capitao' &&
			ator.perfil !== 'gestor' &&
			atividades.length === 0
		)
			throw new ErroPermissao(
				'Esta Sprint não está disponível para o seu perfil.',
			)
		return {
			...sprint,
			atividades: filtrarQuadro(atividades, {}),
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
		opcoesSprints(ator) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const sprints = resumosDeSprints(atual, fonte)
			return {
				capacidades: capacidadesSprintsPorPerfil(atual.perfil),
				sprints,
				disponiveis: sprints.filter(
					(sprint) => sprint.situacao !== 'encerrada',
				),
			}
		},
		listarSprints(ator, filtros) {
			const atual = exigirAtor(ator)
			if (falharNaProximaConsulta) {
				falharNaProximaConsulta = false
				throw new Error(
					'Não foi possível carregar as Sprints demonstrativas.',
				)
			}
			const fonte = opcoes.fonteEquipe()
			const busca = normalizarTexto(filtros.busca ?? '')
			const situacao = filtros.situacao ?? null
			return resumosDeSprints(atual, fonte).filter(
				(sprint) =>
					(!situacao || sprint.situacao === situacao) &&
					(!busca || normalizarTexto(sprint.nome).includes(busca)),
			)
		},
		obterSprint(ator, id) {
			const atual = exigirAtor(ator)
			return detalheDaSprint(
				encontrarSprint(id),
				atual,
				opcoes.fonteEquipe(),
			)
		},
		criarSprint(ator, entrada) {
			const atual = exigirCapacidadeSprints(
				ator,
				'criar',
				'Seu perfil não pode criar Sprints.',
			)
			const nome = (entrada.nome ?? '').trim()
			const inicioPlanejado = (entrada.inicioPlanejado ?? '').trim()
			const fimPlanejado = (entrada.fimPlanejado ?? '').trim()
			const erros = validarDadosSprint(
				nome,
				inicioPlanejado,
				fimPlanejado,
			)
			if (Object.keys(erros).length)
				throw new ErroValidacao('Confira os campos indicados.', erros)
			const sprint: SprintArmazenada = {
				id: `spr-${crypto.randomUUID()}`,
				nome,
				objetivo: entrada.objetivo?.trim() || null,
				situacao: 'planejada',
				inicioPlanejado,
				fimPlanejado,
				inicioEfetivo: null,
				fimEfetivo: null,
			}
			dados = { ...dados, sprints: [...dados.sprints, sprint] }
			return detalheDaSprint(sprint, atual, opcoes.fonteEquipe())
		},
		editarSprint(ator, id, alteracoes) {
			const atual = exigirCapacidadeSprints(
				ator,
				'editar',
				'Seu perfil não pode editar Sprints.',
			)
			const existente = encontrarSprint(id)
			if (existente.situacao === 'encerrada')
				throw new ErroConflito('Sprints encerradas são imutáveis.')
			const nome = (alteracoes.nome ?? existente.nome).trim()
			const objetivo =
				alteracoes.objetivo !== undefined
					? alteracoes.objetivo?.trim() || null
					: (existente.objetivo ?? null)
			if (
				existente.situacao === 'em-andamento' &&
				alteracoes.inicioPlanejado !== undefined &&
				alteracoes.inicioPlanejado !== existente.inicioPlanejado
			)
				throw new ErroValidacao(
					'O início planejado não pode ser alterado após iniciar a Sprint.',
					{
						inicioPlanejado:
							'O início planejado não pode ser alterado após iniciar a Sprint.',
					},
				)
			const inicioPlanejado = (
				alteracoes.inicioPlanejado ?? existente.inicioPlanejado
			).trim()
			const fimPlanejado = (
				alteracoes.fimPlanejado ?? existente.fimPlanejado
			).trim()
			const erros = validarDadosSprint(
				nome,
				inicioPlanejado,
				fimPlanejado,
			)
			if (Object.keys(erros).length)
				throw new ErroValidacao('Confira os campos indicados.', erros)
			dados = {
				...dados,
				sprints: dados.sprints.map((item) =>
					item.id === id
						? {
								...item,
								nome,
								objetivo,
								inicioPlanejado,
								fimPlanejado,
							}
						: item,
				),
			}
			return detalheDaSprint(
				encontrarSprint(id),
				atual,
				opcoes.fonteEquipe(),
			)
		},
		iniciarSprint(ator, id, confirmacao) {
			const atual = exigirCapacidadeSprints(
				ator,
				'iniciar',
				'Seu perfil não pode iniciar Sprints.',
			)
			const sprint = encontrarSprint(id)
			if (sprint.situacao === 'encerrada')
				throw new ErroConflito('Sprints encerradas são imutáveis.')
			if (sprint.situacao === 'em-andamento')
				throw new ErroConflito('Esta Sprint já está em andamento.')
			if (confirmacao?.confirmado !== true)
				throw new ErroValidacao('Confirme o início da Sprint.', {
					confirmacao: 'Confirme o início da Sprint.',
				})
			const emAndamento = dados.sprints.find(
				(item) => item.situacao === 'em-andamento',
			)
			if (emAndamento)
				throw new ErroConflito(
					`A ${emAndamento.nome} já está em andamento. Encerre-a antes de iniciar outra.`,
				)
			const em = agora()
			dados = {
				...dados,
				sprints: dados.sprints.map((item) =>
					item.id === id
						? {
								...item,
								situacao: 'em-andamento',
								inicioEfetivo: em,
								fimEfetivo: null,
							}
						: item,
				),
			}
			return detalheDaSprint(
				encontrarSprint(id),
				atual,
				opcoes.fonteEquipe(),
			)
		},
		alocarAtividade(ator, sprintId, atividadeId) {
			const atual = exigirCapacidadeSprints(
				ator,
				'alocar',
				'Seu perfil não pode alocar atividades em Sprints.',
			)
			const fonte = opcoes.fonteEquipe()
			const sprint = encontrarSprint(sprintId)
			if (sprint.situacao === 'encerrada')
				throw new ErroConflito(
					'Sprints encerradas são imutáveis: não é possível alocar atividades.',
				)
			const atividade = exigirVisivel(atividadeId, atual, fonte)
			if (atividade.arquivada)
				throw new ErroConflito(
					'Atividades arquivadas não podem ser alocadas.',
				)
			if (atividade.alocacaoId)
				throw new ErroConflito(
					'Esta atividade já possui uma Alocação vigente.',
				)
			const impedimentos = impedimentosAlocacao(
				paraAtividade(atividade, fonte, dados),
			)
			if (impedimentos.length) {
				const campos: ErrosAtividade = {}
				for (const impedimento of impedimentos) {
					const campo =
						impedimento.campo === 'responsavel'
							? 'responsavelIds'
							: impedimento.campo
					campos[campo] = impedimento.mensagem
				}
				throw new ErroValidacao(
					'A atividade não atende aos requisitos de Alocação.',
					campos,
				)
			}
			const em = agora()
			const alocacao: AlocacaoArmazenada = {
				id: `aloc-${crypto.randomUUID()}`,
				atividadeId: atividade.id,
				sprintId: sprint.id,
			}
			dados = {
				...dados,
				alocacoes: [...dados.alocacoes, alocacao],
				atividades: dados.atividades.map((item) =>
					item.id === atividade.id
						? {
								...item,
								alocacaoId: alocacao.id,
								atualizadaEm: em,
							}
						: item,
				),
			}
			return detalheDaSprint(
				encontrarSprint(sprintId),
				atual,
				opcoes.fonteEquipe(),
			)
		},
		simularFalhaNaProximaConsulta() {
			falharNaProximaConsulta = true
		},
		restaurar() {
			dados = semear()
		},
	}
}

let storeDemo: BacklogStore | null = null

export function obterBacklogStoreDemo(): BacklogStore {
	if (!storeDemo)
		storeDemo = criarBacklogStore({ fonteEquipe: fonteEquipeDemo })
	return storeDemo
}
