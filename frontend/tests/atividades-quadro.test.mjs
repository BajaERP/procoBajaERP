import assert from 'node:assert/strict'
import test from 'node:test'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

async function renderComponent(path, exportName, props) {
	const server = await createServer({
		configFile: false,
		server: { middlewareMode: true, hmr: false },
	})
	try {
		const module = await server.ssrLoadModule(path)
		return renderToStaticMarkup(
			React.createElement(module[exportName], props),
		)
	} finally {
		await server.close()
	}
}

async function loadModule(path) {
	const server = await createServer({
		configFile: false,
		server: { middlewareMode: true, hmr: false },
	})
	try {
		return await server.ssrLoadModule(path)
	} finally {
		await server.close()
	}
}

const { ESTADOS_ATIVIDADE, ROTULOS_ESTADO } = await loadModule(
	'/src/services/atividades/tipos.ts',
)

// `renderToStaticMarkup` separa nós de texto adjacentes com comentários; para
// comparar texto visível eles precisam sair antes da asserção.
const textoVisivel = (html) => html.replace(/<!--[\s\S]*?-->/g, '')

const quadros = (html) =>
	[...html.matchAll(/<h3[^>]*>([^<]*)<\/h3>/g)].map((m) => m[1])

const contar = (html, expressao) => (html.match(expressao) ?? []).length

const subsistemas = [
	{ id: 'chassi', nome: 'Chassi' },
	{ id: 'eletrica', nome: 'Elétrica' },
]

const opcoes = {
	capacidades: {
		consultar: true,
		atualizarAndamento: false,
		reabrir: false,
	},
	consulta: {
		subsistemas,
		responsaveis: [
			{
				id: 'elisa',
				nome: 'Elisa Costa',
				subsistemaId: 'chassi',
				ativo: true,
			},
		],
	},
	sprint: null,
}

function atividadeNoQuadro(overrides = {}) {
	return {
		id: 'atv-1',
		titulo: 'Integrar carenagem aerodinâmica',
		descricao: 'Revisão conjunta entre Chassi e Elétrica.',
		subsistemaIds: ['chassi', 'eletrica'],
		responsaveis: [
			{
				id: 'elisa',
				nome: 'Elisa Costa',
				subsistemaId: 'chassi',
				ativo: true,
			},
		],
		prazo: null,
		estimativa: null,
		arquivada: false,
		arquivamento: null,
		estado: 'em-andamento',
		historico: [],
		alocacao: { id: 'aloc-1', atividadeId: 'atv-1', sprintId: 'sprint-1' },
		sprint: {
			id: 'sprint-1',
			nome: 'Sprint 7',
			situacao: 'em-andamento',
			inicioPlanejado: '2026-11-30',
			fimPlanejado: '2026-12-14',
			inicioEfetivo: null,
			fimEfetivo: null,
		},
		criadaEm: '2026-11-10T12:00:00.000Z',
		atualizadaEm: '2026-11-11T12:00:00.000Z',
		capacidades: {
			editar: false,
			arquivar: false,
			atualizarAndamento: false,
			reabrir: false,
		},
		...overrides,
	}
}

const QUADRO = '/src/components/pages/atividades/quadro/QuadroColunas.tsx'
const ESTADOS = '/src/components/pages/atividades/quadro/QuadroEstados.tsx'
const ANDAMENTO = '/src/components/pages/atividades/quadro/DetalheAndamento.tsx'
const REABERTURA =
	'/src/components/pages/atividades/quadro/ReabrirAtividadeDialog.tsx'

