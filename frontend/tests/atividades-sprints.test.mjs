import assert from 'node:assert/strict'
import test from 'node:test'
import { createRequire } from 'node:module'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

/**
 * As telas de Sprint são lidas do serviço em `useEffect`, então o render estático
 * sozinho nunca chega no conteúdo do painel: ele para em "Carregando sprint...".
 * Em vez de trazer jsdom, o React do próprio bundle é instrumentado antes de o
 * Vite carregar os módulos — assim o efeito roda uma vez dentro do render e o
 * `setState` cai como update de fase de render, que o SSR do React 19 suporta.
 */
const require = createRequire(import.meta.url)
const react = require('react')
const useRefOriginal = react.useRef
const createContextOriginal = react.createContext
// Todo contexto criado fica registrado aqui; `capturarContextos` lê o recorte
// produzido por cada módulo.
const contextosCriados = []

// `useRef` precisa devolver um `<dialog>` de mentira: os painéis chamam
// `showModal`, `close`, `focus` e leem/escrevem `style.overflow` no efeito.
react.useRef = (valorInicial) => {
	const slot = useRefOriginal(null)
	if (!slot.current) {
		slot.current = {
			current: {
				showModal() {},
				close() {},
				focus() {},
				style: {},
			},
		}
	}
	return slot.current
}
// O efeito roda uma vez por instância; a limpeza é ignorada de propósito, porque
// o render estático termina antes de qualquer desmontagem.
react.useEffect = (criar) => {
	const jaExecutado = useRefOriginal(false)
	if (jaExecutado.current) return
	jaExecutado.current = true
	criar()
}
// `useAuth` e `useTheme` lançam sem provider e os contextos não são exportados;
// capturar `createContext` é a alternativa. O observador precisa ser instalado
// antes de `createServer`, porque o Vite guarda o `react` que já conhece: mexer
// no objeto depois disso não chega aos módulos.
react.createContext = (valor) => {
	const contexto = createContextOriginal(valor)
	contextosCriados.push(contexto)
	return contexto
}

// Importante: `import React from 'react'` no topo faria o Vite e o teste usarem
// cópias diferentes do objeto, e o patch pararia de propagar.
const React = (await import('react')).default

async function criarServer() {
	return createServer({
		configFile: false,
		server: { middlewareMode: true, hmr: false },
	})
}

async function renderComponent(path, exportName, props) {
	const server = await criarServer()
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
	const server = await criarServer()
	try {
		return await server.ssrLoadModule(path)
	} finally {
		await server.close()
	}
}

/**
 * Associa a cada provedor o contexto que o módulo dele criou. O último contexto
 * criado é o do próprio módulo, porque as importações são avaliadas antes do
 * corpo de quem importa.
 */
async function capturarContextos(server, provedores) {
	const contextos = []
	for (const { modulo, valor } of provedores) {
		const inicio = contextosCriados.length
		await server.ssrLoadModule(modulo)
		const contexto = contextosCriados.slice(inicio).at(-1)
		if (!contexto) throw new Error(`sem contexto em ${modulo}`)
		contextos.push({ contexto, valor })
	}
	return contextos
}

/**
 * `document` incompleto: o sonner lê a direção do documento ao renderizar o
 * `Toaster` e registra ouvintes no efeito. O `ThemeContext` também alterna a
 * classe do `<html>`. Precisa entrar depois do `ssrLoadModule`, porque o sonner
 * injeta CSS na importação.
 */
function instalarDocumento() {
	globalThis.document = {
		activeElement: null,
		body: { style: {} },
		documentElement: {
			getAttribute: () => 'ltr',
			classList: { toggle() {} },
		},
		hidden: false,
		addEventListener() {},
		removeEventListener() {},
	}
}

/**
 * A página adia a listagem em `setTimeout`; no render estático o atraso é
 * irrelevante e o callback roda na hora, como o efeito faria no navegador.
 */
function instalarJanela() {
	globalThis.window = {
		setTimeout: (callback) => {
			callback()
			return 1
		},
		clearTimeout() {},
		requestAnimationFrame: (callback) => callback(),
		// As páginas ouvem os eventos do modo demonstrativo (indicações, quadro,
		// sprints). No render estático não há desmontagem, então o par de
		// operações basta para a assinatura e a limpeza rodarem como no navegador.
		addEventListener() {},
		removeEventListener() {},
	}
}

/**
 * Render de componente que carrega dado em efeito. `servicos` troca métodos dos
 * serviços expostos pelo próprio grafo SSR (o namespace é do Vite, mas os objetos
 * de serviço são mutáveis), com `thenable` síncrono para o update completar
 * ainda dentro do render. `provedores` monta os contextos capturados em volta
 * da árvore, quando o componente os consome.
 */
async function renderCarregado(
	path,
	exportName,
	props,
	servicos,
	provedores = [],
) {
	const server = await criarServer()
	const restaurados = []
	try {
		const contextos = await capturarContextos(server, provedores)
		for (const { modulo, exportacao, metodos } of servicos) {
			const namespace = await server.ssrLoadModule(modulo)
			const alvo = namespace[exportacao]
			for (const [nome, valor] of Object.entries(metodos)) {
				restaurados.push([alvo, nome, alvo[nome]])
				alvo[nome] = valor
			}
		}
		const module = await server.ssrLoadModule(path)
		instalarDocumento()
		instalarJanela()
		let elemento = React.createElement(module[exportName], props)
		for (const { contexto, valor } of contextos) {
			elemento = React.createElement(
				contexto.Provider,
				{ value: valor },
				elemento,
			)
		}
		return renderToStaticMarkup(elemento)
	} finally {
		for (const [alvo, nome, valor] of restaurados) alvo[nome] = valor
		delete globalThis.document
		delete globalThis.window
		await server.close()
	}
}

