import { Link, Outlet, useLocation } from 'react-router-dom'
import { IndicacoesPainel } from '../components/pages/atividades/indicacoes/IndicacoesPainel'

const TABS = [
	{ label: 'Quadro', to: '/app/atividades/quadro', id: 'quadro' },
	{ label: 'Backlog', to: '/app/atividades/backlog', id: 'backlog' },
	{ label: 'Sprints', to: '/app/atividades/sprints', id: 'sprints' },
] as const

export default function AtividadesPage() {
	const location = useLocation()
	const segmento = location.pathname.split('/')[3]
	const ativo = TABS.some((tab) => tab.id === segmento) ? segmento : 'backlog'

	return (
		<div className="mx-auto w-full max-w-7xl min-w-0 px-4 py-6 sm:px-8 sm:py-10">
			<header>
				<h1 className="text-2xl font-bold tracking-tight text-ink sm:text-3xl">
					Atividades e sprints
				</h1>
				<p className="mt-1 text-sm text-mute">
					Organize o trabalho do Backlog, acompanhe o Quadro e planeje
					as Sprints.
				</p>
			</header>

			<IndicacoesPainel />

			<nav
				aria-label="Áreas de Atividades e Sprints"
				className="mt-7 flex min-w-0 gap-1 border-b border-hairline"
			>
				{TABS.map((tab) => (
					<Link
						key={tab.id}
						to={tab.to}
						aria-current={ativo === tab.id ? 'page' : undefined}
						className={`relative inline-flex min-h-11 min-w-0 flex-1 items-center justify-center px-2 text-center text-sm font-semibold transition-colors sm:flex-none sm:px-4 ${ativo === tab.id ? 'text-ink after:absolute after:inset-x-0 after:-bottom-px after:h-[3px] after:bg-red-light' : 'text-mute hover:text-ink'}`}
					>
						{tab.label}
					</Link>
				))}
			</nav>

			<Outlet />
		</div>
	)
}