test('colunas seguem a ordem dos estados e contam a própria atividade', async () => {
	const html = await renderComponent(QUADRO, 'QuadroColunas', {
		atividades: [
			atividadeNoQuadro({
				id: 'a',
				titulo: 'Chicote do protótipo',
				estado: 'nao-iniciada',
			}),
			atividadeNoQuadro({
				id: 'b',
				titulo: 'Sensor de pressão',
				estado: 'em-andamento',
			}),
			atividadeNoQuadro({
				id: 'c',
				titulo: 'Aro 17 dianteiro',
				estado: 'pausada',
			}),
			atividadeNoQuadro({
				id: 'd',
				titulo: 'Suspensão traseira',
				estado: 'pausada',
			}),
		],
		subsistemas,
		onAbrir: () => {},
	})

	assert.match(html, /role="group"/)
	assert.match(html, /aria-label="Colunas do quadro de atividades"/)

	// Ordem das colunas vem de ESTADOS_ATIVIDADE, não da ordem da lista.
	assert.deepEqual(
		quadros(html),
		ESTADOS_ATIVIDADE.map((estado) => ROTULOS_ESTADO[estado]),
	)
	const posicoes = ESTADOS_ATIVIDADE.map((estado) =>
		html.indexOf(ROTULOS_ESTADO[estado]),
	)
	assert.deepEqual(
		posicoes,
		[...posicoes].sort((a, b) => a - b),
		'os rótulos aparecem na ordem de ESTADOS_ATIVIDADE',
	)
	posicoes.forEach((posicao) =>
		assert.ok(posicao >= 0, 'toda coluna tem cabeçalho'),
	)

	// Cada cartão cai na coluna do próprio estado.
	assert.ok(
		posicoes[0] < html.indexOf('Chicote do protótipo') &&
			html.indexOf('Chicote do protótipo') < posicoes[1],
	)
	assert.ok(
		posicoes[1] < html.indexOf('Sensor de pressão') &&
			html.indexOf('Sensor de pressão') < posicoes[2],
	)
	assert.ok(
		posicoes[2] < html.indexOf('Aro 17 dianteiro') &&
			html.indexOf('Aro 17 dianteiro') <
				html.indexOf('Suspensão traseira') &&
			html.indexOf('Suspensão traseira') < posicoes[3],
	)
})

test('contadores das colunas declinam o plural e o rótulo acessível', async () => {
	const html = await renderComponent(QUADRO, 'QuadroColunas', {
		atividades: [
			atividadeNoQuadro({ id: 'a', estado: 'nao-iniciada' }),
			atividadeNoQuadro({ id: 'b', estado: 'em-andamento' }),
			atividadeNoQuadro({ id: 'c', estado: 'pausada' }),
			atividadeNoQuadro({ id: 'd', estado: 'pausada' }),
		],
		subsistemas,
		onAbrir: () => {},
	})

	assert.equal(contar(html, /aria-label="1 atividade"/g), 2)
	assert.equal(contar(html, /aria-label="2 atividades"/g), 1)
	assert.equal(contar(html, /aria-label="0 atividades"/g), 1)
	assert.equal(contar(html, /aria-label="1 atividades"/g), 0)
	assert.equal(contar(html, /aria-label="0 atividade"/g), 0)

	// O número anunciado e o número visível são o mesmo.
	const rotulos = [...html.matchAll(/aria-label="(\d+) atividades?"/g)].map(
		(m) => m[1],
	)
	const visiveis = [
		...html.matchAll(/aria-label="\d+ atividades?"[^>]*>(\d+)<\/span>/g),
	].map((m) => m[1])
	assert.deepEqual(visiveis, rotulos)
})

test('coluna vazia anuncia ausência sem sumir do quadro', async () => {
	const html = await renderComponent(QUADRO, 'QuadroColunas', {
		atividades: [],
		subsistemas,
		onAbrir: () => {},
	})

	assert.deepEqual(
		quadros(html),
		ESTADOS_ATIVIDADE.map((estado) => ROTULOS_ESTADO[estado]),
	)
	assert.equal(contar(html, /Nenhuma atividade/g), 4)
	assert.equal(contar(html, /aria-label="0 atividades"/g), 4)
})