function thenable(estado, valor) {
	const obj = {
		then(onFulfilled, onRejected) {
			if (estado === 'ok')
				return thenable('ok', onFulfilled ? onFulfilled(valor) : valor)
			return onRejected ? thenable('ok', onRejected(valor)) : obj
		},
		catch(onRejected) {
			return estado === 'ok' || !onRejected
				? obj
				: thenable('ok', onRejected(valor))
		},
		finally(callback) {
			if (callback) callback()
			return obj
		},
	}
	return obj
}
const resolvido = (valor) => thenable('ok', valor)
const recusado = (erro) => thenable('erro', erro)
// Nunca resolve nem rejeita: é assim que o estado de carregamento fica
// observável. Um `thenable('pendente')` ainda cairia no `.catch` da página.
const pendente = {
	then() {
		return pendente
	},
	catch() {
		return pendente
	},
	finally() {
		return pendente
	},
}

// `renderToStaticMarkup` separa nós de texto adjacentes com comentários e
// envolve cada trecho em tags; para comparar o texto visível é preciso remover
// os comentários e trocar as tags por espaço antes da asserção. O espaço extra é
// colapsado, então `Planejado:` + `30/11/2026` continua legível como uma frase.
const textoPlano = (html) =>
	html
		.replace(/<!--[\s\S]*?-->/g, '')
		.replace(/<[^>]*>/g, ' ')
		.replace(/\s+/g, ' ')
		.trim()

const rotulosDeH3 = (html) =>
	[...html.matchAll(/<h3[^>]*>([\s\S]*?)<\/h3>/g)].map((correspondencia) =>
		correspondencia[1].replace(/<[^>]*>/g, '').replace(/<!--[\s\S]*?-->/g, ''),
	)

const contar = (html, expressao) => (html.match(expressao) ?? []).length

const { SITUACOES_SPRINT, ROTULOS_SITUACAO_SPRINT, ROTULOS_ESTADO } =
	await loadModule('/src/services/atividades/tipos.ts')
const { ORDEM_GRUPOS_SPRINT } = await loadModule(
	'/src/components/pages/atividades/sprints/utils.ts',
)
const { impedimentosAlocacao } = await loadModule(
	'/src/services/atividades/regras.ts',
)

const GRUPOS = ORDEM_GRUPOS_SPRINT.map(
	(situacao) => ROTULOS_SITUACAO_SPRINT[situacao],
)

const subsistemas = [
	{ id: 'chassi', nome: 'Chassi' },
	{ id: 'eletrica', nome: 'Elétrica' },
]

const SPRINTS = '/src/components/pages/atividades/sprints/'
const PAGINA_SPRINTS = '/src/pages/atividades/SprintsPage.tsx'
const CONTEXTO_AUTH = '/src/contexts/AuthContext.tsx'
const CONTEXTO_TEMA = '/src/contexts/ThemeContext.tsx'
const SERVICOS_SPRINTS = '/src/services/atividades/sprints.ts'
const SERVICOS_BACKLOG = '/src/services/atividades/backlog.ts'

function opcaoSprint(overrides = {}) {
	return {
		id: '3',
		nome: 'Sprint 7',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-30',
		fimPlanejado: '2026-12-14',
		inicioEfetivo: '2026-11-30T12:00:00.000Z',
		fimEfetivo: null,
		totalAtividades: 3,
		...overrides,
	}
}

function atividade(overrides = {}) {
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
		prazo: '2026-12-10',
		estimativa: 8,
		arquivada: false,
		arquivamento: null,
		estado: 'nao-iniciada',
		historico: [],
		alocacao: null,
		sprint: null,
		criadaEm: '2026-11-10T12:00:00.000Z',
		atualizadaEm: '2026-11-11T12:00:00.000Z',
		capacidades: {
			editar: true,
			arquivar: false,
			atualizarAndamento: true,
			reabrir: false,
		},
		...overrides,
	}
}

function detalheSprint(overrides = {}) {
	return {
		...opcaoSprint(overrides),
		atividades: [],
		...overrides,
	}
}

const TODAS_CAPACIDADES = {
	consultar: true,
	criar: true,
	editar: true,
	iniciar: true,
	alocar: true,
}

const SESSAO_FALSA = { user: null, dataRevision: 0 }
const TEMA_FALSO = {
	theme: 'light',
	preference: 'auto',
	setPreference() {},
	toggleTheme() {},
}

const PROVEDORES_DA_PAGINA = [
	{ modulo: CONTEXTO_AUTH, valor: SESSAO_FALSA },
	{ modulo: CONTEXTO_TEMA, valor: TEMA_FALSO },
]

const OPCOES_DO_BACKLOG = {
	consulta: { subsistemas, responsaveis: [] },
	criacao: null,
}

