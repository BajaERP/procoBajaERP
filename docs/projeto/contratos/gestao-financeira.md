# Contrato da API · Gestão Financeira (Módulo 03)

Contrato compartilhado entre backend e frontend para o Módulo 03 (**Gestão Financeira**), referente à issue `#59` (`[M03-01]`) e às entregas dependentes (`#71`, `#99`, `#72`, `#142`, `#159`, `#170`, `#161`, `#171`, `#73`, `#100`, `#101`, `#143`, `#160`, `#144`, `#177`, `#183`, além de `#180`/`#185` no Dashboard e `#184` em Competições e Eventos).

- **Referências:** [Guia do módulo](../modulos/gestao-financeira.md) · [Dashboard e Indicadores](../modulos/dashboard-e-indicadores.md) · [Documentação](../modulos/documentacao.md) · [Competições e Eventos](../modulos/competicoes-e-eventos.md) · [Guia de modelagem](../modelagem.md) · [Vocabulário do domínio](../../../CONTEXT.md) · [Arquitetura do backend](../../../backend/ARCHITECTURE.md)
- **Limite de escopo de banco:** o contrato usa integralmente o esquema vigente na `develop` (`DBML v6`, migrações Flyway `V1` a `V11`), sem criar nem alterar tabelas, colunas, índices ou restrições.
- **Decisão de autorização:** a responsabilidade de **Gestor Financeiro** decorre da associação ativa de um Usuário com `Perfil.GESTOR` ao Subsistema canônico `Financeiro` ([ADR 0002](../../adr/0002-gestor-financeiro-derivado-do-subsistema.md)), exposta na sessão como `gestorFinanceiro: boolean` (e `false` imediatamente após perder o vínculo, ser desativado ou trocar de Perfil). A autorização das rotas e dos campos sensíveis valida `Perfil`, `gestorFinanceiro`, vínculo de Subsistema, papel do titular vigente e a regra de **Solicitante** diretamente no backend.

---

## 1. Sessão, CSRF, formatos e representação exata de BRL

- **Autenticação e sessão:** sessão no servidor via cookie `JSESSIONID` (`HttpOnly`), enviada com `credentials: "same-origin"` ([ADR 0001](../../adr/0001-sessao-no-servidor.md)).
- **Proteção CSRF:** todas as requisições que alteram estado (`POST`, `PUT`, `DELETE`) exigem o token obtido em `GET /api/auth/csrf` (cookie `XSRF-TOKEN`) reenviado no cabeçalho `X-XSRF-TOKEN`.
- **Bloqueio por Senha provisória:** qualquer rota de `/api/financeiro/**` retorna `403 Forbidden` (via `TrocaDeSenhaPendenteHandler`) enquanto `trocaDeSenhaPendente` for `true`.
- **Sessão ausente ou expirada:** retorna `401 Unauthorized`.
- **Identificadores e campos:** IDs numéricos (`number` / `Long`), propriedades JSON em `camelCase`, `Content-Type: application/json`.
- **Datas e fuso horário:**
  - Datas civis (`LocalDate`): formato ISO-8601 `AAAA-MM-DD` (`dataCotacao`, `dataPrevistaPagamento`, `dataMovimentacao`, `dataPrevista`, filtros `inicio`/`fim`).
  - Instantes (`OffsetDateTime` / `timestamptz`): formato ISO-8601 com offset/UTC (ex.: `"2026-12-01T14:30:00Z"`).
  - Toda regra de calendário, comparação com "hoje" e agrupamento por data civil usa o fuso **`America/Sao_Paulo`**.
- **Representação exata de valores em BRL:**
  - Todos os valores monetários em requisições e respostas são **inteiros exatos em centavos** (`number` inteiro `Long`), com sufixo explícito `Centavos` (ex.: `125090` = R$ 1.250,90; `0` = R$ 0,00) e moeda fixa `"BRL"`.
  - No backend, `valorCentavos` converte 1:1 para `BigDecimal.valueOf(centavos, 2)` em colunas `numeric(14,2)` do PostgreSQL; no frontend e nos mocks, operar sempre sobre inteiros evita erros de arredondamento de ponto flutuante (`0.1 + 0.2`).
  - Qualquer tentativa de enviar decimal não inteiro em campo `*Centavos`, valor inválido para a operação (ex.: `<= 0` em Movimentação ou `< 0` em Previsão/Orçamento/item) ou `moeda` diferente de `"BRL"` retorna `422 Unprocessable Content`.
- **Quantidades de itens (`solicitacoes_itens.quantidade`):**
  - Número positivo (`> 0`) com até **3 casas decimais** (mapeado 1:1 para `numeric(12,3)`), acompanhado opcionalmente de `unidade` (`1..30` caracteres).
- **Referências curtas reutilizadas:**
  - `Resumo`: `{ "id": number, "nome": string }`
  - `SubsistemaFinanceiroResumo`: `{ "id": number, "nome": string, "ativo": boolean }`
  - `FornecedorResumo`: `{ "id": number, "nome": string, "ativo": boolean }`
  - `CategoriaFinanceiraResumo`: `{ "id": number, "nome": string, "tipo": TipoMovimentacao, "ativo": boolean }`
  - `EventoResumo`: `{ "id": number, "nome": string, "tipo": "REUNIAO" | "EVENTO" | "COMPETICAO", "inicioEm": "ISO-8601" }`

---

## 2. Entidades do módulo, domínios e enums

### 2.1 Distinção entre os conceitos do Módulo 03

| Conceito | Tabela(s) (`V4`/`V11`) | Papel no fluxo e limites |
|---|---|---|
| **Solicitação** | `solicitacoes_compra` | Cabeçalho único do pedido de compra (`id`, `solicitante`, `status`, `revisaoAtual`, `criadaEm`, `enviadaEm`). Acompanha todo o ciclo da ideia ao pagamento ou cancelamento. |
| **Revisão** | `revisoes_solicitacoes_compra`, `solicitacoes_itens`, `solicitacoes_compra_subsistemas` | Rodada versionada (`numeroRevisao >= 1`) da Solicitação com snapshot de `titulo`, `descricao`, `escopo`, `subsistemaIds`, `eventoId`, itens e observações. Revisão enviada (`enviadaEm != null`) é **imutável**. |
| **Orçamento** | `orcamentos_compra`, `orcamentos_itens` | Cotação de um `Fornecedor` vinculada a uma Revisão (`moeda = "BRL"`, `valorTotalCentavos` já com frete incluído, `linkOrcamento`, cobertura explícita dos itens e quantidades daquela Revisão via `orcamentos_itens`). |
| **Decisão** | `aprovacoes_compra` | Registro append-only de deliberação de `CAPITAO` ou `GESTOR_FINANCEIRO` sobre uma Revisão (`APROVADA` apontando para um `orcamentoId` da mesma Revisão, ou `REPROVADA` com `justificativa`). |
| **Compra** | `compras` | Registro criado automaticamente quando a Revisão atinge aprovação conjunta válida (`solicitacao_id` único). Guarda `revisaoAprovada`, `orcamentoEscolhidoId`, `dataPrevistaPagamento`, `realizadaEm` e `referenciaPagamento`. |
| **Movimentação** | `movimentacoes_financeiras` | Lançamento efetivo no caixa (`ENTRADA` ou `SAIDA`, sempre `valorCentavos > 0`). Pode ser **avulsa** (`compraId == null && reembolsoDaCompraId == null`), **Pagamento de Compra** (`SAIDA` com `compraId != null`, no máximo 1 `ATIVA` por Compra via `ux_movimentacoes_pagamento_ativo_por_compra`) ou **Reembolso de Compra** (`ENTRADA` com `reembolsoDaCompraId != null` e `compraId == null`). Nunca é excluída; pode ser cancelada com justificativa, autor e data. |
| **Previsão** | `previsoes_financeiras` | Expectativa futura de caixa (`PENDENTE`, `REALIZADA`, `CANCELADA`). Pode ser **avulsa** ou **vinculada a uma Compra** (`compraId != null`, sempre `SAIDA`, única não cancelada via `ux_previsao_compra_nao_cancelada`). Apenas `PENDENTE` entra na Previsão de caixa. |

### 2.2 Domínios enumerados (`V4`) e derivados

| Tipo | Valores aceitos / expostos | Observações |
|---|---|---|
| `EscopoCompra` | `GERAL`, `SUBSISTEMAS` | `GERAL` é restrito a Capitão/Gestor (sem subsistemas); `SUBSISTEMAS` vincula 1 ou mais Subsistemas (sem rateio do valor). |
| `StatusCompra` | `PLANEJADA`, `AGUARDANDO_APROVACAO`, `APROVADA`, `REPROVADA`, `REALIZADA_PAGA`, `CANCELADA` | Estado atual da Solicitação (`solicitacoes_compra.status`). |
| `PapelAprovador` | `CAPITAO`, `GESTOR_FINANCEIRO` | `CAPITAO` corresponde a `CAPITAO_ADMIN` ativo; `GESTOR_FINANCEIRO` ao `GESTOR` ativo vinculado ao Subsistema `Financeiro`. |
| `DecisaoAprovacao` | `APROVADA`, `REPROVADA` | `APROVADA` exige `orcamentoId` da mesma Revisão; `REPROVADA` exige `justificativa` e encerra a análise da Revisão. |
| `TipoMovimentacao` | `ENTRADA`, `SAIDA` | Deve coincidir com o `tipo` da `CategoriaFinanceira` vinculada (`FK` composta em `V4`). |
| `SituacaoMovimentacao` | `ATIVA`, `CANCELADA` | Apenas `ATIVA` compõe saldo efetivo e total de gastos/reembolsos. |
| `SituacaoPrevisaoFinanceira` | `PENDENTE`, `REALIZADA`, `CANCELADA` | `REALIZADA` exige `movimentacaoEfetivaId` do mesmo `tipo` (e mesma `compraId` quando vinculada). Apenas `PENDENTE` entra na Previsão de caixa. |
| `OrigemMovimentacao` | `AVULSA`, `PAGAMENTO_COMPRA`, `REEMBOLSO_COMPRA` | Classificação derivada exposta nas respostas de Movimentações. |
| `TipoDocumentoCompra` | `NOTA_FISCAL`, `COMPROVANTE`, `OUTRO` | Uso previsto na issue `#171` (`documentos_compras.tipo`). |

---

## 3. Visibilidade, confidencialidade (RF32), permissões e `capacidades`

### 3.1 Matriz de permissões por Perfil e contexto

