import { createHashRouter, Navigate } from 'react-router-dom'
import { Shell } from './Shell'
import { ProtectedRoute } from './ProtectedRoute'
import { DEMO_MODE } from '../services/demoMode'

import WelcomePage from '../pages/WelcomePage'
import LoginPage from '../pages/LoginPage'
import DashboardPage from '../pages/DashboardPage'
import EquipePage from '../pages/EquipePage'
import GestaoPage from '../pages/GestaoPage'
import AtividadesPage from '../pages/AtividadesPage'
import BacklogPage from '../pages/atividades/BacklogPage'
import FinanceiroPage from '../pages/FinanceiroPage'
import CompeticoesPage from '../pages/CompeticoesPage'
import DocumentacaoPage from '../pages/DocumentacaoPage'
import { PlaceholderPage } from '../components/shared/PlaceholderPage'
import ConfiguracoesPage from '../pages/ConfiguracoesPage'

// Routes:
//   /          → Welcome (AFK default, logo + blank wallpaper)
//   /login     → Login form (only reachable via welcome click/keypress)
//   /app/*     → Authenticated shell. Users land on /app/dashboard after login.
export const router = createHashRouter([
	{
		path: '/app',
		element: (
			<ProtectedRoute>
				<Shell />
			</ProtectedRoute>
		),
		children: [
			{ index: true, element: <Navigate to="/app/dashboard" replace /> },
			{ path: 'gestao', Component: GestaoPage },
			{ path: 'dashboard', Component: DashboardPage },
			{
				path: 'equipe',
				element: <Navigate to="/app/equipe/integrantes" replace />,
			},
			{
				path: 'pessoas',
				element: <PlaceholderPage title="Pessoas e Participação" />,
			},
			{
				path: 'governanca',
				element: <PlaceholderPage title="Governança" />,
			},
			...(DEMO_MODE
				? [
						{
							path: 'atividades',
							Component: AtividadesPage,
							children: [
								{
									index: true,
									element: <Navigate to="backlog" replace />,
								},
								{
									path: 'quadro',
									element: (
										<PlaceholderPage title="Quadro de atividades" />
									),
								},
								{ path: 'backlog', Component: BacklogPage },
								{
									path: 'sprints',
									element: (
										<PlaceholderPage title="Sprints" />
									),
								},
							],
						},
					]
				: [
						{
							path: 'atividades/*',
							element: <Navigate to="/app/dashboard" replace />,
						},
					]),
			{ path: 'financeiro', Component: FinanceiroPage },
			{ path: 'competicoes', Component: CompeticoesPage },
			{ path: 'documentacao', Component: DocumentacaoPage },
			{ path: 'configuracoes', Component: ConfiguracoesPage },
			{ path: 'equipe/integrantes', Component: EquipePage },
			{ path: 'equipe/subsistemas', Component: EquipePage },
			{ path: 'equipe/financeiro', Component: EquipePage },
			{ path: 'equipe/permissoes', Component: EquipePage },
			{ path: 'equipe/auditoria', Component: EquipePage },
			{
				path: 'equipe/cargos',
				element: <Navigate to="/app/equipe/permissoes" replace />,
			},
			...[
				['financeiro/solicitacoes', 'Solicitações de compra'],
				['financeiro/compras', 'Compras e aprovações'],
				['financeiro/movimentacoes', 'Movimentações'],
			].map(([path, title]) => ({
				path,
				element: <PlaceholderPage title={title} />,
			})),
		],
	},
	{ path: '/login', Component: LoginPage },
	{ path: '/', Component: WelcomePage },
	{ path: '*', element: <Navigate to="/" replace /> },
])