/**
 * A página lê as opções das sprints, a lista e o catálogo de subsistemas do
 * Backlog. Cada teste troca só o que precisa observar.
 */
function renderPagina(metodos = {}) {
	return renderCarregado(
		PAGINA_SPRINTS,
		'default',
		{},
		[
			{
				modulo: SERVICOS_SPRINTS,
				exportacao: 'sprintsService',
				metodos: {
					opcoesSprints: () =>
						resolvido({
							capacidades: TODAS_CAPACIDADES,
							sprints: [],
							disponiveis: [],
						}),
					listarSprints: () => resolvido([]),
					...metodos,
				},
			},
			{
				modulo: SERVICOS_BACKLOG,
				exportacao: 'backlogService',
				metodos: { opcoes: () => resolvido(OPCOES_DO_BACKLOG) },
			},
		],
		PROVEDORES_DA_PAGINA,
	)
}

function propsPainel(sprint, extras = {}) {
	return {
		sprint: {
			id: sprint.id,
			nome: sprint.nome,
			situacao: sprint.situacao,
		},
		capacidades: TODAS_CAPACIDADES,
		sprintsDisponiveis: [sprint],
		subsistemas,
		onClose: () => {},
		onEditar: () => {},
		onAtualizada: () => {},
		...extras,
	}
}

function carregarDetalhe(sprint) {
	return {
		modulo: SERVICOS_SPRINTS,
		exportacao: 'sprintsService',
		metodos: { obterSprint: () => resolvido(sprint) },
	}
}

test('grupos seguem Em andamento, Planejada e Encerrada com suas contagens', async () => {
	const html = await renderComponent(SPRINTS + 'SprintsGrupos.tsx', 'SprintsGrupos', {
		sprints: [
			opcaoSprint({ id: 'e1', nome: 'Sprint 6', situacao: 'encerrada' }),
			opcaoSprint({ id: 'p1', nome: 'Sprint 8', situacao: 'planejada' }),
			opcaoSprint({ id: 'a1', nome: 'Sprint 7', situacao: 'em-andamento' }),
			opcaoSprint({
				id: 'p2',
				nome: 'Sprint 9',
				situacao: 'planejada',
				inicioPlanejado: '2027-01-04',
			}),
		],
		onAbrir: () => {},
	})

	assert.deepEqual(rotulosDeH3(html), GRUPOS)

	const posicoes = GRUPOS.map((rotulo) => html.indexOf(rotulo))
	assert.deepEqual(
		posicoes,
		[...posicoes].sort((a, b) => a - b),
		'os grupos aparecem na ordem de ORDEM_GRUPOS_SPRINT',
	)
	posicoes.forEach((posicao) =>
		assert.ok(posicao >= 0, 'todo grupo tem cabeçalho'),
	)

	// Cada cartão cai no grupo da própria situação, e a ordenação interna é a
	// das regras de domínio, não a da lista recebida.
	assert.ok(
		posicoes[0] < html.indexOf('Sprint 7') &&
			html.indexOf('Sprint 7') < posicoes[1],
	)
	assert.ok(
		posicoes[1] < html.indexOf('Sprint 8') &&
			html.indexOf('Sprint 8') < html.indexOf('Sprint 9') &&
			html.indexOf('Sprint 9') < posicoes[2],
	)
	assert.ok(html.indexOf('Sprint 6') > posicoes[2])

	// A contagem do grupo declina o plural e casa com o número visível.
	assert.deepEqual(
		[...html.matchAll(/aria-label="(\d+) (sprint|sprints)"/g)].map(
			(correspondencia) => correspondencia[0],
		),
		[
			'aria-label="1 sprint"',
			'aria-label="2 sprints"',
			'aria-label="1 sprint"',
		],
	)
	assert.deepEqual(
		[
			...html.matchAll(
				/aria-label="\d+ sprints?"[^>]*>(\d+)<\/span>/g,
			),
		].map((correspondencia) => correspondencia[1]),
		['1', '2', '1'],
	)
})

test('grupo vazio não aparece e lista vazia não deixa cabeçalho órfão', async () => {
	const html = await renderComponent(SPRINTS + 'SprintsGrupos.tsx', 'SprintsGrupos', {
		sprints: [opcaoSprint({ situacao: 'planejada' })],
		onAbrir: () => {},
	})

	assert.deepEqual(rotulosDeH3(html), [ROTULOS_SITUACAO_SPRINT.planejada])
	assert.doesNotMatch(html, /Em andamento/)
	assert.doesNotMatch(html, /Encerrada/)

	const vazio = await renderComponent(
		SPRINTS + 'SprintsGrupos.tsx',
		'SprintsGrupos',
		{ sprints: [], onAbrir: () => {} },
	)
	assert.deepEqual(rotulosDeH3(vazio), [])
	assert.equal(contar(vazio, /<section/g), 0)
})