| Operação / Consulta | `CAPITAO_ADMIN` e `GESTOR` com `gestorFinanceiro: true` | `GESTOR` sem `gestorFinanceiro` | `LIDER` e `MEMBRO` (ativos) | `ORIENTADOR` |
|---|---|---|---|---|
| **Abrir Solicitação (`POST /api/financeiro/solicitacoes`)** | Sim (`GERAL` ou `SUBSISTEMAS`) | Sim (`GERAL` ou `SUBSISTEMAS`) | Sim, exclusivamente para `[seuSubsistemaId]` (`SUBSISTEMAS`) | Não |
| **Consultar Solicitações (`GET /api/financeiro/solicitacoes`)** | Todas | Todas (valores e campos sensíveis regidos pela **Regra do Solicitante**) | Próprias ou em que o próprio Subsistema participa (valores pela **Regra do Solicitante**) | Apenas Solicitações com ao menos 1 Subsistema ativo ou `GERAL`, sempre sem valores (`valoresAutorizados: false`) |
| **Editar Revisão `PLANEJADA`, gerenciar Orçamentos, enviar, retirar ou preparar nova Revisão após `REPROVADA`** | Qualquer Solicitação | Apenas se for o **Solicitante** (ou regras do Solicitante) | Apenas se for o **Solicitante** (do próprio Subsistema) | Não |
| **Cancelar Solicitação em `PLANEJADA`, `AGUARDANDO_APROVACAO` ou `REPROVADA`** | Qualquer Solicitação (com motivo) | Apenas se for o **Solicitante** (com motivo) | Apenas se for o **Solicitante** (com motivo) | Não |
| **Decidir Revisão (`APROVADA` / `REPROVADA`)** | `CAPITAO_ADMIN` decide pelo papel `CAPITAO`; `gestorFinanceiro` decide pelo papel `GESTOR_FINANCEIRO` | Não | Não | Não |
| **Definir Previsão da Compra, cancelar Compra `APROVADA`, registrar/corrigir Pagamento e registrar Reembolso** | Sim | Não | Não | Não |
| **Consultar e operar Caixa (`movimentacoes`), Previsões (`previsoes`), Categorias, Saldo e Relatórios (`resumo`, `relatorios/gastos`, `eventos/{eventoId}/registros`)** | Sim | **Não** (`403 Forbidden`) | **Não** (`403 Forbidden`) | **Não** (`403 Forbidden`) |
| **Cadastrar Fornecedor** | Sim (CRUD completo) | Pode criar na preparação da Solicitação; não edita/desativa nem vê `documentoFiscal`/`contato`/`observacoes` restritos | Pode criar na preparação da Solicitação; não vê dados restritos | Não |

### 3.2 Regra do Solicitante e supressão de dados sensíveis (`valoresAutorizados`)

O servidor calcula `valoresAutorizados: boolean` por usuário autenticado e estado atual da Solicitação **antes** de serializar qualquer resposta:

1. **`valoresAutorizados = true` quando:**
   - O usuário autenticado é `CAPITAO_ADMIN` ou `GESTOR` ativo com `gestorFinanceiro: true`; **OU**
   - O usuário autenticado é o **Solicitante** (`solicitante.id == ator.id`) **e** a Solicitação **ainda não foi encerrada por Pagamento ou cancelamento** (`status` em `PLANEJADA`, `AGUARDANDO_APROVACAO`, `REPROVADA` ou `APROVADA`). Nesse estado, o Solicitante precisa consultar valores unitários estimados, links de referência, Orçamentos, totais com frete e justificativas de Reprovação para acompanhar, corrigir e reenviar sua Solicitação.
   - *Obs.:* Mesmo com `valoresAutorizados = true` na própria Solicitação, um Solicitante sem papel financeiro continua bloqueado (`403 Forbidden`) de decidir aprovações, operar caixa/Pagamentos/Previsões e consultar saldo, relatórios ou outros processos financeiros.
2. **`valoresAutorizados = false` quando:**
   - A Solicitação passa para `REALIZADA_PAGA` ou `CANCELADA` (inclusive para o próprio **Solicitante**, salvo se ele possuir `CAPITAO_ADMIN` ou `gestorFinanceiro: true`), **OU**
   - O usuário autenticado não tem acesso financeiro e **não** é o Solicitante daquela Solicitação (`GESTOR` comum, `LIDER`, `MEMBRO` do Subsistema, `ORIENTADOR`).
3. **Campos mantidos vs. suprimidos quando `valoresAutorizados == false`:**
   - **Preservados:** `id`, `titulo`, `descricao`, `escopo`, `compartilhada`, `subsistemas`, `evento`, `status`, `revisaoAtual`, `solicitante`, `criadaEm`, `enviadaEm`, `atualizadaEm`, `itens` (somente `id`, `descricao`, `quantidade`, `unidade`), `historicoStatus` (sempre mantendo `statusAnterior`, `statusNovo`, `alteradoPor`, `alteradoEm`, porém **ocultando `motivo`** como `null` para não vazar valores em justificativas de Reprovação/Cancelamento) e `compra.id` / `compra.realizadaEm` (se existente).
   - **Suprimidos (`null` ou `[]`):**
     - Nos itens: `valorUnitarioEstimadoCentavos: null`, `linkReferencia: null`, `observacoes: null`.
     - Na Revisão: `observacoes: null`, `orcamentos: []` (sem fornecedores, links nem totais), `aprovacoes` (`decisoes: []`, `divergenciaOrcamento: null`, `gestorFinanceiroAusente: false`).
     - No histórico: `historicoStatus[*].motivo: null` (além de qualquer valor em revisões anteriores).
     - Na `compra` vinculada: `valorAprovadoCentavos: null`, `valorEfetivoPagoCentavos: null`, `referenciaPagamento: null`, `observacoes: null`, `orcamentoEscolhido: null`, `previsaoVinculada: null`, `pagamentoAtivo: null`, `reembolsos: []`, `totalReembolsadoCentavos: null`, `documentos: []` (ou restritos conforme ACL de Documentação).
     - No resumo de listas (`SolicitacaoResumo`): `valorReferenciaCentavos: null`, `orcamentosCount: 0` (mantém `quantidadeItens`).
4. **Regra de `404` vs. `403`:**
   - Para `LIDER` e `MEMBRO`, consultar diretamente (`GET /api/financeiro/solicitacoes/{id}` ou `/historico`) uma Solicitação de outro Subsistema em que não é Solicitante retorna `404 Not Found`.
   - Para `ORIENTADOR`, consultar diretamente uma Solicitação vinculada apenas a Subsistemas inativos (sem Subsistema ativo e não `GERAL`) retorna `404 Not Found`.
   - Para rotas exclusivamente financeiras (`/movimentacoes/**`, `/previsoes/**`, `/compras/**`, `/categorias/**`, `/resumo`, `/relatorios/gastos`, `/eventos/{eventoId}/registros`), qualquer usuário sem `CAPITAO_ADMIN` nem `gestorFinanceiro: true` recebe `403 Forbidden` — inclusive um `GESTOR` imediatamente após perder o vínculo com o Subsistema `Financeiro`.

### 3.3 Objetos `capacidades`

- **`CapacidadesModuloFinanceiro`** (retornado em `GET /api/financeiro/opcoes`):
  - `podeSolicitarCompra: boolean` (`true` para `CAPITAO_ADMIN`, `GESTOR`, `LIDER` ou `MEMBRO` ativos com Subsistema; `false` para `ORIENTADOR`)
  - `podeSolicitarEscopoGeralECompartilhado: boolean` (`true` para `CAPITAO_ADMIN` e `GESTOR`)
  - `podeAprovarComoCapitao: boolean` (`true` para `CAPITAO_ADMIN`)
  - `podeAprovarComoFinanceiro: boolean` (`true` para `gestorFinanceiro: true`)
  - `podeOperarFinanceiro: boolean` (`true` para `CAPITAO_ADMIN` ou `gestorFinanceiro: true`: caixa, Previsões, Pagamentos, correções, Reembolsos e categorias)
  - `podeConsultarSaldoERelatorios: boolean` (`true` para `CAPITAO_ADMIN` ou `gestorFinanceiro: true`)
  - `podeGerenciarFornecedores: boolean` (`true` para `CAPITAO_ADMIN` ou `gestorFinanceiro: true`)
- **`CapacidadesSolicitacao`** (em cada `SolicitacaoResumo` e `SolicitacaoDetalhe`):
  - `podeEditarPlanejamento: boolean`
  - `podeGerenciarOrcamentos: boolean`
  - `podeEnviarParaAprovacao: boolean` (`true` quando `status == PLANEJADA` e há permissão de edição, ainda que requisitos de envio estejam pendentes — detalhados em `requisitosEnvioPendentes`)
  - `podeRetirarDaAnalise: boolean` (`status == AGUARDANDO_APROVACAO` para Solicitante, Capitão ou Gestor Financeiro)
  - `podePrepararNovaRevisao: boolean` (`status == REPROVADA` para Solicitante, Capitão ou Gestor Financeiro; ou `status == APROVADA` antes do pagamento para Capitão ou Gestor Financeiro)
  - `podeAprovarOuReprovar: boolean` (`status == AGUARDANDO_APROVACAO` e ator ocupa `CAPITAO` ou `GESTOR_FINANCEIRO`)
  - `podeCancelar: boolean` (`status` em `PLANEJADA`/`AGUARDANDO_APROVACAO`/`REPROVADA` para Solicitante ou Capitão/Gestor Financeiro; em `APROVADA` sem Pagamento ativo, apenas Capitão/Gestor Financeiro)
  - `podeRegistrarPagamento: boolean` (`status == APROVADA` e ator opera financeiro)
  - `podeCorrigirPagamento: boolean` (`status == REALIZADA_PAGA` e ator opera financeiro)
  - `podeRegistrarReembolso: boolean` (`status == REALIZADA_PAGA`, há Saída ativa com `saldoReembolsavelCentavos > 0` e ator opera financeiro)
- **`CapacidadesMovimentacao`** e **`CapacidadesPrevisao`**:
  - `CapacidadesMovimentacao`: `{ podeCancelar: boolean }` (`true` apenas para Capitão/Gestor Financeiro quando `situacao == ATIVA`; se `origem == PAGAMENTO_COMPRA`, orienta a usar a correção da Compra ou aciona o fluxo equivalente).
  - `CapacidadesPrevisao`: `{ podeRealizar: boolean, podeCancelar: boolean }` (`true` apenas para Capitão/Gestor Financeiro quando `situacao == PENDENTE`; para Previsão vinculada a Compra, a realização ocorre exclusivamente pelo Pagamento da Compra, portanto `podeRealizar: false` avulso e `podeCancelar: false` direto fora do cancelamento da Compra).

---

## 4. Regras de negócio e fluxos transacionais

### 4.1 Solicitações, Revisões e Orçamentos (`#71`)

1. **Preparação em `PLANEJADA`:**
   - Aceita salvar rascunho sem completar os três Orçamentos nem todos os itens.
   - `escopo == GERAL`: permitido apenas para `CAPITAO_ADMIN` ou `GESTOR`; exige `subsistemaIds` vazio (`[]`).
   - `escopo == SUBSISTEMAS`: exige ao menos `1` Subsistema existente (e ativo para abertura); para `LIDER` e `MEMBRO`, `subsistemaIds` deve conter exclusivamente `[ator.subsistema.id]`; vários Subsistemas (`subsistemaIds.size() > 1`) só são permitidos para `CAPITAO_ADMIN` e `GESTOR`.
   - `eventoId` (opcional): quando informado, deve existir na tabela `eventos`; é gravado na Revisão (`revisoes_solicitacoes_compra.evento_id`).
