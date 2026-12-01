import { capacidadesPorPerfil } from '../../services/atividades/regras.ts'
import type {
	AtorBacklog,
	EscopoOpcoes,
	OpcaoPessoa,
	OpcaoResumo,
} from '../../services/atividades/tipos.ts'
import type { FonteEquipeBacklog } from './seed.ts'

type PessoaFonte = FonteEquipeBacklog['integrantes'][number]
type SubsistemaFonte = FonteEquipeBacklog['subsistemas'][number]

function opcaoSubsistema(item: SubsistemaFonte): OpcaoResumo {
	return { id: item.id, nome: item.nome }
}

function opcaoPessoa(item: PessoaFonte): OpcaoPessoa {
	return {
		id: item.id,
		nome: item.nome,
		subsistemaId: item.subsistemaId,
		ativo: item.ativo,
	}
}

/** Pessoa citada por uma atividade, mesmo que já não exista na equipe. */
export function pessoaDaFonte(
	fonte: FonteEquipeBacklog,
	id: string,
): OpcaoPessoa {
	const pessoa = fonte.integrantes.find((item) => item.id === id)
	if (pessoa) return opcaoPessoa(pessoa)
	return { id, nome: id, subsistemaId: null, ativo: false }
}

function ativosDaFonte(fonte: FonteEquipeBacklog) {
	return {
		subsistemas: fonte.subsistemas
			.filter((item) => item.ativo)
			.map(opcaoSubsistema),
		pessoas: fonte.integrantes
			.filter((item) => item.ativo)
			.map(opcaoPessoa),
	}
}

/**
 * Escopo de consulta: alimenta filtros, leitura e detalhe.
 * - Capitão, Gestor e Líder consultam todos os subsistemas ativos e pessoas ativas.
 * - Membro consulta o próprio subsistema e as pessoas ativas dele, além de si.
 * - Orientador consulta apenas subsistemas ativos e pessoas ativas deles.
 */
export function escopoConsulta(
	ator: AtorBacklog,
	fonte: FonteEquipeBacklog,
): EscopoOpcoes {
	const { subsistemas, pessoas } = ativosDaFonte(fonte)

	if (ator.perfil === 'membro') {
		const proprio = fonte.subsistemas.find(
			(item) => item.id === ator.subsistemaId,
		)
		const responsaveis = ator.subsistemaId
			? pessoas.filter((item) => item.subsistemaId === ator.subsistemaId)
			: []
		if (!responsaveis.some((item) => item.id === ator.id)) {
			responsaveis.push({
				id: ator.id,
				nome:
					fonte.integrantes.find((item) => item.id === ator.id)
						?.nome ?? ator.id,
				subsistemaId: ator.subsistemaId,
				ativo:
					fonte.integrantes.find((item) => item.id === ator.id)
						?.ativo ?? true,
			})
		}
		return {
			subsistemas: proprio ? [opcaoSubsistema(proprio)] : [],
			responsaveis,
		}
	}

	if (ator.perfil === 'orientador') {
		const ativos = new Set(subsistemas.map((item) => item.id))
		return {
			subsistemas,
			responsaveis: pessoas.filter(
				(item) =>
					item.subsistemaId !== null && ativos.has(item.subsistemaId),
			),
		}
	}

	if (
		ator.perfil === 'capitao' ||
		ator.perfil === 'gestor' ||
		ator.perfil === 'lider'
	)
		return { subsistemas, responsaveis: pessoas }

	return { subsistemas: [], responsaveis: [] }
}

/**
 * Escopo de criação. `null` quando o perfil não cria.
 * - Capitão e Gestor criam para qualquer subsistema ativo e qualquer pessoa ativa.
 * - Líder cria apenas no próprio subsistema, podendo envolver pessoas de fora.
 */
export function escopoCriacao(
	ator: AtorBacklog,
	fonte: FonteEquipeBacklog,
): EscopoOpcoes | null {
	if (!capacidadesPorPerfil(ator.perfil).criar) return null
	if (ator.perfil === 'lider') {
		const { pessoas } = ativosDaFonte(fonte)
		const proprio = fonte.subsistemas.find(
			(item) =>
				item.ativo &&
				ator.subsistemaId !== null &&
				item.id === ator.subsistemaId,
		)
		return {
			subsistemas: proprio ? [opcaoSubsistema(proprio)] : [],
			responsaveis: pessoas,
		}
	}
	return escopoConsulta(ator, fonte)
}

/**
 * Candidatos de edição de uma atividade: o escopo de criação (ou de consulta
 * quando não há criação) mais quem já está atribuído, com `ativo` real. Isso
 * mantém visível e removível um responsável desativado.
 */
export function escopoEdicao(
	ator: AtorBacklog,
	fonte: FonteEquipeBacklog,
	atividade: { subsistemaIds: string[]; responsavelIds: string[] },
): EscopoOpcoes {
	const base = escopoCriacao(ator, fonte) ?? escopoConsulta(ator, fonte)
	const subsistemas = [...base.subsistemas]
	for (const id of atividade.subsistemaIds) {
		if (subsistemas.some((item) => item.id === id)) continue
		const subsistema = fonte.subsistemas.find((item) => item.id === id)
		subsistemas.push(
			subsistema ? opcaoSubsistema(subsistema) : { id, nome: id },
		)
	}
	const responsaveis = [...base.responsaveis]
	for (const id of atividade.responsavelIds) {
		if (responsaveis.some((item) => item.id === id)) continue
		responsaveis.push(pessoaDaFonte(fonte, id))
	}
	return { subsistemas, responsaveis }
}