test('cartão distingue período planejado do efetivo e conta alocadas', async () => {
	const html = await renderComponent(SPRINTS + 'SprintCartao.tsx', 'SprintCartao', {
		sprint: opcaoSprint(),
		onAbrir: () => {},
	})
	const visivel = textoPlano(html)

	assert.match(visivel, /Sprint 7/)
	assert.match(visivel, new RegExp(ROTULOS_SITUACAO_SPRINT['em-andamento']))
	assert.match(visivel, /Planejado: 30\/11\/2026 – 14\/12\/2026/)
	assert.match(visivel, /Efetivo: 30\/11\/2026 – em andamento/)
	// O período planejado e o efetivo ficam em rótulos distintos: o cartão não
	// mistura o que foi combinado com o que de fato aconteceu.
	assert.ok(
		visivel.indexOf('Planejado:') < visivel.indexOf('Efetivo:'),
		'o planejado tem rótulo próprio e vem antes do efetivo',
	)
	assert.match(visivel, /3 atividades alocadas/)

	// Botão acessível: o cartão é acionável e abre a própria Sprint.
	assert.match(html, /<button[^>]*type="button"/)
})

test('cartão de Sprint planejada omite o efetivo e declina o singular', async () => {
	const html = await renderComponent(SPRINTS + 'SprintCartao.tsx', 'SprintCartao', {
		sprint: opcaoSprint({
			situacao: 'planejada',
			inicioEfetivo: null,
			totalAtividades: 1,
		}),
		onAbrir: () => {},
	})
	const visivel = textoPlano(html)

	assert.doesNotMatch(visivel, /Efetivo:/)
	assert.match(visivel, /Planejado: 30\/11\/2026 – 14\/12\/2026/)
	assert.match(visivel, /1 atividade alocada/)
	assert.doesNotMatch(visivel, /1 atividades alocadas/)
	assert.match(visivel, new RegExp(ROTULOS_SITUACAO_SPRINT.planejada))
})

test('cartão de Sprint encerrada mostra o término efetivo', async () => {
	const html = await renderComponent(SPRINTS + 'SprintCartao.tsx', 'SprintCartao', {
		sprint: opcaoSprint({
			situacao: 'encerrada',
			inicioEfetivo: '2026-11-30T12:00:00.000Z',
			fimEfetivo: '2026-12-15T20:00:00.000Z',
			totalAtividades: 0,
		}),
		onAbrir: () => {},
	})
	const visivel = textoPlano(html)

	assert.match(visivel, /Efetivo: 30\/11\/2026 – 15\/12\/2026/)
	assert.match(visivel, /0 atividades alocadas/)
	assert.match(visivel, new RegExp(ROTULOS_SITUACAO_SPRINT.encerrada))
})

test('estados das sprints anunciam carregamento e vazio como estado vivo', async () => {
	const carregando = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsCarregando',
		{},
	)
	assert.match(carregando, /role="status"/)
	assert.match(carregando, /aria-live="polite"/)
	assert.match(carregando, /Carregando sprints/)
	assert.equal(contar(carregando, /animate-pulse/g), 3)

	const custom = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsCarregando',
		{ mensagem: 'Atualizando as sprints...' },
	)
	assert.match(custom, /Atualizando as sprints/)
	assert.doesNotMatch(custom, /Carregando sprints/)
})

test('vazio das sprints distingue ausência de filtros de resultado filtrado', async () => {
	const semFiltros = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsVazio',
		{ comFiltros: false, onLimparFiltros: () => {} },
	)
	assert.match(semFiltros, /role="status"/)
	assert.match(semFiltros, /Nenhuma sprint planejada/)
	assert.match(semFiltros, /Quando houver sprints criadas/)
	assert.doesNotMatch(semFiltros, /Limpar filtros/)
	assert.doesNotMatch(semFiltros, /Nenhuma sprint encontrada/)

	const comFiltros = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsVazio',
		{ comFiltros: true, onLimparFiltros: () => {} },
	)
	assert.match(comFiltros, /Nenhuma sprint encontrada/)
	assert.match(
		comFiltros,
		/Ajuste a busca ou a situação para ver outras sprints\./,
	)
	assert.match(comFiltros, /Limpar filtros/)
	assert.doesNotMatch(comFiltros, /Nenhuma sprint planejada/)

	const semAcao = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsVazio',
		{ comFiltros: true },
	)
	assert.match(semAcao, /Nenhuma sprint encontrada/)
	assert.doesNotMatch(
		semAcao,
		/Limpar filtros/,
		'sem callback não há botão órfão',
	)
})

test('falha das sprints é anunciada e oferece nova tentativa', async () => {
	const html = await renderComponent(SPRINTS + 'SprintsEstados.tsx', 'SprintsErro', {
		mensagem: 'Não foi possível carregar as sprints demonstrativas.',
		onTentarNovamente: () => {},
	})
	assert.match(html, /role="alert"/)
	assert.match(html, /Falha ao carregar as sprints/)
	assert.match(html, /Não foi possível carregar as sprints demonstrativas/)
	assert.match(html, /Tentar novamente/)

	const semAcao = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsErro',
		{ mensagem: 'Sem conexão.' },
	)
	assert.match(semAcao, /role="alert"/)
	assert.doesNotMatch(
		semAcao,
		/Tentar novamente/,
		'sem callback não há botão órfão',
	)
})

test('orientador recebe o aviso de somente leitura das sprints', async () => {
	const html = await renderComponent(
		SPRINTS + 'SprintsEstados.tsx',
		'SprintsSomenteLeitura',
		{},
	)
	assert.match(html, /role="status"/)
	assert.match(
		textoPlano(html),
		/Modo consulta: seu perfil pode abrir os detalhes das sprints e consultar as atividades alocadas, mas não pode criar, editar, iniciar, alocar, retirar ou encerrar\./,
	)
})