test('quadro vazio distingue ausência de filtros de resultado filtrado', async () => {
	const semFiltros = await renderComponent(ESTADOS, 'QuadroVazio', {
		comFiltros: false,
		onLimparFiltros: () => {},
	})
	assert.match(semFiltros, /role="status"/)
	assert.match(semFiltros, /Nenhuma atividade no quadro/)
	assert.match(semFiltros, /Quando houver atividades alocadas na Sprint/)
	assert.doesNotMatch(semFiltros, /Limpar filtros/)
	assert.doesNotMatch(semFiltros, /Nenhuma atividade encontrada/)

	const comFiltros = await renderComponent(ESTADOS, 'QuadroVazio', {
		comFiltros: true,
		onLimparFiltros: () => {},
	})
	assert.match(comFiltros, /Nenhuma atividade encontrada/)
	assert.match(
		comFiltros,
		/Ajuste os filtros para ver outras atividades da Sprint/,
	)
	assert.match(comFiltros, /Limpar filtros/)
	assert.doesNotMatch(comFiltros, /Nenhuma atividade no quadro/)

	const semAcao = await renderComponent(ESTADOS, 'QuadroVazio', {
		comFiltros: true,
	})
	assert.match(semAcao, /Nenhuma atividade encontrada/)
	assert.doesNotMatch(
		semAcao,
		/Limpar filtros/,
		'sem callback não há botão órfão',
	)
})

test('carregamento do quadro é anunciado como estado vivo', async () => {
	const html = await renderComponent(ESTADOS, 'QuadroCarregando', {})
	assert.match(html, /role="status"/)
	assert.match(html, /aria-live="polite"/)
	assert.match(html, /Carregando quadro/)

	const custom = await renderComponent(ESTADOS, 'QuadroCarregando', {
		mensagem: 'Atualizando o quadro...',
	})
	assert.match(custom, /Atualizando o quadro/)
	assert.doesNotMatch(custom, /Carregando quadro/)
})