2. **Orçamentos e cobertura de itens (`orcamentos_compra` + `orcamentos_itens`):**
   - Cada Orçamento pertence a `(solicitacaoId, revisaoAtual)`, referencia um `Fornecedor` ativo, informa `linkOrcamento` (URL/referência não vazia), `moeda = "BRL"`, `valorTotalCentavos >= 0` (com frete incluído no total), opcionalmente `dataCotacao` e `observacoes`, e a lista de `itemIds` daquela Revisão cobertos pelo Orçamento.
   - Ao vincular cada item em `orcamentos_itens`, o backend grava `(orcamento_id, item_id, solicitacao_id, revisao_solicitacao, quantidade)` respeitando a FK composta `fk_orcamento_item_item` da `V11`.
   - Editar os itens de uma Revisão `PLANEJADA` atualiza/revalida a cobertura em `orcamentos_itens`; qualquer Orçamento cuja lista de itens deixe de corresponder exatamente aos itens e quantidades atuais passa a constar como pendente/incompleto para envio.
3. **Envio para aprovação (`POST /api/financeiro/solicitacoes/{id}/envio`):**
   - Só permitido em `status == PLANEJADA`.
   - Exige: (a) pelo menos `1` item na Revisão atual; (b) pelo menos `3` Orçamentos em `"BRL"` de **Fornecedores distintos** (`fornecedor_id` distintos entre si) na Revisão atual; (c) cada um desses `>= 3` Orçamentos deve cobrir **todos os itens com suas exatas quantidades** da Revisão atual.
   - Caso falhe, responde `422 Unprocessable Content` com diagnóstico estruturado (`fornecedoresValidos`, `minimoFornecedores: 3`, `quantidadeItensRevisao`, `itensSemCoberturaCompleta`, `erros`).
   - Ao validar com sucesso: marca `revisoes_solicitacoes_compra.enviada_em = agora`, atualiza `solicitacoes_compra.enviada_em = agora` (na primeira submissão ou mais recente) e `status = AGUARDANDO_APROVACAO`, gravando o histórico em `historico_solicitacoes_compra`.
4. **Imutabilidade da Revisão enviada, retirada e nova Revisão:**
   - Enquanto `revisoes_solicitacoes_compra.enviada_em != null`, seus snapshots, itens, Subsistemas e Orçamentos são **imutáveis** (`409 Conflict` em `PUT` de itens/Orçamentos).
   - **Retirada da análise (`POST .../retirada`):** em `AGUARDANDO_APROVACAO`, devolve a Solicitação para `PLANEJADA` criando uma **nova linha** em `revisoes_solicitacoes_compra` (`numero_revisao = revisaoAtual + 1`, copiando os dados, itens, Subsistemas e Orçamentos da Revisão retirada), atualizando `solicitacoes_compra.revisao_atual` e mantendo a Revisão anterior e eventuais decisões parciais preservadas no histórico.
   - **Correção após Reprovação (`POST .../nova-revisao`):** em `REPROVADA`, abre `numero_revisao = revisaoAtual + 1` em `status = PLANEJADA` (copiando ou preparando a base anterior para edição) e preserva integralmente a Revisão reprovada e sua decisão/justificativa.
   - **Reabertura de Compra aprovada antes do Pagamento (`POST .../nova-revisao`):** em `APROVADA` (sem Pagamento realizado), Capitão ou Gestor Financeiro pode abrir nova Revisão quando houver aumento do total com frete ou troca de Fornecedor: retorna a Solicitação para `PLANEJADA` em `revisaoAtual = N + 1` e cancela eventual `Previsao` vinculada `PENDENTE` com motivo automático rastreável. Enquanto `solicitacao.status != APROVADA` ou `compra.revisaoAprovada != solicitacao.revisaoAtual`, o registro existente em `compras` (vinculado à Revisão `N`) fica **suspenso e bloqueado para Pagamento ou Previsão** (`409 Conflict`). Quando a Revisão `N + 1` obtiver aprovação conjunta, o registro existente em `compras` é atualizado na mesma transação para `(revisao_aprovada = N + 1, orcamento_escolhido_id = novoOrcamentoId, data_prevista_pagamento = null)`.
5. **Cancelamento da Solicitação (`POST .../cancelamento`):**
   - Exige `motivo` obrigatório (gravado em `historico_solicitacoes_compra`, cumprindo `chk_historico_justificativa_obrigatoria`).
   - Permitido para o **Solicitante** em `PLANEJADA`, `AGUARDANDO_APROVACAO` ou `REPROVADA`; em `APROVADA` (sem Pagamento), restrito a Capitão/Gestor Financeiro (via cancelamento da Compra). Recusa com `409 Conflict` se já estiver `REALIZADA_PAGA` ou `CANCELADA`.

### 4.2 Aprovação conjunta, divergência e troca de titular (`#99`)

1. **Titulares vigentes no momento da decisão:**
   - Papel `CAPITAO`: exige usuário autenticado ativo com `Perfil.CAPITAO_ADMIN`.
   - Papel `GESTOR_FINANCEIRO`: exige usuário autenticado ativo com `isGestorFinanceiro() == true` (`Perfil.GESTOR` + Subsistema `Financeiro`). Se não houver titular vinculado/ativo no Subsistema `Financeiro`, a Solicitação exibe `gestorFinanceiroAusente: true`.
2. **Persistência das decisões (`aprovacoes_compra` · `V11`):**
   - A `V11` removeu o índice único antigo `(solicitacao_id, revisao_solicitacao, papel_aprovador)`, tornando `aprovacoes_compra` um histórico **append-only** ordenado por `(decidido_em DESC, id DESC)`.
   - Quando um usuário com papel `CAPITAO` ou `GESTOR_FINANCEIRO` decide na Revisão atual (`AGUARDANDO_APROVACAO`), o backend verifica com lock pessimista na Solicitação:
     - Enquanto `status == AGUARDANDO_APROVACAO`, o titular vigente de cada papel pode alterar sua escolha de Orçamento (por exemplo, para resolver uma divergência) ou registrar `REPROVADA`: o servidor grava uma nova linha append-only em `aprovacoes_compra`, de modo que a linha anterior daquele papel passe a ser retornada com `vigente: false`.
     - Apenas o reenvio idêntico da **exata mesma** combinação `(decisao, orcamentoId)` já vigente para o mesmo titular naquela Revisão é rejeitado com `409 Conflict`.
     - Se uma decisão anterior do papel nesta Revisão foi tomada por um **titular anterior** (que deixou o cargo de Capitão por sucessão ou deixou o vínculo de Gestor Financeiro), o sistema **conserva o registro anterior intacto** e exige a decisão do **novo titular vigente**; na leitura, a decisão do titular anterior aparece com `vigente: false` (`substituidaPorTrocaTitular: true`), e aquele papel segue pendente até o titular atual decidir.
3. **Efeitos da decisão:**
   - **`REPROVADA`:** exige `justificativa` não vazia (`chk_aprovacao_reprovada_justificada`), grava a decisão com `orcamentoId: null`, altera `solicitacoes_compra.status = REPROVADA` e grava `historico_solicitacoes_compra` (encerrando imediatamente a análise da Revisão atual).
   - **`APROVADA`:** exige `orcamentoId` pertencente à `(solicitacaoId, revisaoAtual)`.
     - Consulta a decisão vigente (`vigente == true`, tomada pelo **titular atualmente ativo** naquele papel nesta Revisão):
       - Se o outro papel ainda não tem decisão vigente do seu titular atual (ou se houve troca de titular após a decisão anterior): mantém `status = AGUARDANDO_APROVACAO` e `divergenciaOrcamento: false`.
       - Se ambos os titulares vigentes possuem decisão `APROVADA` na Revisão atual, porém com **`orcamentoId` diferentes**: mantém `status = AGUARDANDO_APROVACAO` com `divergenciaOrcamento: true` (`pendenteCapitao: false`, `pendenteFinanceiro: false`), permitindo que qualquer um dos titulares vigentes envie nova escolha em `/decisoes` para convergir sem precisar abrir nova Revisão (ou que o Solicitante retire/ajuste).
       - Se ambos os titulares vigentes aprovaram o **mesmo `orcamentoId`**: altera `solicitacoes_compra.status = APROVADA`, grava `historico_solicitacoes_compra`, e cria (ou atualiza, em caso de reabertura de `APROVADA`) o registro em `compras` apontando para `(solicitacaoId, revisaoAtual, orcamentoId)`.
4. **Estabilidade de Compras já aprovadas:**
   - Mudanças posteriores de Capitão ou de Gestor Financeiro **não revogam** `compras` já `APROVADA` nem alteram decisões históricas.

### 4.3 Caixa e Previsões avulsas (`#72`)

1. **Movimentações avulsas (`ENTRADA` ou `SAIDA`):**
   - Acesso restrito a Capitão e Gestor Financeiro (`403 Forbidden` para qualquer outro perfil, inclusive `GESTOR` comum).
   - Valida `categoriaId` existente, `ativo == true` e `categoria.tipo == dados.tipo` (`422` se incompatível, antes da `FK` composta `(categoria_id, tipo)`), `valorCentavos > 0`, `dataMovimentacao` não nula, `descricao` obrigatória e `eventoId` opcional existente.
2. **Cancelamento de Movimentação avulsa (`POST /api/financeiro/movimentacoes/{id}/cancelamento`):**
   - Exige `motivo` obrigatório. Não apaga o registro: altera `situacao = CANCELADA`, preenche `cancelada_por_usuario_id`, `cancelada_em` e `justificativa_cancelamento` (`chk_cancelamento_rastreavel`).
   - Se a Movimentação `AVULSA` cancelada havia efetivado uma `Previsao` avulsa (`previsoes_financeiras.movimentacao_efetiva_id == mov.id`), na mesma transação essa `Previsao` retorna de `REALIZADA` para `PENDENTE` com `movimentacao_efetiva_id = null` (cumprindo `chk_previsao_realizacao` e permitindo nova realização correta ou cancelamento posterior com motivo). Se a Movimentação for `PAGAMENTO_COMPRA`, rejeita com `409` orientando a rota `/compras/{compraId}/pagamento/cancelamento`, que também sincroniza `compras`, `solicitacoes_compra` e `previsoes_financeiras`.
3. **Previsões avulsas (`PENDENTE` → `REALIZADA` ou `CANCELADA`):**
   - Criação exige `categoriaId` compatível com `tipo`, `valorEstimadoCentavos >= 0`, `dataPrevista` e `descricao`; `solicitacaoId` e `eventoId` opcionais existentes.
   - **Realização de Previsão avulsa (`POST .../realizacao`):** em única transação, cria a `Movimentacao` efetiva do mesmo `tipo` e `categoriaId` (com `valorCentavos > 0` e `dataMovimentacao` informados) e atualiza a Previsão para `REALIZADA` vinculando `movimentacao_efetiva_id` (cumprindo `chk_previsao_realizacao`).
   - **Cancelamento de Previsão avulsa (`POST .../cancelamento`):** exige `motivo` obrigatório e grava `situacao = CANCELADA`, `cancelada_por_usuario_id`, `cancelada_em` e `motivo_cancelamento`. Previsões vinculadas a Compras (`compraId != null`) são gerenciadas exclusivamente pelos fluxos da Compra (`#142`/`#159`).

### 4.4 Previsão vinculada, cancelamento e Pagamento de Compra (`#142`)