test('filtros das sprints têm rótulos vinculados e situações do domínio', async () => {
	const html = await renderComponent(SPRINTS + 'SprintsFiltros.tsx', 'SprintsFiltros', {
		filtros: { busca: 'chassi', situacao: 'planejada' },
		total: 2,
		onChange: () => {},
	})

	assert.match(html, /aria-label="Filtros das sprints"/)
	assert.match(html, /<label for="sprints-busca"[^>]*>Buscar sprint<\/label>/)
	assert.match(html, /<input[^>]*id="sprints-busca"[^>]*type="search"/)
	assert.match(html, /<label for="sprints-situacao"[^>]*>Situação<\/label>/)
	assert.match(html, /<select[^>]*id="sprints-situacao"/)

	// O valor digitado volta para o input: o filtro é controlado.
	assert.match(html, /id="sprints-busca"[^>]*value="chassi"/)

	// As opções vêm de SITUACOES_SPRINT/ROTULOS_SITUACAO_SPRINT, não de rótulo solto.
	const opcoes = [...html.matchAll(/<option[^>]*value="([^"]*)"[^>]*>([^<]*)/g)]
		.slice(1)
		.map((correspondencia) => [
			correspondencia[1],
			correspondencia[2],
		])
	assert.deepEqual(
		opcoes,
		SITUACOES_SPRINT.map((situacao) => [
			situacao,
			ROTULOS_SITUACAO_SPRINT[situacao],
		]),
	)
	assert.match(html, /<option value="">Todas as situações<\/option>/)

	// O `<select>` não recebe `value` no SSR: a seleção aparece na opção.
	const selecionada = html.match(/<option[^>]*selected[^>]*>/)
	assert.ok(selecionada, 'a situação do filtro vem selecionada')
	assert.match(selecionada[0], /value="planejada"/)
})

test('contagem dos filtros declina o plural e anuncia o carregamento', async () => {
	const dois = await renderComponent(SPRINTS + 'SprintsFiltros.tsx', 'SprintsFiltros', {
		filtros: {},
		total: 2,
		onChange: () => {},
	})
	assert.match(textoPlano(dois), /2 sprints listadas/)
	assert.match(dois, /aria-live="polite"/)

	const um = await renderComponent(SPRINTS + 'SprintsFiltros.tsx', 'SprintsFiltros', {
		filtros: {},
		total: 1,
		onChange: () => {},
	})
	assert.match(textoPlano(um), /1 sprint listada/)

	const nenhum = await renderComponent(
		SPRINTS + 'SprintsFiltros.tsx',
		'SprintsFiltros',
		{ filtros: {}, total: 0, onChange: () => {} },
	)
	assert.match(textoPlano(nenhum), /0 sprints listadas/)

	const carregando = await renderComponent(
		SPRINTS + 'SprintsFiltros.tsx',
		'SprintsFiltros',
		{ filtros: {}, total: null, onChange: () => {} },
	)
	assert.match(textoPlano(carregando), /Carregando sprints/)
	assert.doesNotMatch(textoPlano(carregando), /null sprints/)
})

test('formulário de criação expõe os campos e a sugestão de 15 dias', async () => {
	const html = await renderCarregado(
		SPRINTS + 'FormularioSprint.tsx',
		'FormularioSprint',
		{ onClose: () => {}, onSalvo: () => {} },
		[],
	)
	const visivel = textoPlano(html)

	assert.match(html, /aria-labelledby="formulario-sprint-titulo"/)
	assert.match(visivel, /Nova sprint/)
	assert.match(
		visivel,
		/Informe o nome e o período planejado\. As datas efetivas são registradas no início e no encerramento\./,
	)
	assert.match(html, /<label for="sprint-nome"[^>]*>Nome<\/label>/)
	assert.match(html, /<input[^>]*id="sprint-nome"[^>]*value=""/)
	assert.match(
		html,
		/<label for="sprint-inicio"[^>]*>Início planejado<\/label>/,
	)
	assert.match(html, /<input[^>]*id="sprint-inicio"[^>]*type="date"/)
	assert.match(html, /<label for="sprint-fim"[^>]*>Término planejado<\/label>/)
	assert.match(html, /<input[^>]*id="sprint-fim"[^>]*type="date"/)

	// A sugestão de 15 dias é apresentada como dica, não como regra.
	assert.match(
		visivel,
		/Sugestão de 15 dias inclusivos, contados a partir do início\. A duração é apenas uma sugestão: ajuste o término quando precisar\./,
	)
	assert.doesNotMatch(
		visivel,
		/a sugestão termina em/,
		'sem início informado não há data sugerida',
	)

	assert.match(visivel, /Criar sprint/)
	assert.match(visivel, /Cancelar/)
})

