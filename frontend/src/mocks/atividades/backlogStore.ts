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
import {
	ROTULOS_ESTADO,
	TIPOS_INDICACAO,
} from '../../services/atividades/tipos.ts'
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
	DestinoPendencia,
	EntradaEncerramentoSprint,
	EntradaRetiradaSprint,
	ErrosAtividade,
	ErrosSprint,
	EstadoAtividade,
	EscopoOpcoes,
	FiltrosBacklog,
	FiltrosIndicacoes,
	FiltrosQuadro,
	FiltrosSprints,
	Indicacao,
	ItemResultadoSprint,
	NovaAtividade,
	NovaSprint,
	OpcaoSprint,
	OpcoesBacklog,
	OpcoesIndicacoes,
	OpcoesQuadro,
	Prioridade,
	OpcoesSprints,
	PassagemAlocacao,
	PendenciaSprint,
	RegistroAndamento,
	ResultadoAlocacao,
	ResultadoSprint,
	SituacaoSprint,
	SprintDetalhe,
	TipoIndicacao,
} from '../../services/atividades/tipos.ts'
import {
	calcularIndicacoes,
	ordenarIndicacoes,
} from '../../services/atividades/indicacoesRegras.ts'
import { hojeEmSaoPaulo } from '../../services/atividades/datas.ts'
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
	FechamentoAlocacao,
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
	listarPendencias(
		ator: AtorBacklog | null,
		sprintId: string,
	): PendenciaSprint[]
	retirarAtividade(
		ator: AtorBacklog | null,
		sprintId: string,
		atividadeId: string,
		entrada: EntradaRetiradaSprint,
	): SprintDetalhe
	encerrarSprint(
		ator: AtorBacklog | null,
		sprintId: string,
		entrada: EntradaEncerramentoSprint,
	): ResultadoSprint
	obterResultado(ator: AtorBacklog | null, sprintId: string): ResultadoSprint
	opcoesIndicacoes(ator: AtorBacklog | null): OpcoesIndicacoes
	listarIndicacoes(
		ator: AtorBacklog | null,
		filtros: FiltrosIndicacoes,
	): Indicacao[]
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

	const dataAgora = () => (opcoes.agora ?? (() => new Date()))()
	const agora = () => dataAgora().toISOString()
	const hoje = () => hojeEmSaoPaulo(dataAgora())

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

	/** Indicações derivadas do estado compartilhado e do escopo visível. */
	function indicacoesPara(
		ator: AtorBacklog,
		atividades: readonly Atividade[],
	): Indicacao[] {
		const sprintsVisiveis =
			ator.perfil === 'capitao' || ator.perfil === 'gestor'
				? dados.sprints
				: dados.sprints.filter((sprint) =>
						atividades.some(
							(atividade) =>
								!atividade.arquivada &&
								atividade.sprint?.id === sprint.id,
						),
					)
		return ordenarIndicacoes(
			calcularIndicacoes({
				atividades,
				sprints: sprintsVisiveis,
				alocacoes: dados.alocacoes,
				hoje: hoje(),
			}),
		)
	}

	/**
	 * Filtros por Atividade são aplicados depois do cálculo: indicação sem
	 * Atividade (data final da Sprint) só aparece nos filtros de tipo/Sprint.
	 */
	function filtrarIndicacoes(
		indicacoes: readonly Indicacao[],
		atividades: readonly Atividade[],
		filtros: FiltrosIndicacoes,
	): Indicacao[] {
		const porId = new Map(
			atividades.map((atividade) => [atividade.id, atividade]),
		)
		return indicacoes.filter((indicacao) => {
			if (filtros.tipo && indicacao.tipo !== filtros.tipo) return false
			if (filtros.sprintId && indicacao.sprintId !== filtros.sprintId)
				return false
			const atividade = indicacao.atividadeId
				? (porId.get(indicacao.atividadeId) ?? null)
				: null
			if (
				filtros.subsistemaId &&
				!atividade?.subsistemaIds.includes(filtros.subsistemaId)
			)
				return false
			if (
				filtros.responsavelId &&
				!atividade?.responsaveis.some(
					(pessoa) => pessoa.id === filtros.responsavelId,
				)
			)
				return false
			return true
		})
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

	function exigirSprintVisivel(
		ator: AtorBacklog,
		sprintId: string,
		fonte: FonteEquipeBacklog,
	): void {
		if (ator.perfil === 'capitao' || ator.perfil === 'gestor') return
		if (!resumosDeSprints(ator, fonte).some((item) => item.id === sprintId))
			throw new ErroPermissao(
				'Esta Sprint não está disponível para o seu perfil.',
			)
	}

	function detalheDaSprint(
		sprint: SprintArmazenada,
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): SprintDetalhe {
		exigirSprintVisivel(ator, sprint.id, fonte)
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
		return {
			...sprint,
			atividades: filtrarQuadro(atividades, {}),
		}
	}

	function alocacaoVigente(
		atividade: AtividadeArmazenada,
	): AlocacaoArmazenada | null {
		if (!atividade.alocacaoId) return null
		return (
			dados.alocacoes.find((item) => item.id === atividade.alocacaoId) ??
			null
		)
	}

	/**
	 * Destino aceito pela retirada e pelo encerramento: o Backlog ou uma Sprint
	 * planejada diferente da atual. Sprints em andamento e encerradas recusam.
	 */
	function validarDestino(
		destino: DestinoPendencia | null | undefined,
		sprintAtualId: string,
	): string | null {
		if (!destino) return 'Selecione o destino da pendência.'
		if (destino.tipo === 'backlog') return null
		if (!destino.sprintId) return 'Selecione a Sprint de destino.'
		if (destino.sprintId === sprintAtualId)
			return 'Escolha um destino diferente da Sprint atual.'
		const sprint = dados.sprints.find(
			(item) => item.id === destino.sprintId,
		)
		if (!sprint) return 'A Sprint de destino não foi encontrada.'
		if (sprint.situacao === 'em-andamento')
			return 'Escolha o Backlog ou uma Sprint planejada.'
		if (sprint.situacao === 'encerrada')
			return 'Sprints encerradas não aceitam novas Alocações.'
		return null
	}

	/**
	 * Passagens históricas preservadas: cada Alocação já encerrada rende uma
	 * passagem com origem, estado e prazo do momento do fechamento.
	 */
	function passagensDaAtividade(atividadeId: string): PassagemAlocacao[] {
		const passagens: PassagemAlocacao[] = []
		for (const alocacao of dados.alocacoes) {
			if (alocacao.atividadeId !== atividadeId) continue
			const fechamento = alocacao.fechamento
			if (!fechamento) continue
			const sprint = dados.sprints.find(
				(item) => item.id === alocacao.sprintId,
			)
			if (!sprint) continue
			passagens.push({
				sprintId: sprint.id,
				sprintNome: sprint.nome,
				inicioPlanejado: sprint.inicioPlanejado,
				fimPlanejado: sprint.fimPlanejado,
				estadoNoMomento: fechamento.estadoNoMomento,
				prazo: fechamento.prazo,
				motivo: fechamento.motivo,
				autorNome: fechamento.autorNome,
				em: fechamento.em,
				resultado: alocacao.resultado ?? null,
				destino: fechamento.destino ?? null,
			})
		}
		return passagens.sort((a, b) => a.em.localeCompare(b.em))
	}

	function resultadoDaSprint(
		sprint: SprintArmazenada,
		ator: AtorBacklog,
		fonte: FonteEquipeBacklog,
	): ResultadoSprint {
		exigirSprintVisivel(ator, sprint.id, fonte)
		const ativos = ativosDaFonte(fonte)
		const itens: ItemResultadoSprint[] = []
		for (const alocacao of dados.alocacoes) {
			if (alocacao.sprintId !== sprint.id) continue
			const armazenada = dados.atividades.find(
				(item) => item.id === alocacao.atividadeId,
			)
			if (!armazenada) continue
			const atividade = paraAtividade(armazenada, fonte, dados)
			if (!atividadeVisivelPara(atividade, ator, ativos)) continue
			const fechamento = alocacao.fechamento
			const retirada =
				fechamento?.contexto === 'retirada-sprint'
					? {
							motivo: fechamento.motivo ?? '',
							autorNome: fechamento.autorNome,
							em: fechamento.em,
							destino:
								fechamento.destino ??
								({ tipo: 'backlog' } as const),
						}
					: null
			itens.push({
				atividadeId: atividade.id,
				titulo: atividade.titulo,
				// Estado de trabalho de hoje, separado do resultado histórico.
				estadoAtual: atividade.estado,
				resultado: alocacao.resultado ?? null,
				retirada,
				passagens: passagensDaAtividade(atividade.id),
				prazo: fechamento?.prazo ?? atividade.prazo,
				destino: fechamento?.destino ?? null,
			})
		}
		return {
			sprint: { ...sprint },
			itens: itens.sort((a, b) =>
				a.titulo.localeCompare(b.titulo, 'pt-BR'),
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
		listarPendencias(ator, sprintId) {
			const atual = exigirAtor(ator)
			const sprint = encontrarSprint(sprintId)
			const fonte = opcoes.fonteEquipe()
			const ativos = ativosDaFonte(fonte)
			const pendencias: PendenciaSprint[] = []
			for (const atividade of dados.atividades) {
				if (atividade.arquivada) continue
				if (atividade.estado === 'concluida') continue
				if (alocacaoVigente(atividade)?.sprintId !== sprint.id) continue
				const resolvida = paraAtividade(atividade, fonte, dados)
				if (!atividadeVisivelPara(resolvida, atual, ativos)) continue
				pendencias.push({
					atividade: comCapacidades(resolvida, atual),
				})
			}
			return pendencias.sort((a, b) =>
				a.atividade.titulo.localeCompare(b.atividade.titulo, 'pt-BR'),
			)
		},
		retirarAtividade(ator, sprintId, atividadeId, entrada) {
			// Permissão → Sprint existe → não encerrada → alocada nesta Sprint
			// → motivo → destino.
			const atual = exigirCapacidadeSprints(
				ator,
				'retirar',
				'Seu perfil não pode retirar atividades de Sprints.',
			)
			const sprint = encontrarSprint(sprintId)
			if (sprint.situacao === 'encerrada')
				throw new ErroConflito(
					'Sprints encerradas são imutáveis: não é possível retirar atividades.',
				)
			const atividade = encontrar(atividadeId)
			const alocacao = alocacaoVigente(atividade)
			if (!alocacao || alocacao.sprintId !== sprint.id)
				throw new ErroConflito(
					'A atividade não está alocada nesta Sprint.',
				)
			if (atividade.arquivada)
				throw new ErroConflito(
					'Atividades arquivadas não fazem parte do Quadro.',
				)
			if (atividade.estado === 'concluida')
				throw new ErroConflito(
					'Atividades concluídas não podem ser retiradas da Sprint.',
				)
			const motivo = (entrada.motivo ?? '').trim()
			if (!motivo)
				throw new ErroValidacao('Informe o motivo da retirada.', {
					motivo: 'Informe o motivo da retirada.',
				})
			if (motivo.length > MOTIVO_MAXIMO)
				throw new ErroValidacao(
					`O motivo da retirada deve ter até ${MOTIVO_MAXIMO} caracteres.`,
					{
						motivo: `O motivo da retirada deve ter até ${MOTIVO_MAXIMO} caracteres.`,
					},
				)
			const erroDestino = validarDestino(entrada.destino, sprint.id)
			if (erroDestino)
				throw new ErroValidacao(erroDestino, {
					destino: erroDestino,
				})
			const destino = entrada.destino
			const fonte = opcoes.fonteEquipe()
			if (destino.tipo === 'sprint') {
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
						'A atividade não atende aos requisitos da nova Alocação.',
						campos,
					)
				}
			}
			const autorNome = pessoaDaFonte(fonte, atual.id).nome
			const em = agora()
			const resultado: ResultadoAlocacao = 'nao-concluida'
			const registro: RegistroAndamento = {
				id: `reg-${crypto.randomUUID()}`,
				de: atividade.estado,
				para: atividade.estado,
				motivo,
				autorId: atual.id,
				autorNome,
				em,
				contexto: 'retirada-sprint',
				resultado,
				destino,
			}
			const fechamento: FechamentoAlocacao = {
				em,
				estadoNoMomento: atividade.estado,
				prazo: atividade.prazo,
				motivo,
				autorId: atual.id,
				autorNome,
				contexto: 'retirada-sprint',
				destino,
			}
			const novaAlocacao: AlocacaoArmazenada | null =
				destino.tipo === 'sprint'
					? {
							id: `aloc-${crypto.randomUUID()}`,
							atividadeId: atividade.id,
							sprintId: destino.sprintId,
						}
					: null
			dados = {
				...dados,
				alocacoes: [
					...dados.alocacoes.map((item) =>
						item.id === alocacao.id
							? {
									...item,
									resultado,
									fechamento,
								}
							: item,
					),
					...(novaAlocacao ? [novaAlocacao] : []),
				],
				atividades: dados.atividades.map((item) =>
					item.id === atividade.id
						? {
								...item,
								// Estado e prazo são preservados na transferência.
								alocacaoId: novaAlocacao?.id ?? null,
								historico: [...item.historico, registro],
								atualizadaEm: em,
							}
						: item,
				),
			}
			return detalheDaSprint(sprint, atual, opcoes.fonteEquipe())
		},
		encerrarSprint(ator, sprintId, entrada) {
			// Permissão → Sprint existe → não encerrada → confirmação →
			// todos os destinos válidos antes de alterar qualquer coisa.
			const atual = exigirCapacidadeSprints(
				ator,
				'encerrar',
				'Seu perfil não pode encerrar Sprints.',
			)
			const sprint = encontrarSprint(sprintId)
			if (sprint.situacao === 'encerrada')
				throw new ErroConflito('Sprints encerradas são imutáveis.')
			if (sprint.situacao !== 'em-andamento')
				throw new ErroConflito(
					'Apenas Sprints em andamento podem ser encerradas.',
				)
			if (entrada?.confirmado !== true)
				throw new ErroValidacao('Confirme o encerramento da Sprint.', {
					confirmacao: 'Confirme o encerramento da Sprint.',
				})
			const destinos = entrada.destinos ?? {}
			const fonte = opcoes.fonteEquipe()
			const pendencias = dados.atividades.filter(
				(atividade) =>
					!atividade.arquivada &&
					atividade.estado !== 'concluida' &&
					alocacaoVigente(atividade)?.sprintId === sprint.id,
			)
			const campos: ErrosAtividade = {}
			const destinoPorAtividade = new Map<string, DestinoPendencia>()
			for (const pendencia of pendencias) {
				const destino = destinos[pendencia.id]
				const mensagem = validarDestino(destino, sprint.id)
				if (mensagem) campos[pendencia.id] = mensagem
				else if (destino?.tipo === 'sprint') {
					const impedimentos = impedimentosAlocacao(
						paraAtividade(pendencia, fonte, dados),
					)
					if (impedimentos.length)
						campos[pendencia.id] = impedimentos
							.map((item) => item.mensagem)
							.join(' ')
					else destinoPorAtividade.set(pendencia.id, destino)
				} else if (destino) {
					destinoPorAtividade.set(pendencia.id, destino)
				}
			}
			if (Object.keys(campos).length)
				throw new ErroValidacao(
					'Revise os destinos das pendências antes de encerrar.',
					campos,
				)
			const autorNome = pessoaDaFonte(fonte, atual.id).nome
			const em = agora()
			const fechamentos = new Map<string, FechamentoAlocacao>()
			const resultados = new Map<string, ResultadoAlocacao>()
			const novasAlocacoes: AlocacaoArmazenada[] = []
			const alocacaoDestino = new Map<string, string | null>()
			for (const atividade of dados.atividades) {
				if (atividade.arquivada) continue
				const alocacao = alocacaoVigente(atividade)
				if (!alocacao || alocacao.sprintId !== sprint.id) continue
				const concluida = atividade.estado === 'concluida'
				const destino = concluida
					? undefined
					: destinoPorAtividade.get(atividade.id)
				if (!concluida && !destino) continue
				const motivo = concluida
					? 'Atividade concluída ao fim da Sprint.'
					: 'Sprint encerrada com a atividade pendente.'
				fechamentos.set(alocacao.id, {
					em,
					estadoNoMomento: atividade.estado,
					prazo: atividade.prazo,
					motivo,
					autorId: atual.id,
					autorNome,
					contexto: 'encerramento-sprint',
					...(destino ? { destino } : {}),
				})
				resultados.set(
					alocacao.id,
					concluida ? 'concluida' : 'nao-concluida',
				)
				if (!concluida && destino) {
					if (destino.tipo === 'sprint') {
						const nova: AlocacaoArmazenada = {
							id: `aloc-${crypto.randomUUID()}`,
							atividadeId: atividade.id,
							sprintId: destino.sprintId,
						}
						novasAlocacoes.push(nova)
						alocacaoDestino.set(atividade.id, nova.id)
					} else {
						alocacaoDestino.set(atividade.id, null)
					}
				}
			}
			const registros = new Map<string, RegistroAndamento>()
			for (const atividade of dados.atividades) {
				const alocacao = alocacaoVigente(atividade)
				if (!alocacao) continue
				const fechamento = fechamentos.get(alocacao.id)
				if (!fechamento) continue
				registros.set(atividade.id, {
					id: `reg-${crypto.randomUUID()}`,
					de: atividade.estado,
					para: atividade.estado,
					...(fechamento.motivo ? { motivo: fechamento.motivo } : {}),
					autorId: atual.id,
					autorNome,
					em,
					contexto: 'encerramento-sprint',
					resultado:
						atividade.estado === 'concluida'
							? 'concluida'
							: 'nao-concluida',
					...(fechamento.destino
						? { destino: fechamento.destino }
						: {}),
				})
			}
			dados = {
				...dados,
				sprints: dados.sprints.map((item) =>
					item.id === sprint.id
						? {
								...item,
								situacao: 'encerrada' as SituacaoSprint,
								fimEfetivo: em,
							}
						: item,
				),
				alocacoes: [
					...dados.alocacoes.map((item) => {
						const fechamento = fechamentos.get(item.id)
						if (!fechamento) return item
						const resultado: ResultadoAlocacao =
							resultados.get(item.id) ?? 'nao-concluida'
						return {
							...item,
							resultado,
							fechamento,
						}
					}),
					...novasAlocacoes,
				],
				atividades: dados.atividades.map((item) => {
					const registro = registros.get(item.id)
					if (!registro) return item
					const concluida = item.estado === 'concluida'
					return {
						...item,
						alocacaoId: concluida
							? item.alocacaoId
							: (alocacaoDestino.get(item.id) ?? null),
						historico: [...item.historico, registro],
						atualizadaEm: em,
					}
				}),
			}
			return resultadoDaSprint(
				encontrarSprint(sprint.id),
				atual,
				opcoes.fonteEquipe(),
			)
		},
		obterResultado(ator, sprintId) {
			const atual = exigirAtor(ator)
			return resultadoDaSprint(
				encontrarSprint(sprintId),
				atual,
				opcoes.fonteEquipe(),
			)
		},
		opcoesIndicacoes(ator) {
			const atual = exigirAtor(ator)
			const fonte = opcoes.fonteEquipe()
			const indicacoes = indicacoesPara(
				atual,
				atividadesVisiveis(atual, fonte),
			)
			const porTipo = Object.fromEntries(
				TIPOS_INDICACAO.map((tipo) => [tipo, 0]),
			) as Record<TipoIndicacao, number>
			for (const indicacao of indicacoes) porTipo[indicacao.tipo] += 1
			return { total: indicacoes.length, porTipo }
		},
		listarIndicacoes(ator, filtros) {
			const atual = exigirAtor(ator)
			if (falharNaProximaConsulta) {
				falharNaProximaConsulta = false
				throw new Error(
					'Não foi possível carregar as indicações demonstrativas.',
				)
			}
			const fonte = opcoes.fonteEquipe()
			const atividades = atividadesVisiveis(atual, fonte)
			return filtrarIndicacoes(
				indicacoesPara(atual, atividades),
				atividades,
				filtros,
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