1. **Previsão vinculada à Compra (`PUT /api/financeiro/compras/{id}/previsao-pagamento`):**
   - Disponível apenas quando `solicitacao.status == APROVADA` e `compra.revisaoAprovada == solicitacao.revisaoAtual` (ainda não paga nem suspensa por reabertura; `409 Conflict` caso contrário). Recebe `{ dataPrevistaPagamento, categoriaId, observacoes? }` (ambos `dataPrevistaPagamento` e `categoriaId` de tipo `SAIDA` ativa são obrigatórios).
   - Atualiza `compras.data_prevista_pagamento` e, na mesma transação, cria ou atualiza a única `Previsao` não cancelada (`situacao = PENDENTE`, `tipo = SAIDA`, `compra_id = compra.id`, `solicitacao_id = compra.solicitacaoId`, `evento_id = revisao.eventoId`, `valor_estimado = orcamentoEscolhido.valorTotal`, `data_prevista = dataPrevistaPagamento`, garantindo `ux_previsao_compra_nao_cancelada`).
2. **Cancelamento de Compra `APROVADA` antes do Pagamento (`POST /api/financeiro/compras/{id}/cancelamento`):**
   - Restrito a Capitão e Gestor Financeiro; exige `motivo`. Recusa com `409 Conflict` se já houver Pagamento ativo (`REALIZADA_PAGA`) ou se já estiver `CANCELADA`.
   - Na mesma transação: altera `solicitacoes_compra.status = CANCELADA`, grava `historico_solicitacoes_compra` com o `motivo` e, se houver `Previsao` vinculada `PENDENTE`, marca-a como `CANCELADA` com o mesmo autor e motivo rastreável.
3. **Registro do Pagamento integral (`POST /api/financeiro/compras/{id}/pagamento`):**
   - Adquire lock pessimista (`PESSIMISTIC_WRITE`) na linha de `compras` (e `solicitacoes_compra`) antes de validar.
   - Exige `solicitacao.status == APROVADA`, `compra.revisaoAprovada == solicitacao.revisaoAtual`, `compras.realizada_em == null` e nenhuma Movimentação `ATIVA` ligada à Compra (`409 Conflict` em Pagamento duplicado, compra suspensa por reabertura ou requisição concorrente, reforçado pelo índice parcial `ux_movimentacoes_pagamento_ativo_por_compra`).
   - Corpo exige `dataPagamento`, `valorEfetivoCentavos` (`> 0`), `referenciaPagamento` (não vazia após `trim`, conforme `chk_compra_referencia_pagamento`), `categoriaId` (`SAIDA` ativa), `fornecedorId` (opcional — padrão é o do Orçamento aprovado) e `observacao` (opcional, obrigatória se desconto).
   - **Comparação com o Orçamento aprovado (`valorTotal` inclui frete):**
     - Se `fornecedorId` informado diferir de `orcamentoEscolhido.fornecedorId` **OU** `valorEfetivoCentavos > valorAprovadoCentavos`: recusa com `422 Unprocessable Content` e `codigo: "EXIGE_NOVA_REVISAO"` (sem gravar nada; orienta preparar nova Revisão e aprovação).
     - Se `valorEfetivoCentavos < valorAprovadoCentavos`: exige `observacao` não vazia (`422` se ausente).
     - Se `valorEfetivoCentavos == valorAprovadoCentavos` e mesmo Fornecedor: `observacao` é opcional.
   - **Transação única de Pagamento:**
     1. Grava `compras.realizada_em`, `compras.referencia_pagamento` (e `observacoes` se informada).
     2. Altera `solicitacoes_compra.status = REALIZADA_PAGA` e grava `historico_solicitacoes_compra`.
     3. Insere a única `Movimentacao` `SAIDA` `ATIVA` (`compra_id = compra.id`, `categoria_id`, `valor = valorEfetivo`, `data_movimentacao = dataPagamento`, `evento_id = revisaoAprovada.eventoId`).
     4. Se existir `Previsao` vinculada `PENDENTE` para a Compra, atualiza-a para `REALIZADA` preenchendo `movimentacao_efetiva_id` (cumprindo `chk_previsao_realizacao` e `fk_previsao_pagamento_da_compra` da `V11`).

### 4.5 Correção de Pagamento e Reembolsos (`#159`)

1. **Correção de Saída indevida (`POST /api/financeiro/compras/{id}/pagamento/cancelamento`):**
   - Restrito a Capitão e Gestor Financeiro; exige `motivo` obrigatório e adquire lock pessimista na Compra.
   - Exige Compra em `REALIZADA_PAGA` com Movimentação de Pagamento `ATIVA` (`409 Conflict` caso contrário).
   - Na mesma transação:
     1. Caso exista `Previsao` ligada a essa Movimentação (`movimentacao_efetiva_id`), retorna a `Previsao` para `PENDENTE` com `movimentacao_efetiva_id = null` (mantendo a consistência de `chk_previsao_realizacao` e permitindo que o próximo Pagamento a realize novamente).
     2. Marca a `Movimentacao` como `CANCELADA` (`cancelada_por_usuario_id`, `cancelada_em`, `justificativa_cancelamento = motivo`).
     3. Limpa `compras.realizada_em = null` e `compras.referencia_pagamento = null` e devolve `solicitacoes_compra.status = APROVADA`, gravando o `historico_solicitacoes_compra` com o motivo. A partir daí a Compra fica liberada para receber o Pagamento correto.
     - *Nota:* se já existirem Reembolsos ativos vinculados à Compra no momento da tentativa de correção total da Saída, recusa com `409 Conflict` (`REEMBOLSO_ATIVO_EXISTENTE`), exigindo o cancelamento prévio dos Reembolsos indevidos antes de cancelar a Saída original.
2. **Registro de Reembolso (`POST /api/financeiro/compras/{id}/reembolsos`):**
   - Restrito a Capitão e Gestor Financeiro; adquire lock pessimista na Compra para serializar lançamentos concorrentes.
   - Exige Compra em `REALIZADA_PAGA` com Saída de Pagamento `ATIVA`, `valorCentavos > 0`, `dataMovimentacao`, `descricao` e `categoriaId` de tipo `ENTRADA`.
   - Valida: `soma(reembolsos ATIVOS da compra) + valorCentavos <= valorSaidaAtiva`. Se exceder, responde `422 Unprocessable Content` com `limiteDisponivelCentavos` e **nada é gravado**.
   - Grava nova `Movimentacao` com `tipo = ENTRADA`, `compra_id = null`, `reembolso_da_compra_id = compra.id` e `evento_id` herdado da Compra/Revisão (respeitando `chk_movimentacao_reembolso` da `V11`), preservando a `SAIDA` original intacta.

### 4.6 Saldo, Previsão de caixa, Relatórios e Consultas transversais (`#170`, `#161`, `#171`, `#180`)

1. **Saldo efetivo e Previsão de caixa (`GET /api/financeiro/resumo` · `#170` e `#180`):**
   - Acesso estrito a `CAPITAO_ADMIN` e `GESTOR` com `gestorFinanceiro: true` (`403` para os demais).
   - **Saldo efetivo (`saldoEfetivoCentavos`):** $\sum \text{Entradas ATIVAS} - \sum \text{Saídas ATIVAS}$ (exclui todas as `CANCELADA`; já reflete Reembolsos como `ENTRADA`).
   - **Previsão de caixa (`saldoPrevistoPendenteCentavos`):** $\sum \text{Previsões PENDENTES de ENTRADA} - \sum \text{Previsões PENDENTES de SAÍDA}$ (exclui `REALIZADA` e `CANCELADA`, evitando dupla contagem entre Previsão realizada e Saída efetiva).
   - Expõe `possuiMovimentacoesAtivas` e `possuiPrevisoesPendentes` para o Dashboard (`#180` / `#185`) distinguir saldo `0` de ausência de dados (`"Sem dados no período"`).
2. **Relatório de gastos por Subsistema e período (`GET /api/financeiro/relatorios/gastos` · `#170`):**
   - Considera Saídas `ATIVA` com `dataMovimentacao` dentro do período `[inicio, fim]` (opcional).
   - Para cada Compra paga, calcula `valorBrutoCentavos` (valor da Saída `ATIVA`), `valorReembolsadoCentavos` (soma dos Reembolsos `ATIVA` vinculados à Compra) e `valorLiquidoCentavos = valorBrutoCentavos - valorReembolsadoCentavos`.
   - **Deduplicação de Compra compartilhada:** quando uma Compra paga possui $N \ge 2$ Subsistemas na `revisao_aprovada`, seu `valorLiquidoCentavos` aparece **integralmente** em cada um dos $N$ Subsistemas (`porSubsistema[*].totalCentavos`, marcado com `contemCompartilhadas: true`), mas é somado **uma única vez** em `totalComprasEquipeCentavos` e em `totalEquipeCentavos`. Gastos de `escopo == GERAL` e Saídas avulsas sem Compra aparecem em `gastosGeraisCentavos` e entram em `totalEquipeCentavos`.
3. **Consulta financeira por Evento (`GET /api/financeiro/eventos/{eventoId}/registros` · `#161`):**
   - Restrita a Capitão e Gestor Financeiro (`403` para os demais; `404` se `eventoId` não existir).
   - Filtra pelo `eventoId`: Solicitações/Compras pela `revisaoAtual` (ou `revisao_aprovada`) vinculada ao Evento, Movimentações `ATIVA` (e histórico se solicitado) com `evento_id == eventoId`, e Previsões `PENDENTE` (ou todas por filtro) com `evento_id == eventoId`.
   - Toda Compra paga ou Previsão vinculada nascida de uma Solicitação com `eventoId` herda automaticamente esse `eventoId` na Saída e na Previsão vinculada.
4. **Vínculo de Documentos à Compra (`#171` — dependente de `#80` e `#163` do Módulo 05):**
   - Os endpoints `/api/financeiro/compras/{id}/documentos` permitem associar Comprovantes e Notas Fiscais já cadastrados em Documentação (`documentos_compras`), inclusive após o Pagamento, sem tornar o vínculo obrigatório para pagar.
   - O vínculo **não** amplia permissões sobre o arquivo no Drive: leitura de metadados e download respeitam estritamente a classificação/ACL de Documentação.

### 4.7 Categorias financeiras e Fornecedores

Como as migrações `V1` a `V11` entregam as tabelas `categorias_financeiras` e `fornecedores` sem dados semeados por padrão:
- **Categorias (`categorias_financeiras`):** gerenciadas exclusivamente por Capitão e Gestor Financeiro (`POST/PUT /api/financeiro/categorias`); unicidade em `(tipo, nome)` protegida pelo índice da `V4`.
- **Fornecedores (`fornecedores`):** Capitão e Gestor Financeiro gerenciam o cadastro completo (`documentoFiscal`, `contato`, `siteUrl`, `observacoes`, `ativo`). Integrantes autorizados a preparar Solicitações consultam a lista resumida de Fornecedores ativos (`id`, `nome`, `siteUrl`, `ativo` — sem `documentoFiscal`, `contato` ou `observacoes` se não tiverem acesso financeiro) e podem cadastrar novos Fornecedores básicos durante a preparação de Orçamentos.

---

## 5. Modelo de erros (`ProblemDetail` · RFC 9457)

Todas as respostas de erro seguem `TratadorDeErros` e as exceções em `com.procobajaerp.backend.shared`, com `status` e `detail` em português:

| Status HTTP | Quando usar | Campos extras no `ProblemDetail` |
|---|---|---|
| `400 Bad Request` | JSON inválido, tipo de query param inválido ou erro de `Bean Validation` (`@NotBlank`, `@NotNull`, `@Positive`, `@Size`). | `erros: { [campo]: mensagem }` |
| `401 Unauthorized` | Sessão ausente ou expirada. | — |
| `403 Forbidden` | Perfil/titular sem permissão para a operação, acesso a rota financeira por não financeiro (`GESTOR` comum, `LIDER`, `MEMBRO`, `ORIENTADOR`) ou usuário com `trocaDeSenhaPendente == true`. | — |
| `404 Not Found` | Solicitação, Orçamento, Compra, Movimentação, Previsão, Categoria, Fornecedor, Evento ou Subsistema inexistente, ou Solicitação fora do escopo de leitura do usuário (`LIDER`/`MEMBRO`/`ORIENTADOR`). | — |
| `409 Conflict` | Operação incompatível com o estado atual: editar Revisão já enviada, decidir fora de `AGUARDANDO_APROVACAO`, mesmo titular reenviar a exata mesma `(decisao, orcamentoId)` já vigente na Revisão, tentar pagar Compra suspensa por reabertura (`compra.revisaoAprovada != revisaoAtual`), Pagamento duplicado (`ux_movimentacoes_pagamento_ativo_por_compra`), correção de Compra com Reembolso ativo, cancelar registro já cancelado ou realizar Previsão não `PENDENTE`. | Opcionalmente `codigo`, `statusAtual` |
| `422 Unprocessable Content` | Regra de negócio ou validação semântica: `moeda != "BRL"`, valor em `*Centavos` inválido, envio sem `>= 3` Fornecedores distintos ou cobertura incompleta de itens/quantidades, aumento de valor com frete ou troca de Fornecedor no Pagamento (`EXIGE_NOVA_REVISAO`), desconto sem `observacao`, Reembolso excedendo o pago (`REEMBOLSO_EXCEDE_VALOR_PAGO`, `limiteDisponivelCentavos`), Categoria incompatível com `tipo` ou Categoria/Fornecedor/Subsistema inativo. | `codigo`, `erros`, e conforme o caso `fornecedoresValidos`, `minimoFornecedores`, `itensSemCoberturaCompleta`, `orcamentosIncompletos`, `valorAprovadoCentavos`, `valorEfetivoPagoCentavos`, `totalJaReembolsadoCentavos`, `limiteDisponivelCentavos` |

---

## 6. Catálogo de endpoints

### 6.1 Opções auxiliares, Categorias e Fornecedores

#### `GET /api/financeiro/opcoes`
Retorna as capacidades do usuário autenticado e os catálogos permitidos ao seu Perfil para preencher formulários e filtros.
- **Resposta `200 OK`:** `{ capacidades: CapacidadesModuloFinanceiro, subsistemasCriacao: SubsistemaFinanceiroResumo[], subsistemasFiltro: SubsistemaFinanceiroResumo[], categoriasEntrada: CategoriaFinanceiraResumo[], categoriasSaida: CategoriaFinanceiraResumo[], fornecedoresAtivos: FornecedorResumo[], gestorFinanceiroAtual: Resumo | null, gestorFinanceiroAusente: boolean }`
  - *Regras de visibilidade e sigilo:* `categoriasEntrada` e `categoriasSaida` vêm preenchidas apenas quando `capacidades.podeOperarFinanceiro == true` (`[]` nos demais casos). Em conformidade com a [ADR 0002](../../adr/0002-gestor-financeiro-derivado-do-subsistema.md), há no máximo `1` titular em `gestorFinanceiroAtual`, exposto **apenas** quando `Visibilidade.podeVer` autoriza o ator a ver esse Usuário (`CAPITAO_ADMIN`, `GESTOR`, `ORIENTADOR` ou mesmo Subsistema) — retornando `null` caso contrário, nunca vazando o nome/ID para perfis sem visibilidade. Já `gestorFinanceiroAusente` é preenchido apenas para `CAPITAO_ADMIN`, `GESTOR` ou solicitante/aprovador com `valoresAutorizados` (false para os demais).

#### `GET /api/financeiro/categorias` · `POST /api/financeiro/categorias` · `PUT /api/financeiro/categorias/{id}`
- **Autorização:** exclusivo de Capitão e Gestor Financeiro (`403` para os demais).
- **Campos:** `{ nome: string, tipo: TipoMovimentacao, descricao?: string | null, ativo?: boolean }` (`tipo` é imutável no `PUT` após existir vínculo).

#### `GET /api/financeiro/fornecedores` · `POST /api/financeiro/fornecedores` · `PUT /api/financeiro/fornecedores/{id}`
- **Autorização:** `GET` disponível para quem pode solicitar ou operar financeiro (`documentoFiscal`, `contato` e `observacoes` são suprimidos como `null` para perfis não financeiros); `POST` para solicitantes não financeiros aceita `{ nome: string, siteUrl?: string | null }` (ignorando/recusando campos sensíveis) e para Capitão/Gestor Financeiro aceita todos os campos; `PUT` (edição/desativação) restrito a Capitão e Gestor Financeiro.
- **Campos:** `{ nome: string, documentoFiscal?: string | null, contato?: string | null, siteUrl?: string | null, observacoes?: string | null, ativo?: boolean }`.

---

### 6.2 Solicitações, Revisões e Orçamentos (`#71`)

#### `GET /api/financeiro/solicitacoes`
Lista Solicitações no escopo de leitura do usuário autenticado (o escopo de leitura do Perfil é aplicado no servidor antes de qualquer filtro da query string).
- **Query params opcionais:** `status` (`StatusCompra`), `escopo` (`EscopoCompra`), `subsistemaId`, `solicitanteId`, `apenasMinhas` (`boolean`), `eventoId`, `busca` (`titulo`/`descricao`).
- **Ordenação padrão:** prioridade operacional (`AGUARDANDO_APROVACAO`, `REPROVADA`, `PLANEJADA`, `APROVADA`, `REALIZADA_PAGA`, `CANCELADA`), depois `atualizadaEm` / `criadaEm` decrescente.
- **Resposta `200 OK`:** `SolicitacaoResumo[]` (cada item traz `valoresAutorizados` e `capacidades`).

#### `GET /api/financeiro/solicitacoes/{id}`
Retorna o detalhe completo da Solicitação, Revisão atual, itens, Orçamentos, decisões da Revisão atual, eventual Compra vinculada e `capacidades`, com supressão automática quando `valoresAutorizados == false`.
- **Erros:** `404` se inexistente ou fora do escopo de leitura.

#### `GET /api/financeiro/solicitacoes/{id}/historico`
Retorna o histórico completo de transições (`historicoStatus`), todas as `revisoes` preservadas (com suas respectivas decisões e Orçamentos) e eventuais movimentações vinculadas à Compra.
- **Resposta `200 OK` (`HistoricoSolicitacaoResposta`):** `{ solicitacaoId: number, valoresAutorizados: boolean, historicoStatus: ItemHistoricoStatus[], revisoes: ItemHistoricoRevisao[] }`
  - Cada item de `revisoes` traz `{ numeroRevisao, titulo, descricao, escopo, compartilhada, subsistemas, evento, criadaEm, enviadaEm, observacoes, itens, orcamentos, decisoes }`.
  - Quando `valoresAutorizados == false`, suprime `historicoStatus[*].motivo` (`null`), `revisoes[*].observacoes` (`null`), valores/links/observações de `itens`, `orcamentos: []` e `decisoes: []`.
- **Erros:** `404` se inexistente ou fora do escopo de leitura.

#### `POST /api/financeiro/solicitacoes`
Cria uma Solicitação em `PLANEJADA` (Revisão `1`).
- **Corpo:** `{ titulo: string, descricao?: string | null, escopo: EscopoCompra, subsistemaIds?: number[], eventoId?: number | null, observacoes?: string | null, itens?: Array<{ descricao: string, quantidade: number, unidade?: string | null, linkReferencia?: string | null, valorUnitarioEstimadoCentavos?: number | null, observacoes?: string | null }> }`
- **Resposta `201 Created`:** `SolicitacaoDetalhe`.

#### `PUT /api/financeiro/solicitacoes/{id}`
Atualiza cabeçalho, Subsistemas, `eventoId` e itens da **Revisão atual** enquanto `status == PLANEJADA`.
- **Erros:** `403`, `404`, `409` (Solicitação não está `PLANEJADA` ou Revisão já foi enviada), `422`.

#### `POST /api/financeiro/solicitacoes/{id}/orcamentos` · `PUT .../orcamentos/{orcamentoId}` · `DELETE .../orcamentos/{orcamentoId}`
Cadastra, edita ou remove um Orçamento na Revisão atual (`status == PLANEJADA`).
- **Corpo (`POST`/`PUT`):** `{ fornecedorId: number, linkOrcamento: string, valorTotalCentavos: number, moeda?: "BRL", dataCotacao?: "AAAA-MM-DD" | null, observacoes?: string | null, itemIds: number[] }`
- **Regras:** `itemIds` deve conter todos os itens atuais da Revisão atual sem duplicados (ou é validado no envio caso itens sejam alterados depois); `fornecedorId` precisa existir e estar ativo.
- **Respostas:** `201 Created` no `POST`, `200 OK` no `PUT` e `200 OK` no `DELETE`, sempre retornando `SolicitacaoDetalhe` atualizada (com `orcamentos` e `requisitosEnvioPendentes`).

#### `POST /api/financeiro/solicitacoes/{id}/envio`
Valida `>= 1` item e `>= 3` Orçamentos em `"BRL"` de Fornecedores distintos cobrindo todos os itens e quantidades, trava a Revisão atual (`enviadaEm`) e muda `status` para `AGUARDANDO_APROVACAO`.
- **Corpo:** opcional `{ observacoes?: string | null }` ou vazio.
- **Resposta `200 OK`:** `SolicitacaoDetalhe`.

#### `POST /api/financeiro/solicitacoes/{id}/retirada`
Retira uma Solicitação em `AGUARDANDO_APROVACAO`, cria Revisão `revisaoAtual + 1` em `PLANEJADA` e preserva a Revisão anterior.
- **Corpo:** `{ motivo?: string | null }`.
- **Resposta `200 OK`:** `SolicitacaoDetalhe`.

#### `POST /api/financeiro/solicitacoes/{id}/nova-revisao`
Abre `revisaoAtual + 1` em `PLANEJADA` a partir de `REPROVADA` (para correção pelo Solicitante/Capitão/Gestor Financeiro) ou de `APROVADA` sem Pagamento (por Capitão/Gestor Financeiro, cancelando eventual Previsão pendente).
- **Corpo:** `{ motivo?: string | null }`.
- **Resposta `200 OK`:** `SolicitacaoDetalhe`.

#### `POST /api/financeiro/solicitacoes/{id}/cancelamento`
Cancela a Solicitação em `PLANEJADA`, `AGUARDANDO_APROVACAO` ou `REPROVADA`, exigindo `motivo` obrigatório.
- **Corpo:** `{ motivo: string }`.
- **Resposta `200 OK`:** `SolicitacaoDetalhe`.

---

### 6.3 Aprovações e Reprovações (`#99`)

