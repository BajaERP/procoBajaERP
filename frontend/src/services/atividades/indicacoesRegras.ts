import {
	dataIsoValida,
	formatarData,
	hojeEmSaoPaulo,
	meioDaSprint,
} from './datas.ts'
import type {
	Alocacao,
	DestinoPendencia,
	EstadoAtividade,
	GravidadeIndicacao,
	Indicacao,
	OpcaoPessoa,
	RegistroAndamento,
	ResultadoAlocacao,
	Sprint,
	TipoIndicacao,
} from './tipos.ts'
import { ROTULOS_ESTADO } from './tipos.ts'

/**
 * Entrada estrutural mínima de `calcularIndicacoes`. O store demonstrativo e a
 * API entregam objetos maiores; os campos extras são ignorados.
 */
export interface AtividadeIndicacao {
	id: string
	titulo: string
	estado: EstadoAtividade
	prazo: string | null
	arquivada: boolean
	responsaveis: OpcaoPessoa[]
	historico: RegistroAndamento[]
	alocacao: Alocacao | null
	sprint: Sprint | null
}

export interface FechamentoIndicacao {
	contexto: 'retirada-sprint' | 'encerramento-sprint'
	destino?: DestinoPendencia
	em: string
}

export interface AlocacaoIndicacao {
	id: string
	atividadeId: string
	sprintId: string
	resultado?: ResultadoAlocacao
	fechamento?: FechamentoIndicacao
}

export interface EntradaIndicacoes {
	atividades: readonly AtividadeIndicacao[]
	sprints: readonly Sprint[]
	alocacoes: readonly AlocacaoIndicacao[]
	/** Data de hoje em `America/Sao_Paulo` (`aaaa-mm-dd`). */
	hoje: string
}

const GRAVIDADE_POR_TIPO: Record<TipoIndicacao, GravidadeIndicacao> = {
	'pouco-progresso': 'atencao',
	atraso: 'atraso',
	'data-final': 'atencao',
	transferida: 'informativa',
	'sem-responsavel': 'atencao',
}

interface Transferencia {
	origemId: string | null
	destinoId: string
	em: string
}

function destinoDeTransferencia(
	fechamento: FechamentoIndicacao | undefined,
): string | null {
	const destino = fechamento?.destino
	return destino?.tipo === 'sprint' ? destino.sprintId : null
}

function inferirOrigem(
	atividade: AtividadeIndicacao,
	destinoId: string,
	alocacoes: readonly AlocacaoIndicacao[],
): string | null {
	const daAtividade = alocacoes.filter(
		(item) =>
			item.atividadeId === atividade.id && item.sprintId !== destinoId,
	)
	const anterior = daAtividade.find(
		(item) => item.sprintId !== atividade.sprint?.id,
	)
	return anterior?.sprintId ?? daAtividade[0]?.sprintId ?? null
}

/**
 * Transferências entre Sprints de uma Atividade. A origem vem da Alocação
 * fechada e o destino do fechamento; quando só o histórico registra a
 * retirada, a origem é inferida pelas demais Alocações da Atividade.
 */
function transferenciasDaAtividade(
	atividade: AtividadeIndicacao,
	alocacoes: readonly AlocacaoIndicacao[],
): Transferencia[] {
	const daAlocacao: Transferencia[] = []
	for (const item of alocacoes) {
		if (item.atividadeId !== atividade.id) continue
		if (
			item.fechamento?.contexto !== 'retirada-sprint' &&
			item.fechamento?.contexto !== 'encerramento-sprint'
		)
			continue
		const destinoId = destinoDeTransferencia(item.fechamento)
		if (!destinoId) continue
		daAlocacao.push({
			origemId: item.sprintId,
			destinoId,
			em: item.fechamento.em,
		})
	}
	if (daAlocacao.length) return daAlocacao

	const daHistoria: Transferencia[] = []
	for (const registro of atividade.historico) {
		if (
			registro.contexto !== 'retirada-sprint' &&
			registro.contexto !== 'encerramento-sprint'
		)
			continue
		const destino = registro.destino
		if (destino?.tipo !== 'sprint') continue
		daHistoria.push({
			origemId: inferirOrigem(atividade, destino.sprintId, alocacoes),
			destinoId: destino.sprintId,
			em: registro.em,
		})
	}
	return daHistoria
}

function ultimaTransferencia(
	atividade: AtividadeIndicacao,
	alocacoes: readonly AlocacaoIndicacao[],
): Transferencia | null {
	const eventos = transferenciasDaAtividade(atividade, alocacoes)
	if (!eventos.length) return null
	return [...eventos].sort((a, b) => a.em.localeCompare(b.em)).at(-1) ?? null
}

function nomeDaSprint(
	sprintsPorId: ReadonlyMap<string, Sprint>,
	id: string | null,
): string {
	if (!id) return 'outra Sprint'
	return sprintsPorId.get(id)?.nome ?? 'outra Sprint'
}

/**
 * Calcula as indicações de andamento e prazo, sem ordenar. Datas são
 * comparadas como ISO (`aaaa-mm-dd`) e todas as decisões usam a data de hoje
 * em `America/Sao_Paulo`, recebida em `hoje`.
 */