test('falha do quadro é anunciada e oferece nova tentativa', async () => {
	const html = await renderComponent(ESTADOS, 'QuadroErro', {
		mensagem: 'Não foi possível carregar o quadro demonstrativo.',
		onTentarNovamente: () => {},
	})
	assert.match(html, /role="alert"/)
	assert.match(html, /Falha ao carregar o quadro/)
	assert.match(html, /Não foi possível carregar o quadro demonstrativo/)
	assert.match(html, /Tentar novamente/)

	const semAcao = await renderComponent(ESTADOS, 'QuadroErro', {
		mensagem: 'Sem conexão.',
	})
	assert.match(semAcao, /role="alert/)
	assert.doesNotMatch(
		semAcao,
		/Tentar novamente/,
		'sem callback não há botão órfão',
	)
})

test('orientador recebe o aviso de somente leitura do quadro', async () => {
	const html = await renderComponent(ESTADOS, 'QuadroSomenteLeitura', {})
	assert.match(html, /role="status"/)
	assert.match(
		textoVisivel(html),
		/Modo consulta: seu perfil pode abrir os detalhes das atividades, mas não pode atualizar o andamento nem reabrir concluídas\./,
	)
})

test('detalhe sem capacidades de andamento não oferece transição', async () => {
	const html = await renderComponent(ANDAMENTO, 'DetalheAndamento', {
		atividade: atividadeNoQuadro(),
		opcoes,
		onClose: () => {},
		onAtualizada: () => {},
	})

	assert.match(html, /Integrar carenagem aerodinâmica/)
	assert.match(html, /Em andamento/)
	assert.doesNotMatch(html, /Pausar/)
	assert.doesNotMatch(html, /Concluir/)
	assert.doesNotMatch(html, /Reabrir/)
	assert.match(
		textoVisivel(html),
		/Seu perfil pode consultar esta atividade, mas não pode alterar o andamento atual\./,
	)
	assert.match(html, /Nenhum registro de andamento\./)
	assert.match(html, /Fechar/)
})

test('detalhe com capacidade de andamento oferece as transições do estado', async () => {
	const html = await renderComponent(ANDAMENTO, 'DetalheAndamento', {
		atividade: atividadeNoQuadro({
			capacidades: {
				editar: true,
				arquivar: true,
				atualizarAndamento: true,
				reabrir: true,
			},
		}),
		opcoes,
		onClose: () => {},
		onAtualizada: () => {},
	})

	assert.match(html, /Pausar/)
	assert.match(html, /Concluir/)
	assert.doesNotMatch(
		textoVisivel(html),
		/não pode alterar o andamento atual/,
		'com transição disponível o aviso de leitura não aparece',
	)
})

test('detalhe de Sprint encerrada avisa e mantém a leitura como única opção', async () => {
	// A regra de domínio já devolve `reabrir: false` para Sprint encerrada, então o
	// painel chega aqui sem transição alguma: quem bloqueia é a capacidade, não o
	// componente. O aviso da Sprint substitui o aviso genérico de somente leitura.
	const encerrada = atividadeNoQuadro({
		estado: 'concluida',
		sprint: {
			...atividadeNoQuadro().sprint,
			situacao: 'encerrada',
		},
	})

	const html = await renderComponent(ANDAMENTO, 'DetalheAndamento', {
		atividade: encerrada,
		opcoes,
		onClose: () => {},
		onAtualizada: () => {},
	})

	assert.match(html, /Sprint encerrada/)
	assert.match(
		textoVisivel(html),
		/O resultado gravado no encerramento é somente leitura e não pode ser alterado pelo Quadro\./,
	)
	assert.doesNotMatch(html, /Reabrir/)
	assert.doesNotMatch(html, /Concluir/)
	assert.doesNotMatch(
		textoVisivel(html),
		/não pode alterar o andamento atual/,
		'o aviso genérico não se sobrepõe ao da Sprint encerrada',
	)
})

test('detalhe ignora a capacidade de reabrir quando a Sprint está encerrada', async () => {
	// Estado inconsistente de propósito: mesmo que o servidor entregue
	// `reabrir: true` numa Sprint encerrada, a guarda defensiva do painel não
	// oferece transição alguma e o aviso de encerramento continua visível.
	const html = await renderComponent(ANDAMENTO, 'DetalheAndamento', {
		atividade: {
			...atividadeNoQuadro({
				estado: 'concluida',
				sprint: {
					...atividadeNoQuadro().sprint,
					situacao: 'encerrada',
				},
			}),
			capacidades: {
				editar: true,
				arquivar: true,
				atualizarAndamento: true,
				reabrir: true,
			},
		},
		opcoes,
		onClose: () => {},
		onAtualizada: () => {},
	})

	assert.match(html, /Sprint encerrada/)
	assert.doesNotMatch(
		html,
		/Reabrir/,
		'a Sprint encerrada vence a capacidade que manda reabrir',
	)
	assert.doesNotMatch(html, /Concluir/)
	assert.match(textoVisivel(html), /não pode ser alterado pelo Quadro\./)
	assert.doesNotMatch(
		textoVisivel(html),
		/não pode alterar o andamento atual/,
		'o aviso genérico não se sobrepõe ao da Sprint encerrada',
	)
})

test('diálogo de reabertura limita o motivo e conta os caracteres', async () => {
	const html = await renderComponent(REABERTURA, 'ReabrirAtividadeDialog', {
		atividade: atividadeNoQuadro({ estado: 'concluida' }),
		onClose: () => {},
		onReaberta: () => {},
	})

	assert.match(html, /Reabrir atividade/)
	assert.match(html, /Motivo da reabertura/)
	// O React 19 serializa o atributo como `maxLength`; o HTML é insensível a isso.
	assert.match(html, /<textarea[^>]*maxlength="1000"/i)
	assert.match(html, /id="reabrir-motivo"/)
	assert.match(html, /aria-invalid="false"/)
	assert.match(html, /aria-describedby="reabrir-motivo-contador"/)

	const visivel = textoVisivel(html)
	assert.match(visivel, /0\s*\/\s*1000 caracteres/)
	assert.match(visivel, /id="reabrir-motivo-contador"/)
	assert.doesNotMatch(
		visivel,
		/Informe o motivo da reabertura/,
		'sem envio não há erro',
	)
})