#### `POST /api/financeiro/solicitacoes/{id}/decisoes`
Registra a decisão do titular vigente de `CAPITAO` ou `GESTOR_FINANCEIRO` na Revisão atual (`AGUARDANDO_APROVACAO`).
- **Autorização:** `CAPITAO_ADMIN` (como `CAPITAO`) ou `GESTOR` ativo vinculado ao Subsistema `Financeiro` (como `GESTOR_FINANCEIRO`).
- **Corpo:** `{ decisao: "APROVADA" | "REPROVADA", orcamentoId?: number | null, justificativa?: string | null }`
  - `decisao == "APROVADA"` → exige `orcamentoId` pertencente à `(id, revisaoAtual)`.
  - `decisao == "REPROVADA"` → exige `justificativa` não vazia; `orcamentoId` deve ser `null`.
- **Resposta `200 OK`:** `SolicitacaoDetalhe` (quando ambos os titulares vigentes aprovam o mesmo `orcamentoId`, `status` já retorna `APROVADA` e `compra` já vem criada).
- **Erros:** `403`, `404`, `409` (fora de `AGUARDANDO_APROVACAO`, Revisão não enviada ou mesmo titular reenviando a exata mesma `(decisao, orcamentoId)` já vigente na Revisão), `422` (`APROVADA` sem `orcamentoId` válido da Revisão atual ou `REPROVADA` sem `justificativa`).

---

### 6.4 Caixa e Previsões avulsas (`#72`)

*(Todas as rotas desta seção exigem `CAPITAO_ADMIN` ou `gestorFinanceiro: true`; demais perfis recebem `403 Forbidden`.)*

#### `GET /api/financeiro/movimentacoes` · `GET /api/financeiro/movimentacoes/{id}`
- **Query params opcionais:** `tipo` (`ENTRADA` | `SAIDA`), `situacao` (`ATIVA` | `CANCELADA`), `origem` (`AVULSA` | `PAGAMENTO_COMPRA` | `REEMBOLSO_COMPRA`), `categoriaId`, `eventoId`, `inicio` (`AAAA-MM-DD`), `fim` (`AAAA-MM-DD`).

#### `POST /api/financeiro/movimentacoes`
Registra Entrada ou Saída avulsa.
- **Corpo:** `{ tipo: TipoMovimentacao, categoriaId: number, valorCentavos: number, dataMovimentacao: "AAAA-MM-DD", descricao: string, eventoId?: number | null }`
- **Resposta `201 Created`:** `MovimentacaoResposta`.

#### `POST /api/financeiro/movimentacoes/{id}/cancelamento`
Cancela Movimentação avulsa `ATIVA` com motivo obrigatório.
- **Corpo:** `{ motivo: string }`.
- **Resposta `200 OK`:** `MovimentacaoResposta`.

#### `GET /api/financeiro/previsoes` · `GET /api/financeiro/previsoes/{id}`
- **Query params opcionais:** `tipo`, `situacao` (`PENDENTE` | `REALIZADA` | `CANCELADA`), `categoriaId`, `eventoId`, `somenteVinculadasACompra` (`boolean`), `inicio` (`AAAA-MM-DD`), `fim` (`AAAA-MM-DD`).

#### `POST /api/financeiro/previsoes`
Cria Previsão avulsa (`PENDENTE`).
- **Corpo:** `{ tipo: TipoMovimentacao, categoriaId: number, valorEstimadoCentavos: number, dataPrevista: "AAAA-MM-DD", descricao: string, solicitacaoId?: number | null, eventoId?: number | null }`
- **Resposta `201 Created`:** `PrevisaoResposta`.

#### `POST /api/financeiro/previsoes/{id}/realizacao`
Efetiva uma Previsão avulsa `PENDENTE`, criando a `Movimentacao` e marcando `situacao = REALIZADA` na mesma transação.
- **Corpo:** `{ valorEfetivoCentavos: number, dataMovimentacao: "AAAA-MM-DD", descricao?: string | null }`
- **Resposta `200 OK`:** `PrevisaoResposta` (contendo `movimentacaoEfetiva`).

#### `POST /api/financeiro/previsoes/{id}/cancelamento`
Cancela Previsão avulsa `PENDENTE` com motivo obrigatório (`409` se `compraId != null`).
- **Corpo:** `{ motivo: string }`.
- **Resposta `200 OK`:** `PrevisaoResposta`.

---

### 6.5 Compras, Pagamento, Correção, Reembolsos e Documentos (`#142`, `#159`, `#171`)

*(Todas as rotas `/api/financeiro/compras/**` exigem `CAPITAO_ADMIN` ou `gestorFinanceiro: true`; demais perfis recebem `403 Forbidden`.)*

#### `GET /api/financeiro/compras` · `GET /api/financeiro/compras/{id}`
- **Query params opcionais:** `status` (`APROVADA` | `REALIZADA_PAGA` | `CANCELADA`), `subsistemaId`, `eventoId`, `somenteSemPagamento` (`boolean`), `inicio` (`AAAA-MM-DD`), `fim` (`AAAA-MM-DD`).

#### `PUT /api/financeiro/compras/{id}/previsao-pagamento`
Define ou atualiza a data prevista de pagamento e gera/atualiza a `Previsao` vinculada `PENDENTE` (ambos `dataPrevistaPagamento` e `categoriaId` de tipo `SAIDA` ativa são obrigatórios; rejeita com `409` se a Compra estiver paga, cancelada ou suspensa por reabertura de Revisão).
- **Corpo:** `{ dataPrevistaPagamento: "AAAA-MM-DD", categoriaId: number, observacoes?: string | null }`
- **Resposta `200 OK`:** `CompraDetalhe`.

#### `POST /api/financeiro/compras/{id}/cancelamento`
Cancela Compra em `APROVADA` (sem Pagamento) e cancela a Previsão vinculada `PENDENTE` na mesma transação.
- **Corpo:** `{ motivo: string }`
- **Resposta `200 OK`:** `CompraDetalhe`.

#### `POST /api/financeiro/compras/{id}/pagamento`
Registra Pagamento integral de Compra `APROVADA`, criando a única Saída `ATIVA` e realizando a Previsão vinculada quando existir.
- **Corpo:** `{ dataPagamento: "AAAA-MM-DD", valorEfetivoCentavos: number, referenciaPagamento: string, categoriaId: number, fornecedorId?: number | null, observacao?: string | null }`
- **Resposta `200 OK`:** `CompraDetalhe` (contendo `pagamentoAtivo` e `previsaoVinculada` atualizada).

#### `POST /api/financeiro/compras/{id}/pagamento/cancelamento`
Cancela Saída indevida da Compra, devolve Compra/Solicitação para `APROVADA` e reabre eventual Previsão vinculada para `PENDENTE`.
- **Corpo:** `{ motivo: string }`
- **Resposta `200 OK`:** `CompraDetalhe`.

#### `POST /api/financeiro/compras/{id}/reembolsos`
Registra Reembolso (`ENTRADA` com `reembolsoDaCompraId = id`), preservando a Saída original e validando o limite pago.
- **Corpo:** `{ dataMovimentacao: "AAAA-MM-DD", valorCentavos: number, categoriaId: number, descricao: string }`
- **Resposta `201 Created`:** `CompraDetalhe`.

#### Vínculo de Documentos à Compra (`#171`, reservado para integração com Módulo 05)
- `GET /api/financeiro/compras/{id}/documentos` — lista metadados dos vínculos de `documentos_compras`, filtrando ou mascarando conforme a permissão do usuário em Documentação (`#80`/`#163`).
- `POST /api/financeiro/compras/{id}/documentos` — `{ documentoId: number, tipo: TipoDocumentoCompra, observacoes?: string | null }` (valida existência e autorização no Módulo 05; nunca amplia ACL).
- `DELETE /api/financeiro/compras/{id}/documentos/{documentoId}` — remove apenas o vínculo em `documentos_compras` (sem excluir o Documento na biblioteca).

---

### 6.6 Saldo, Previsão de caixa, Relatório de gastos e Consulta por Evento (`#170`, `#161`, `#180`)

#### `GET /api/financeiro/resumo`
Retorna saldo efetivo, Previsão de caixa e resumo financeiro para a tela do módulo e o cartão do Dashboard (`#180` / `#185`).
- **Autorização:** `CAPITAO_ADMIN` ou `gestorFinanceiro: true` (`403` para os demais).
- **Resposta `200 OK`:** `ResumoCaixaResposta` (`saldoEfetivoCentavos`, `totalEntradasAtivasCentavos`, `totalSaidasAtivasCentavos`, `saldoPrevistoPendenteCentavos`, `entradasPrevistasPendentesCentavos`, `saidasPrevistasPendentesCentavos`, `saldoProjetadoCentavos`, `possuiMovimentacoesAtivas`, `possuiPrevisoesPendentes`, `comprasAguardandoAprovacao`, `comprasAprovadasAguardandoPagamento`, `gestorFinanceiroAusente`, `calculadoEm`).

#### `GET /api/financeiro/relatorios/gastos`
Retorna o relatório de gastos por Subsistema, gastos gerais e total consolidado sem dupla contagem de Compras compartilhadas.
- **Autorização:** `CAPITAO_ADMIN` ou `gestorFinanceiro: true` (`403` para os demais).
- **Query params opcionais:** `inicio` (`AAAA-MM-DD`), `fim` (`AAAA-MM-DD`), `subsistemaId` (`number`), `eventoId` (`number`).
- **Resposta `200 OK`:** `RelatorioGastosResposta`.

#### `GET /api/financeiro/eventos/{eventoId}/registros`
Retorna Solicitações/Compras, Movimentações e Previsões vinculadas ao `eventoId`, com totais consolidados.
- **Autorização:** `CAPITAO_ADMIN` ou `gestorFinanceiro: true` (`403` para os demais).
- **Erros:** `403` (sem acesso financeiro), `404` (`eventoId` inexistente).
- **Resposta `200 OK`:** `RegistrosFinanceirosEventoResposta` (retorna listas vazias e `possuiRegistros: false` quando o Evento existe e ainda não tem vínculos financeiros).

---

## 7. Rastreabilidade entre endpoints e issues