export function calcularIndicacoes({
	atividades,
	sprints,
	alocacoes,
	hoje,
}: EntradaIndicacoes): Indicacao[] {
	const indicacoes: Indicacao[] = []
	if (!dataIsoValida(hoje)) return indicacoes

	const sprintsPorId = new Map(sprints.map((sprint) => [sprint.id, sprint]))
	const emAndamento =
		sprints.find((sprint) => sprint.situacao === 'em-andamento') ?? null

	if (emAndamento) {
		const fimEfetivo = emAndamento.fimEfetivo
			? new Date(emAndamento.fimEfetivo)
			: null
		const fim =
			fimEfetivo && !Number.isNaN(fimEfetivo.getTime())
				? hojeEmSaoPaulo(fimEfetivo)
				: emAndamento.fimPlanejado
		if (dataIsoValida(fim) && hoje >= fim) {
			indicacoes.push({
				id: `ind-data-final-${emAndamento.id}`,
				tipo: 'data-final',
				gravidade: GRAVIDADE_POR_TIPO['data-final'],
				contexto: 'sprint',
				mensagem: `A ${emAndamento.nome} chegou à data final em ${formatarData(fim)}.`,
				titulo: emAndamento.nome,
				sprintId: emAndamento.id,
				prazo: emAndamento.fimPlanejado,
			})
		}

		const meio = meioDaSprint(
			emAndamento.inicioPlanejado,
			emAndamento.fimPlanejado,
		)
		if (dataIsoValida(meio) && hoje >= meio) {
			for (const atividade of atividades) {
				if (atividade.arquivada) continue
				if (atividade.sprint?.id !== emAndamento.id) continue
				if (
					atividade.estado !== 'nao-iniciada' &&
					atividade.estado !== 'pausada'
				)
					continue
				indicacoes.push({
					id: `ind-pouco-progresso-${atividade.id}`,
					tipo: 'pouco-progresso',
					gravidade: GRAVIDADE_POR_TIPO['pouco-progresso'],
					contexto: 'quadro',
					mensagem: `A atividade "${atividade.titulo}" segue ${ROTULOS_ESTADO[atividade.estado].toLocaleLowerCase('pt-BR')} após a metade da ${emAndamento.nome}.`,
					titulo: atividade.titulo,
					atividadeId: atividade.id,
					sprintId: emAndamento.id,
					prazo: atividade.prazo,
				})
			}
		}
	}

	for (const atividade of atividades) {
		if (atividade.arquivada) continue

		if (
			atividade.estado === 'em-andamento' &&
			atividade.prazo &&
			dataIsoValida(atividade.prazo) &&
			hoje > atividade.prazo
		) {
			indicacoes.push({
				id: `ind-atraso-${atividade.id}`,
				tipo: 'atraso',
				gravidade: GRAVIDADE_POR_TIPO.atraso,
				contexto: 'atividade',
				mensagem: `O prazo da atividade "${atividade.titulo}" venceu em ${formatarData(atividade.prazo)} e ela continua em andamento.`,
				titulo: atividade.titulo,
				atividadeId: atividade.id,
				sprintId: atividade.sprint?.id,
				prazo: atividade.prazo,
			})
		}

		const transferencia = ultimaTransferencia(atividade, alocacoes)
		if (transferencia) {
			const origem = nomeDaSprint(sprintsPorId, transferencia.origemId)
			const destino = nomeDaSprint(sprintsPorId, transferencia.destinoId)
			indicacoes.push({
				id: `ind-transferida-${atividade.id}`,
				tipo: 'transferida',
				gravidade: GRAVIDADE_POR_TIPO.transferida,
				contexto: 'atividade',
				mensagem: `A atividade "${atividade.titulo}" foi transferida da ${origem} para a ${destino}.`,
				titulo: atividade.titulo,
				atividadeId: atividade.id,
				sprintId: transferencia.destinoId,
				origem,
				destino,
				prazo: atividade.prazo,
			})
		}

		if (
			atividade.alocacao &&
			!atividade.responsaveis.some(
				(responsavel) => responsavel.ativo === true,
			)
		) {
			indicacoes.push({
				id: `ind-sem-responsavel-${atividade.id}`,
				tipo: 'sem-responsavel',
				gravidade: GRAVIDADE_POR_TIPO['sem-responsavel'],
				contexto: 'atividade',
				mensagem: `A atividade "${atividade.titulo}" está alocada sem responsável ativo e precisa ser reatribuída.`,
				titulo: atividade.titulo,
				atividadeId: atividade.id,
				sprintId: atividade.sprint?.id,
				prazo: atividade.prazo,
			})
		}
	}

	return indicacoes
}

const ORDEM_GRAVIDADE: Record<GravidadeIndicacao, number> = {
	atraso: 0,
	atencao: 1,
	informativa: 2,
}

/**
 * Ordena por gravidade, depois pelo prazo mais próximo (sem prazo por último)
 * e, por fim, pelo título. O `id` fecha o desempate para a ordem ser estável.
 */
export function ordenarIndicacoes(
	indicacoes: readonly Indicacao[],
): Indicacao[] {
	return [...indicacoes].sort((a, b) => {
		const porGravidade =
			ORDEM_GRAVIDADE[a.gravidade] - ORDEM_GRAVIDADE[b.gravidade]
		if (porGravidade !== 0) return porGravidade

		const prazoA = a.prazo ?? null
		const prazoB = b.prazo ?? null
		if (prazoA !== prazoB) {
			if (prazoA === null) return 1
			if (prazoB === null) return -1
			const porPrazo = prazoA.localeCompare(prazoB)
			if (porPrazo !== 0) return porPrazo
		}

		const tituloA = a.titulo ?? a.mensagem
		const tituloB = b.titulo ?? b.mensagem
		const porTitulo = tituloA.localeCompare(tituloB, 'pt-BR')
		return porTitulo !== 0 ? porTitulo : a.id.localeCompare(b.id)
	})
}