test('formulário de edição preenche o período e calcula a sugestão', async () => {
	const html = await renderCarregado(
		SPRINTS + 'FormularioSprint.tsx',
		'FormularioSprint',
		{
			sprint: opcaoSprint(),
			onClose: () => {},
			onSalvo: () => {},
		},
		[],
	)
	const visivel = textoPlano(html)

	assert.match(visivel, /Editar sprint/)
	assert.match(html, /id="sprint-nome"[^>]*value="Sprint 7"/)
	assert.match(html, /id="sprint-inicio"[^>]*value="2026-11-30"/)
	assert.match(html, /id="sprint-fim"[^>]*value="2026-12-14"/)
	// 30/11 mais 14 dias: o término sugerido de 15 dias inclusivos.
	assert.match(visivel, /a sugestão termina em 14\/12\/2026/)
	assert.match(visivel, /Salvar alterações/)
	assert.doesNotMatch(visivel, /Criar sprint/)
})

test('painel de Sprint planejada oferece Editar, Iniciar e Alocar', async () => {
	const sprint = detalheSprint({ situacao: 'planejada', inicioEfetivo: null })
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint),
		[carregarDetalhe(sprint)],
	)
	const visivel = textoPlano(html)

	assert.match(html, /aria-labelledby="detalhe-sprint-titulo"/)
	assert.match(visivel, /Sprint 7/)
	assert.doesNotMatch(visivel, /Carregando sprint/)
	assert.match(visivel, new RegExp(ROTULOS_SITUACAO_SPRINT.planejada))
	// O rótulo do botão vem depois do ícone, então a asserção é sobre o texto.
	assert.match(visivel, /Editar/)
	assert.match(visivel, /Iniciar sprint/)
	assert.match(visivel, /Alocar atividade/)
	assert.match(visivel, /Início efetivo Ainda não iniciada/)
	assert.match(visivel, /Sprint ainda não iniciada\./)
})

test('painel de Sprint encerrada não oferece ação e avisa da leitura', async () => {
	const sprint = detalheSprint({
		situacao: 'encerrada',
		inicioEfetivo: '2026-11-30T12:00:00.000Z',
		fimEfetivo: '2026-12-15T20:00:00.000Z',
	})
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint),
		[carregarDetalhe(sprint)],
	)
	const visivel = textoPlano(html)

	assert.match(
		visivel,
		/Sprint encerrada: os dados e as atividades alocadas são somente leitura nesta tela\./,
	)
	assert.doesNotMatch(visivel, /Editar/)
	assert.doesNotMatch(visivel, /Iniciar sprint/)
	assert.doesNotMatch(visivel, /Alocar atividade/)
	assert.match(visivel, /Fechar/)
	assert.match(visivel, /Encerrada em 15\/12\/2026/)
})

test('painel lista as atividades alocadas com estado, subsistema e prazo', async () => {
	const sprint = detalheSprint({
		atividades: [
			atividade({ id: 'a1', titulo: 'Sensor de pressão' }),
			atividade({
				id: 'a2',
				titulo: 'Aro 17 dianteiro',
				estado: 'concluida',
				subsistemaIds: ['eletrica'],
				responsaveis: [],
				prazo: null,
			}),
		],
	})
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint),
		[carregarDetalhe(sprint)],
	)
	const visivel = textoPlano(html)

	assert.match(visivel, /Atividades alocadas/)
	assert.match(visivel, /2 atividades/)
	assert.match(visivel, /2 atividades alocadas/)
	assert.match(visivel, /Sensor de pressão/)
	assert.match(visivel, /Aro 17 dianteiro/)
	assert.match(
		visivel,
		new RegExp(ROTULOS_ESTADO['nao-iniciada']),
		'o estado de trabalho aparece em cada atividade',
	)
	assert.match(visivel, new RegExp(ROTULOS_ESTADO.concluida))
	assert.match(visivel, /Chassi, Elétrica/)
	assert.match(visivel, /Sem responsável/)
	assert.match(visivel, /Prazo: sem prazo/)
	assert.match(visivel, /Prazo: 10\/12\/2026/)
})

test('painel sem atividade alocada anuncia a ausência', async () => {
	const sprint = detalheSprint({ atividades: [] })
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint),
		[carregarDetalhe(sprint)],
	)

	assert.match(textoPlano(html), /Nenhuma atividade alocada nesta sprint\./)
	assert.match(textoPlano(html), /0 atividades/)
})

test('painel em andamento explica retirada e encerramento', async () => {
	const sprint = detalheSprint()
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint),
		[carregarDetalhe(sprint)],
	)
	const visivel = textoPlano(html)

	assert.match(
		visivel,
		/Sprint em andamento: esta tela permite consultar os dados, alocar e retirar atividades\. O encerramento grava o resultado histórico e define o destino das pendências\./,
	)
	assert.match(visivel, /Período efetivo: 30\/11\/2026 – em andamento/)
	assert.match(visivel, /Iniciada em 30\/11\/2026/)
	assert.doesNotMatch(visivel, /Sprint encerrada: os dados/)
})

test('painel somente leitura troca as ações pelo aviso de perfil', async () => {
	const sprint = detalheSprint({ situacao: 'planejada', inicioEfetivo: null })
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint, {
			capacidades: {
				consultar: true,
				criar: false,
				editar: false,
				iniciar: false,
				alocar: false,
				retirar: false,
				encerrar: false,
			},
		}),
		[carregarDetalhe(sprint)],
	)
	const visivel = textoPlano(html)

	assert.match(
		visivel,
		/Seu perfil pode consultar esta sprint, mas não pode editar, iniciar, alocar, retirar ou encerrar\./,
	)
	assert.doesNotMatch(visivel, /Editar/)
	assert.doesNotMatch(visivel, /Iniciar sprint/)
	assert.doesNotMatch(visivel, /Alocar atividade/)
	assert.match(visivel, /Fechar/)
})