| Issue | Escopo coberto neste contrato |
|---|---|
| **`#59` (`[M03-01]`)** | Contrato completo, representação exata em centavos (`BRL`), confidencialidade RF32, capacidades, erros e exemplos JSON abaixo |
| **`#71` (`[M03-02]`)** | `/api/financeiro/opcoes`, `/api/financeiro/fornecedores`, CRUD de Solicitações, Revisões imutáveis, Orçamentos com 3 Fornecedores e cobertura de itens, envio, retirada, nova Revisão e cancelamento |
| **`#99` (`[M03-03]`)** | `POST /api/financeiro/solicitacoes/{id}/decisoes` (aprovação conjunta, divergência, reprovação justificada, ausência e troca de titular) |
| **`#72` (`[M03-04]`)** | `/api/financeiro/categorias`, `/api/financeiro/movimentacoes/**` e `/api/financeiro/previsoes/**` (caixa e Previsões avulsas) |
| **`#142` (`[M03-05]`)** | `/api/financeiro/compras/**`, previsão vinculada, cancelamento antes do Pagamento, comparação com Orçamento aprovado (frete, desconto, retorno à Revisão) e Pagamento atômico |
| **`#159` (`[M03-06]`)** | `POST /api/financeiro/compras/{id}/pagamento/cancelamento` e `POST /api/financeiro/compras/{id}/reembolsos` |
| **`#170` (`[M03-07]`)** | `GET /api/financeiro/resumo` e `GET /api/financeiro/relatorios/gastos` (saldo vs. Previsão, deduplicação de Compras compartilhadas) |
| **`#161` (`[M03-17]`)** | `GET /api/financeiro/eventos/{eventoId}/registros` e propagação de `eventoId` nas operações financeiras |
| **`#171` (`[M03-15]`)** | `/api/financeiro/compras/{id}/documentos` (após `#142` e `#80`/`#163` do Módulo 05) |
| **`#73`, `#100`, `#101`, `#143`, `#160`, `#144`, `#177`, `#183`** | Mesmos contratos consumidos pelos adaptadores mock e pela integração real do frontend |
| **`#180`, `#185` (`M08`) · `#184` (`M06`)** | `GET /api/financeiro/resumo` no cartão de saldo/Previsão do Dashboard e `GET /api/financeiro/eventos/{eventoId}/registros` a partir da tela do Evento |

---

## 8. Exemplos completos para mocks e testes da API

### 8.1 Detalhe de Solicitação **com valores autorizados**, Orçamentos divergentes e troca de titular (`GET /api/financeiro/solicitacoes/42`)

Cenário: Solicitação `#42` na Revisão `1` (`AGUARDANDO_APROVACAO`). O Capitão anterior (`id: 1`) havia aprovado o Orçamento `303`, mas houve sucessão para o novo Capitão (`id: 9`); o registro antigo (`501`) é conservado com `vigente: false` e `substituidaPorTrocaTitular: true`, e o novo titular (`502`) aprovou o Orçamento `301`. Enquanto isso, a Gestora Financeira vigente (`id: 4`, registro `503`) aprovou o Orçamento `302` (`divergenciaOrcamento: true`, com `pendenteCapitao: false` e `pendenteFinanceiro: false`). Como a consulta é feita pela Gestora Financeira (ou pelo Solicitante antes do fechamento), `valoresAutorizados == true`:

```json
{
  "id": 42,
  "titulo": "Jogo de pastilhas e discos de freio dianteiros",
  "descricao": "Peças de reposição para testes de frenagem da etapa regional.",
  "escopo": "SUBSISTEMAS",
  "compartilhada": false,
  "subsistemas": [
    { "id": 3, "nome": "Freios", "ativo": true }
  ],
  "evento": {
    "id": 7,
    "nome": "Baja Sul 2026",
    "tipo": "COMPETICAO",
    "inicioEm": "2026-12-18T08:00:00Z"
  },
  "status": "AGUARDANDO_APROVACAO",
  "revisaoAtual": 1,
  "solicitante": { "id": 18, "nome": "Ana Cecília" },
  "criadaEm": "2026-12-01T14:00:00Z",
  "enviadaEm": "2026-12-01T16:20:00Z",
  "atualizadaEm": "2026-12-01T18:10:00Z",
  "valoresAutorizados": true,
  "observacoes": "Prazo do fornecedor vence em 5 dias úteis.",
  "itens": [
    {
      "id": 201,
      "descricao": "Disco de freio flutuante 220mm",
      "quantidade": 2.000,
      "unidade": "un",
      "linkReferencia": "https://fornecedor-a.exemplo.br/disco-220",
      "valorUnitarioEstimadoCentavos": 24500,
      "observacoes": "Aço inox espessura 4mm"
    },
    {
      "id": 202,
      "descricao": "Pastilha sinterizada alta temperatura",
      "quantidade": 2.000,
      "unidade": "par",
      "linkReferencia": "https://fornecedor-a.exemplo.br/pastilha",
      "valorUnitarioEstimadoCentavos": 11000,
      "observacoes": null
    }
  ],
  "orcamentos": [
    {
      "id": 301,
      "fornecedor": { "id": 11, "nome": "MetalFreios Sul", "ativo": true },
      "linkOrcamento": "https://fornecedor-a.exemplo.br/cotacao-901",
      "valorTotalCentavos": 74900,
      "moeda": "BRL",
      "dataCotacao": "2026-12-01",
      "observacoes": "Frete sedex R$ 39,00 incluso no total.",
      "itemIds": [201, 202],
      "cobreTodosItens": true
    },
    {
      "id": 302,
      "fornecedor": { "id": 12, "nome": "ProRace Componentes", "ativo": true },
      "linkOrcamento": "https://fornecedor-b.exemplo.br/orc-44",
      "valorTotalCentavos": 71500,
      "moeda": "BRL",
      "dataCotacao": "2026-12-01",
      "observacoes": "Frete PAC incluso no total.",
      "itemIds": [201, 202],
      "cobreTodosItens": true
    },
    {
      "id": 303,
      "fornecedor": { "id": 13, "nome": "AutoUsinagem Paraná", "ativo": true },
      "linkOrcamento": "https://fornecedor-c.exemplo.br/prop-12",
      "valorTotalCentavos": 79000,
      "moeda": "BRL",
      "dataCotacao": "2026-12-01",
      "observacoes": "Frete grátis acima de R$ 750,00.",
      "itemIds": [201, 202],
      "cobreTodosItens": true
    }
  ],
  "aprovacao": {
    "gestorFinanceiroAusente": false,
    "divergenciaOrcamento": true,
    "pendenteCapitao": false,
    "pendenteFinanceiro": false,
    "decisoes": [
      {
        "id": 501,
        "papel": "CAPITAO",
        "aprovador": { "id": 1, "nome": "Diego Corte" },
        "decisao": "APROVADA",
        "orcamentoId": 303,
        "justificativa": null,
        "decididoEm": "2026-12-01T17:00:00Z",
        "vigente": false,
        "substituidaPorTrocaTitular": true
      },
      {
        "id": 502,
        "papel": "CAPITAO",
        "aprovador": { "id": 9, "nome": "Lucas Mendes" },
        "decisao": "APROVADA",
        "orcamentoId": 301,
        "justificativa": null,
        "decididoEm": "2026-12-01T17:45:00Z",
        "vigente": true,
        "substituidaPorTrocaTitular": false
      },
      {
        "id": 503,
        "papel": "GESTOR_FINANCEIRO",
        "aprovador": { "id": 4, "nome": "Marina Souza" },
        "decisao": "APROVADA",
        "orcamentoId": 302,
        "justificativa": null,
        "decididoEm": "2026-12-01T18:10:00Z",
        "vigente": true,
        "substituidaPorTrocaTitular": false
      }
    ]
  },
  "requisitosEnvioPendentes": {
    "prontaParaEnvio": true,
    "fornecedoresValidos": 3,
    "minimoFornecedores": 3,
    "itensSemCoberturaCompleta": []
  },
  "compra": null,
  "capacidades": {
    "podeEditarPlanejamento": false,
    "podeGerenciarOrcamentos": false,
    "podeEnviarParaAprovacao": false,
    "podeRetirarDaAnalise": true,
    "podePrepararNovaRevisao": false,
    "podeAprovarOuReprovar": true,
    "podeCancelar": true,
    "podeRegistrarPagamento": false,
    "podeCorrigirPagamento": false,
    "podeRegistrarReembolso": false
  }
}
```

### 8.2 Mesma Solicitação **sem valores autorizados** (`REALIZADA_PAGA` para o Solicitante ou perfil não financeiro)

Após o Pagamento (ou para `LIDER`/`MEMBRO`/`GESTOR` comum/Orientador durante o processo), todos os valores, links, justificativas restritas e Orçamentos são suprimidos no servidor (`valoresAutorizados: false`):

```json
{
  "id": 42,
  "titulo": "Jogo de pastilhas e discos de freio dianteiros",
  "descricao": "Peças de reposição para testes de frenagem da etapa regional.",
  "escopo": "SUBSISTEMAS",
  "compartilhada": false,
  "subsistemas": [
    { "id": 3, "nome": "Freios", "ativo": true }
  ],
  "evento": {
    "id": 7,
    "nome": "Baja Sul 2026",
    "tipo": "COMPETICAO",
    "inicioEm": "2026-12-18T08:00:00Z"
  },
  "status": "REALIZADA_PAGA",
  "revisaoAtual": 1,
  "solicitante": { "id": 18, "nome": "Ana Cecília" },
  "criadaEm": "2026-12-01T14:00:00Z",
  "enviadaEm": "2026-12-01T16:20:00Z",
  "atualizadaEm": "2026-12-02T11:30:00Z",
  "valoresAutorizados": false,
  "observacoes": null,
  "itens": [
    {
      "id": 201,
      "descricao": "Disco de freio flutuante 220mm",
      "quantidade": 2.000,
      "unidade": "un",
      "linkReferencia": null,
      "valorUnitarioEstimadoCentavos": null,
      "observacoes": null
    },
    {
      "id": 202,
      "descricao": "Pastilha sinterizada alta temperatura",
      "quantidade": 2.000,
      "unidade": "par",
      "linkReferencia": null,
      "valorUnitarioEstimadoCentavos": null,
      "observacoes": null
    }
  ],
  "orcamentos": [],
  "aprovacao": {
    "gestorFinanceiroAusente": false,
    "divergenciaOrcamento": null,
    "pendenteCapitao": false,
    "pendenteFinanceiro": false,
    "decisoes": []
  },
  "requisitosEnvioPendentes": null,
  "compra": {
    "id": 19,
    "revisaoAprovada": 1,
    "realizadaEm": "2026-12-02T11:30:00Z",
    "dataPrevistaPagamento": null,
    "valorAprovadoCentavos": null,
    "valorEfetivoPagoCentavos": null,
    "referenciaPagamento": null,
    "orcamentoEscolhido": null,
    "previsaoVinculada": null,
    "reembolsos": []
  },
  "capacidades": {
    "podeEditarPlanejamento": false,
    "podeGerenciarOrcamentos": false,
    "podeEnviarParaAprovacao": false,
    "podeRetirarDaAnalise": false,
    "podePrepararNovaRevisao": false,
    "podeAprovarOuReprovar": false,
    "podeCancelar": false,
    "podeRegistrarPagamento": false,
    "podeCorrigirPagamento": false,
    "podeRegistrarReembolso": false
  }
}
```

### 8.3 Erros `422 Unprocessable Content` (envio incompleto e aumento no Pagamento)

1. Tentativa de enviar Revisão com apenas 2 Fornecedores distintos e um item descoberto (`POST /api/financeiro/solicitacoes/45/envio`):

```json
{
  "type": "about:blank",
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "A Revisão precisa de ao menos 3 Orçamentos válidos de Fornecedores distintos cobrindo todos os itens e quantidades.",
  "codigo": "REVISAO_INCOMPLETA_PARA_ENVIO",
  "fornecedoresValidos": 2,
  "minimoFornecedores": 3,
  "itensSemCoberturaCompleta": [208],
  "erros": {
    "orcamentos": "Inclua pelo menos 3 Orçamentos válidos de Fornecedores distintos."
  }
}
```

2. Tentativa de pagar acima do Orçamento aprovado por aumento de frete (`POST /api/financeiro/compras/19/pagamento`):

```json
{
  "type": "about:blank",
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "O valor efetivo com frete (R$ 740,00) excede o Orçamento aprovado (R$ 715,00). Prepare e aprove uma nova Revisão.",
  "codigo": "EXIGE_NOVA_REVISAO",
  "valorAprovadoCentavos": 71500,
  "valorInformadoCentavos": 74000,
  "erros": {
    "valorEfetivoCentavos": "Acima do valor aprovado; exige nova Revisão."
  }
}
```

### 8.4 Compra paga com Previsão realizada, Reembolso parcial e erro de excedente (`GET /api/financeiro/compras/19`)

Cenário: Compra `#19` aprovada em R$ 715,00 (`71500` centavos) com `Previsao` vinculada para `2026-12-03`. Paga com desconto de R$ 15,00 (`70000` centavos) e `observacao` registrada; depois recebeu reembolso parcial de frete de R$ 20,00 (`2000` centavos), restando `68000` de saldo reembolsável:

```json
{
  "id": 19,
  "solicitacaoId": 42,
  "titulo": "Jogo de pastilhas e discos de freio dianteiros",
  "statusSolicitacao": "REALIZADA_PAGA",
  "revisaoAprovada": 1,
  "evento": {
    "id": 7,
    "nome": "Baja Sul 2026",
    "tipo": "COMPETICAO",
    "inicioEm": "2026-12-18T08:00:00Z"
  },
  "subsistemas": [
    { "id": 3, "nome": "Freios", "ativo": true }
  ],
  "compartilhada": false,
  "orcamentoEscolhido": {
    "id": 302,
    "fornecedor": { "id": 12, "nome": "ProRace Componentes", "ativo": true },
    "linkOrcamento": "https://fornecedor-b.exemplo.br/orc-44",
    "valorTotalCentavos": 71500,
    "moeda": "BRL",
    "dataCotacao": "2026-12-01"
  },
  "dataPrevistaPagamento": "2026-12-03",
  "realizadaEm": "2026-12-02T11:30:00Z",
  "referenciaPagamento": "PIX-20261202-9914",
  "observacoes": "Desconto negociado no pagamento à vista.",
  "pagamentoAtivo": {
    "id": 801,
    "tipo": "SAIDA",
    "origem": "PAGAMENTO_COMPRA",
    "situacao": "ATIVA",
    "categoria": { "id": 4, "nome": "MATERIAIS", "tipo": "SAIDA", "ativo": true },
    "valorCentavos": 70000,
    "dataMovimentacao": "2026-12-02",
    "descricao": "Pagamento Compra #19 · ProRace Componentes",
    "registradoPor": { "id": 4, "nome": "Marina Souza" },
    "criadoEm": "2026-12-02T11:30:00Z"
  },
  "previsaoVinculada": {
    "id": 601,
    "situacao": "REALIZADA",
    "tipo": "SAIDA",
    "valorEstimadoCentavos": 71500,
    "dataPrevista": "2026-12-03",
    "movimentacaoEfetivaId": 801
  },
  "reembolsos": [
    {
      "id": 802,
      "tipo": "ENTRADA",
      "origem": "REEMBOLSO_COMPRA",
      "situacao": "ATIVA",
      "categoria": { "id": 7, "nome": "ESTORNO_REEMBOLSO", "tipo": "ENTRADA", "ativo": true },
      "valorCentavos": 2000,
      "dataMovimentacao": "2026-12-04",
      "descricao": "Devolução parcial de frete cobrado em duplicidade",
      "registradoPor": { "id": 4, "nome": "Marina Souza" },
      "criadoEm": "2026-12-04T10:15:00Z"
    }
  ],
  "totalReembolsadoCentavos": 2000,
  "saldoReembolsavelCentavos": 68000,
  "custoLiquidoCentavos": 68000,
  "capacidades": {
    "podeDefinirPrevisao": false,
    "podeCancelarCompra": false,
    "podeRegistrarPagamento": false,
    "podeCorrigirPagamento": true,
    "podeRegistrarReembolso": true
  }
}
```

Erro `422 Unprocessable Content` ao tentar registrar Reembolso acima do saldo reembolsável (`POST /api/financeiro/compras/19/reembolsos` enviando `70000` quando só restam `68000` disponíveis):

```json
{
  "type": "about:blank",
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "A soma dos Reembolsos (R$ 720,00) excede o valor efetivamente pago na Compra (R$ 700,00).",
  "codigo": "REEMBOLSO_EXCEDE_VALOR_PAGO",
  "valorEfetivoPagoCentavos": 70000,
  "totalJaReembolsadoCentavos": 2000,
  "limiteDisponivelCentavos": 68000,
  "valorInformadoCentavos": 70000,
  "erros": {
    "valorCentavos": "O limite disponível para Reembolso nesta Compra é R$ 680,00."
  }
}
```

### 8.5 Resumo de caixa (`GET /api/financeiro/resumo`) e Relatório de gastos com Compra compartilhada (`GET /api/financeiro/relatorios/gastos`)

1. `GET /api/financeiro/resumo`:

```json
{
  "saldoEfetivoCentavos": 382000,
  "totalEntradasAtivasCentavos": 450000,
  "totalSaidasAtivasCentavos": 68000,
  "saldoPrevistoPendenteCentavos": -150000,
  "entradasPrevistasPendentesCentavos": 100000,
  "saidasPrevistasPendentesCentavos": 250000,
  "saldoProjetadoCentavos": 232000,
  "possuiMovimentacoesAtivas": true,
  "possuiPrevisoesPendentes": true,
  "comprasAguardandoAprovacao": 1,
  "comprasAprovadasAguardandoPagamento": 2,
  "gestorFinanceiroAusente": false,
  "calculadoEm": "2026-12-04T15:00:00Z"
}
```

2. `GET /api/financeiro/relatorios/gastos`: uma Compra compartilhada entre `Chassi` e `Suspensão` de `50000` centavos aparece integralmente nos dois Subsistemas e apenas uma vez no total da equipe (`50000 + 20000` de gasto avulso geral = `70000`):

```json
{
  "inicio": "2026-12-01",
  "fim": "2026-12-31",
  "totalEquipeCentavos": 70000,
  "gastosGeraisCentavos": 20000,
  "totalComprasEquipeCentavos": 50000,
  "possuiDados": true,
  "porSubsistema": [
    {
      "subsistema": { "id": 1, "nome": "Chassi", "ativo": true },
      "totalCentavos": 50000,
      "quantidadeCompras": 1,
      "contemCompartilhadas": true
    },
    {
      "subsistema": { "id": 2, "nome": "Suspensão", "ativo": true },
      "totalCentavos": 50000,
      "quantidadeCompras": 1,
      "contemCompartilhadas": true
    }
  ],
  "itens": [
    {
      "movimentacaoId": 810,
      "origem": "PAGAMENTO_COMPRA",
      "compraId": 24,
      "solicitacaoId": 51,
      "titulo": "Tubos SAE 1020 para gaiola e braços",
      "compartilhada": true,
      "escopo": "SUBSISTEMAS",
      "subsistemas": [
        { "id": 1, "nome": "Chassi", "ativo": true },
        { "id": 2, "nome": "Suspensão", "ativo": true }
      ],
      "valorBrutoCentavos": 50000,
      "valorReembolsadoCentavos": 0,
      "valorLiquidoCentavos": 50000,
      "dataMovimentacao": "2026-12-03"
    },
    {
      "movimentacaoId": 811,
      "origem": "AVULSA",
      "compraId": null,
      "solicitacaoId": null,
      "titulo": "Taxa bancária e frete administrativo",
      "compartilhada": false,
      "escopo": "GERAL",
      "subsistemas": [],
      "valorBrutoCentavos": 20000,
      "valorReembolsadoCentavos": 0,
      "valorLiquidoCentavos": 20000,
      "dataMovimentacao": "2026-12-03"
    }
  ]
}
```

### 8.6 Consulta financeira por Evento (`GET /api/financeiro/eventos/7/registros`)

1. Exemplo com registros financeiros vinculados ao Evento `7`:

```json
{
  "evento": {
    "id": 7,
    "nome": "Baja Sul 2026",
    "tipo": "COMPETICAO",
    "inicioEm": "2026-12-18T08:00:00Z"
  },
  "possuiRegistros": true,
  "totais": {
    "entradasAtivasCentavos": 2000,
    "saidasAtivasCentavos": 70000,
    "entradasPrevistasPendentesCentavos": 0,
    "saidasPrevistasPendentesCentavos": 120000
  },
  "solicitacoes": [
    {
      "id": 42,
      "titulo": "Jogo de pastilhas e discos de freio dianteiros",
      "status": "REALIZADA_PAGA",
      "escopo": "SUBSISTEMAS",
      "subsistemas": [
        { "id": 3, "nome": "Freios", "ativo": true }
      ]
    },
    {
      "id": 48,
      "titulo": "Taxa de inscrição da competição",
      "status": "APROVADA",
      "escopo": "GERAL",
      "subsistemas": []
    }
  ],
  "compras": [
    {
      "id": 19,
      "solicitacaoId": 42,
      "titulo": "Jogo de pastilhas e discos de freio dianteiros",
      "valorAprovadoCentavos": 71500,
      "valorEfetivoPagoCentavos": 70000,
      "realizadaEm": "2026-12-02T11:30:00Z"
    },
    {
      "id": 22,
      "solicitacaoId": 48,
      "titulo": "Taxa de inscrição da competição",
      "valorAprovadoCentavos": 120000,
      "valorEfetivoPagoCentavos": null,
      "realizadaEm": null
    }
  ],
  "movimentacoes": [
    {
      "id": 801,
      "tipo": "SAIDA",
      "origem": "PAGAMENTO_COMPRA",
      "situacao": "ATIVA",
      "valorCentavos": 70000,
      "dataMovimentacao": "2026-12-02",
      "descricao": "Pagamento Compra #19 · ProRace Componentes"
    },
    {
      "id": 802,
      "tipo": "ENTRADA",
      "origem": "REEMBOLSO_COMPRA",
      "situacao": "ATIVA",
      "valorCentavos": 2000,
      "dataMovimentacao": "2026-12-04",
      "descricao": "Devolução parcial de frete cobrado em duplicidade"
    }
  ],
  "previsoes": [
    {
      "id": 605,
      "tipo": "SAIDA",
      "situacao": "PENDENTE",
      "compraId": 22,
      "valorEstimadoCentavos": 120000,
      "dataPrevista": "2026-12-10",
      "descricao": "Previsão Compra #22 · Taxa de inscrição da competição"
    }
  ]
}
```

2. Exemplo em estado vazio (`GET /api/financeiro/eventos/8/registros`, quando o Evento existe mas não possui vínculos financeiros):

```json
{
  "evento": {
    "id": 8,
    "nome": "Reunião semanal de revisão",
    "tipo": "REUNIAO",
    "inicioEm": "2026-12-05T19:00:00Z"
  },
  "possuiRegistros": false,
  "totais": {
    "entradasAtivasCentavos": 0,
    "saidasAtivasCentavos": 0,
    "entradasPrevistasPendentesCentavos": 0,
    "saidasPrevistasPendentesCentavos": 0
  },
  "solicitacoes": [],
  "compras": [],
  "movimentacoes": [],
  "previsoes": []
}
```