test('painel não oferece Alocar quando a Sprint fora das disponíveis', async () => {
	const sprint = detalheSprint({ situacao: 'planejada', inicioEfetivo: null })
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint, { sprintsDisponiveis: [] }),
		[carregarDetalhe(sprint)],
	)
	const visivel = textoPlano(html)

	assert.doesNotMatch(visivel, /Alocar atividade/)
	assert.match(visivel, /Editar/)
	assert.match(visivel, /Iniciar sprint/)
})

test('falha ao carregar o detalhe é anunciada com nova tentativa', async () => {
	const sprint = detalheSprint()
	const html = await renderCarregado(
		SPRINTS + 'DetalheSprint.tsx',
		'DetalheSprint',
		propsPainel(sprint),
		[
			{
				modulo: SERVICOS_SPRINTS,
				exportacao: 'sprintsService',
				metodos: {
					obterSprint: () =>
						recusado(
							new Error(
								'Não foi possível carregar a sprint demonstrativa.',
							),
						),
				},
			},
		],
	)
	const visivel = textoPlano(html)

	assert.match(html, /role="alert"/)
	assert.match(visivel, /Não foi possível carregar a sprint demonstrativa\./)
	assert.match(visivel, /Tentar novamente/)
	assert.doesNotMatch(visivel, /Carregando sprint/)
	assert.doesNotMatch(visivel, /Editar/)
})

test('diálogo de Alocação lista o Backlog e bloqueia quem tem impedimento', async () => {
	const liberada = atividade({
		id: 'livre',
		titulo: 'Trocar bieleta traseira',
	})
	const semPrazo = atividade({
		id: 'sem-prazo',
		titulo: 'Pesar o chassi montado',
		prazo: null,
	})
	const semResponsavelAtivo = atividade({
		id: 'inativo',
		titulo: 'Calibrar amortecedor',
		responsaveis: [
			{
				id: 'bruno',
				nome: 'Bruno Alves',
				subsistemaId: 'chassi',
				ativo: false,
			},
		],
	})
	const lista = [
		liberada,
		semPrazo,
		semResponsavelAtivo,
		// Os títulos das descartadas são distintos para que a ausência delas na
		// lista prove o filtro, e não apenas a repetição de um título genérico.
		atividade({ id: 'arquivada', titulo: 'Pintura descartada', arquivada: true }),
		atividade({
			id: 'alocada',
			titulo: 'Volante em outra sprint',
			alocacao: { id: 'aloc', atividadeId: 'volante', sprintId: '4' },
		}),
	]

	const sprint = detalheSprint({ situacao: 'planejada', inicioEfetivo: null })
	const html = await renderCarregado(
		SPRINTS + 'AlocarAtividadeDialog.tsx',
		'AlocarAtividadeDialog',
		{
			sprint,
			subsistemas,
			onClose: () => {},
			onAlocada: () => {},
		},
		[
			{
				modulo: SERVICOS_BACKLOG,
				exportacao: 'backlogService',
				metodos: { listar: () => resolvido(lista) },
			},
		],
	)
	const visivel = textoPlano(html)

	assert.match(html, /aria-labelledby="alocar-atividade-titulo"/)
	assert.match(visivel, /Alocar atividade/)
	assert.match(visivel, /Escolha uma atividade do Backlog para Sprint 7\./)
	assert.match(visivel, /Atividades disponíveis/)

	// Arquivadas e já alocadas não chegam à lista.
	assert.equal(contar(html, /<li class="overflow-hidden/g), 3)
	assert.match(visivel, /Trocar bieleta traseira/)
	assert.match(visivel, /Pesar o chassi montado/)
	assert.match(visivel, /Calibrar amortecedor/)
	assert.doesNotMatch(visivel, /Pintura descartada/, 'arquivada fica fora')
	assert.doesNotMatch(
		visivel,
		/Volante em outra sprint/,
		'já alocada fica fora',
	)
	assert.doesNotMatch(visivel, /Carregando atividades do Backlog/)

	// A liberada é acionável; as bloqueadas não.
	assert.equal(contar(html, /<button[^>]*\sdisabled=""/g), 2)
	assert.match(html, /id="alocar-motivos-sem-prazo"/)
	assert.match(html, /id="alocar-motivos-inativo"/)
	assert.doesNotMatch(html, /id="alocar-motivos-livre"/)
	assert.match(visivel, /Não pode ser alocada/)

	// Os motivos são os pt-BR das regras de domínio, campo a campo.
	const motivosSemPrazo = impedimentosAlocacao(semPrazo).map(
		(impedimento) => impedimento.mensagem,
	)
	const motivosInativo = impedimentosAlocacao(semResponsavelAtivo).map(
		(impedimento) => impedimento.mensagem,
	)
	for (const motivo of motivosSemPrazo) {
		assert.ok(
			visivel.includes(motivo),
			`o motivo "${motivo}" deveria aparecer como recusa`,
		)
	}
	for (const motivo of motivosInativo) {
		assert.ok(
			visivel.includes(motivo),
			`o motivo "${motivo}" deveria aparecer como recusa`,
		)
	}
	assert.match(
		visivel,
		/Informe o prazo antes de alocar a atividade\./,
		'se o servidor não respondeu, a regra local ainda bloqueia',
	)
	assert.match(
		visivel,
		/Selecione ao menos um responsável ativo antes de alocar\./,
	)
	assert.doesNotMatch(
		visivel,
		/Defina uma estimativa/,
		'a liberada tem estimativa: o motivo não pode vazar para as outras',
	)
})

test('diálogo de Alocação distingue carregamento, vazio e falha do Backlog', async () => {
	const sprint = detalheSprint({ situacao: 'planejada', inicioEfetivo: null })
	const props = {
		sprint,
		subsistemas,
		onClose: () => {},
		onAlocada: () => {},
	}
	const alvo = (listar) => [
		{
			modulo: SERVICOS_BACKLOG,
			exportacao: 'backlogService',
			metodos: { listar },
		},
	]

	const vazio = await renderCarregado(
		SPRINTS + 'AlocarAtividadeDialog.tsx',
		'AlocarAtividadeDialog',
		props,
		alvo(() => resolvido([])),
	)
	assert.match(textoPlano(vazio), /Nenhuma atividade disponível no Backlog\./)
	assert.match(vazio, /role="status"/)
	assert.doesNotMatch(vazio, /role="alert"/)

	const falha = await renderCarregado(
		SPRINTS + 'AlocarAtividadeDialog.tsx',
		'AlocarAtividadeDialog',
		props,
		alvo(() => recusado(new Error('Backlog indisponível.'))),
	)
	assert.match(falha, /role="alert"/)
	assert.match(textoPlano(falha), /Backlog indisponível\./)
	assert.match(falha, /Tentar novamente/)
	assert.doesNotMatch(textoPlano(falha), /Nenhuma atividade disponível/)
})

test('página anuncia o carregamento antes de resolver as opções', async () => {
	const html = await renderPagina({
		opcoesSprints: () => pendente,
		listarSprints: () => pendente,
	})
	const visivel = textoPlano(html)

	assert.match(html, /id="sprints-titulo"/)
	assert.match(visivel, /Carregando sprints\.\.\./)
	assert.equal(contar(html, /animate-pulse/g), 3)
	assert.doesNotMatch(html, /aria-label="Filtros das sprints"/)
	assert.equal(contar(html, /sprints-grupo-/g), 0)
})

test('página agrupa as sprints e anuncia o total listado', async () => {
	const sprints = [
		opcaoSprint({ id: 'e1', nome: 'Sprint 6', situacao: 'encerrada' }),
		opcaoSprint({ id: 'p1', nome: 'Sprint 8', situacao: 'planejada' }),
		opcaoSprint({ id: 'a1', nome: 'Sprint 7', situacao: 'em-andamento' }),
		opcaoSprint({
			id: 'p2',
			nome: 'Sprint 9',
			situacao: 'planejada',
			inicioPlanejado: '2027-01-04',
		}),
	]
	const html = await renderPagina({
		opcoesSprints: () =>
			resolvido({
				capacidades: TODAS_CAPACIDADES,
				sprints,
				disponiveis: sprints,
			}),
		listarSprints: () => resolvido(sprints),
	})
	const visivel = textoPlano(html)

	assert.match(visivel, /4 sprints listadas/)
	assert.deepEqual(rotulosDeH3(html), GRUPOS)
	assert.deepEqual(
		[...html.matchAll(/aria-label="(\d+) (sprint|sprints)"/g)].map(
			(correspondencia) => correspondencia[0],
		),
		[
			'aria-label="1 sprint"',
			'aria-label="2 sprints"',
			'aria-label="1 sprint"',
		],
	)
	// Capacidade de criação liberada: o cabeçalho oferece a nova sprint.
	assert.match(visivel, /Nova sprint/)
	assert.doesNotMatch(visivel, /Carregando sprints\.\.\./)
})

test('página sem sprints mostra o vazio e zera a contagem', async () => {
	const html = await renderPagina({ listarSprints: () => resolvido([]) })
	const visivel = textoPlano(html)

	assert.match(visivel, /0 sprints listadas/)
	assert.match(visivel, /Nenhuma sprint planejada/)
	assert.match(
		visivel,
		/Quando houver sprints criadas, elas aparecerão agrupadas por situação\./,
	)
	assert.equal(contar(html, /sprints-grupo-/g), 0)
	assert.doesNotMatch(visivel, /Nenhuma sprint encontrada/)
})

test('página anuncia a falha das opções e oferece nova tentativa', async () => {
	const html = await renderPagina({
		opcoesSprints: () =>
			recusado(
				new Error('Não foi possível carregar as opções das sprints.'),
			),
	})
	const visivel = textoPlano(html)

	assert.match(html, /role="alert"/)
	assert.match(visivel, /Falha ao carregar as sprints/)
	assert.match(
		visivel,
		/Não foi possível carregar as opções das sprints\./,
	)
	assert.match(visivel, /Tentar novamente/)
	// Sem opções não há como filtrar nem listar: os blocos não são montados.
	assert.doesNotMatch(html, /aria-label="Filtros das sprints"/)
	assert.doesNotMatch(visivel, /Nenhuma sprint planejada/)
})
