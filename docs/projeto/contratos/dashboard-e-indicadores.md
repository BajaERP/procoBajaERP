# Contrato dos Cartões · Dashboard e Indicadores (Módulo 08)

Contrato compartilhado entre backend e frontend para o Módulo 08 (**Dashboard e Indicadores**), referente à issue `#64` (`[M08-01]`) e às verificações independentes de cada fonte (`#175`, `#154`, `#135`, `#176`, `#180`).

- **Referências:** [Guia do módulo](../modulos/dashboard-e-indicadores.md) · [Atividades e Sprints](atividades-e-sprints.md) · [Competições e Eventos](competicoes-e-eventos.md) · [Documentação](documentacao.md)
- **Limite de escopo de banco:** usa integralmente o esquema vigente na `develop` (`DBML v6`, Flyway `V1` a `V11`), sem criar nem alterar tabelas ou migrations.
- **Princípio arquitetural:** o Dashboard **não** agrega nem duplica fórmulas no cliente ou em um serviço paralelo monolítico; cada cartão consome diretamente a consulta autorizada do módulo de origem com sessão e CSRF do ERP (`JSESSIONID`), carregando de forma independente (loading, sucesso, zero, ausência de dados ou falha isolada sem derrubar os demais cartões).

---

## 1. Sessão, fuso e independência de filtros

- **Sessão e acesso:** mesmas convenções do ERP (`JSESSIONID`, `401` sem sessão, `403` se `trocaDeSenhaPendente == true`).
- **Fuso horário:** `America/Sao_Paulo` para virada de dia, mês corrente, janela dos próximos 30 dias e comparações de Sprint.
- **Independência de períodos:**
  - Alterar `sprintId` afeta **exclusivamente** o cartão **Sprint e Atividades**.
  - Alterar `mes` (`AAAA-MM`) / `inicio`–`fim` afeta **exclusivamente** o cartão **Frequência e horas validadas**.
  - **Próximos Eventos** usa sempre os próximos 30 dias a partir de `hoje` (`[hoje, hoje + 30]`).
  - **Aceites pendentes** e **Saldo e Previsão de caixa** refletem a situação atual.

---

## 2. Mapeamento dos 5 cartões e fontes de origem

| # | Cartão | Issue fonte | Endpoints reais | Período padrão | Referência de abertura (`referenciaAbertura`) |
|---|---|---|---|---|---|
| 1 | **Sprint e Atividades** | `#175` (M02) | `GET /api/atividades/quadro` (`?sprintId=&subsistemaId=&apenasMinhas=`), `GET /api/sprints/{id}/resultado`, `GET /api/atividades?alerta=ATRASADA\|POUCO_PROGRESSO` | Sprint `EM_ANDAMENTO` atual (ou `sprint: null` se não houver) | `/atividades/{id}` ou `/sprints/{sprintId}` |
| 2 | **Frequência e horas validadas** | `#154` (M04) | `GET /api/pessoas/indicadores` (`?mes=AAAA-MM` ou `?inicio=&fim=&subsistemaId=&usuarioId=`) | Mês civil corrente em `America/Sao_Paulo` | `/pessoas/presencas` |
| 3 | **Próximos Eventos** | `#135` (M06) | `GET /api/eventos?apenasProximos=true` (`&tipo=&subsistemaId=`) | `[hoje, hoje + 30 dias]` excluindo cancelados e já encerrados | `/eventos/{id}` (`referenciaAbertura`) |
| 4 | **Aceites pendentes** | `#176` (M07) | `GET /api/governanca/minhas-pendencias` | Situação atual do Usuário autenticado | `/governanca/versoes/{versaoId}` |
| 5 | **Saldo e Previsão de caixa** | `#180` (M03) | `GET /api/financeiro/resumo` | Situação atual | `/financeiro` |

> **Issues externas relacionadas (`#64`, `#175`, `#154`, `#135`, `#176`, `#180`):** a issue `#64` acorda os contratos para os mocks (`#87`, `#130`–`#134`, `#153`) e as 5 issues de verificação garantem a entrega real de cada fonte para os respectivos passos de integração (`#181`, `#167`, `#155`, `#182`, `#185`).

---

## 3. Visibilidade e capacidades por Perfil

| Perfil | Sprint e Atividades | Frequência e horas | Próximos Eventos | Aceites pendentes | Saldo e Previsão |
|---|---|---|---|---|---|
| `CAPITAO_ADMIN` | Equipe inteira | Equipe inteira + por Subsistema + por Integrante | Todos os tipos (não cancelados) | Próprias pendências | **Autorizado (`200`)** |
| `GESTOR` (comum) | Equipe inteira | Equipe inteira + por Subsistema + por Integrante | Todos os tipos (não cancelados) | Próprias pendências | **Negado (`403`)** — cartão oculto |
| `Gestor Financeiro` | Equipe inteira | Equipe inteira + por Subsistema + por Integrante | Todos os tipos (não cancelados) | Próprias pendências | **Autorizado (`200`)** |
| `LIDER` | Próprio Subsistema e outros Subsistemas ativos / atribuídas | Próprio Subsistema (`subsistemaId` restrito ao próprio) e próprios dados | Todos os tipos (não cancelados) | Próprias pendências | **Negado (`403`)** — cartão oculto |
| `MEMBRO` | Próprio Subsistema e Atividades atribuídas | Apenas próprios dados (`usuarioId` restrito a si) | Todos os tipos (não cancelados) | Próprias pendências | **Negado (`403`)** — cartão oculto |
| `ORIENTADOR` | Apenas Subsistemas **ativos** (sem acesso a inativos) | **Somente agregados** da equipe e Subsistemas **ativos** (sem `porIntegrante` nem justificativas) | **Somente `COMPETICAO`** (`404` em outros tipos) | Próprias pendências | **Negado (`403`)** — cartão oculto |

---

## 4. Priorização do Alerta em destaque

O frontend calcula o candidato único de destaque localmente a partir dos payloads já carregados dos módulos autorizados, **somente quando o usuário possuir capacidade de agir sobre o item**; sem candidato acionável, o destaque fica **oculto**:

1. **Prioridade 1 — Atividade atrasada (`ATIVIDADE_ATRASADA`):**
   - Origem: `GET /api/atividades/quadro` ou `GET /api/atividades?alerta=ATRASADA`.
   - Elegível se `alertas.atrasada == true` **e** (`capacidades.podeAlterarAndamento == true || capacidades.podeEditarPlanejamento == true`).
   - Desempate: menor `prazo` (mais atrasada primeiro), depois maior `prioridade` (`URGENTE > ALTA > MEDIA > BAIXA`), depois menor `id`.
2. **Prioridade 2 — Pouco progresso na Sprint (`POUCO_PROGRESSO`):**
   - Origem: `GET /api/atividades/quadro` ou `GET /api/atividades?alerta=POUCO_PROGRESSO`.
   - Elegível se `alertas.poucoProgresso == true` **e** (`capacidades.podeAlterarAndamento == true || capacidades.podeEditarPlanejamento == true`).
   - Desempate: menor `prazo`, depois maior `prioridade`, depois menor `id`.
3. **Prioridade 3 — Aceite pendente (`ACEITE_PENDENTE`):**
   - Origem: `GET /api/governanca/minhas-pendencias`.
   - Elegível qualquer item retornado (todo usuário autenticado tem capacidade de registrar Ciência e Aceite sobre suas próprias pendências).
   - Desempate: `VIGENTE` antes de `FUTURA`, menor `vigenciaInicio`, menor `versaoId`.

---

## 5. Estados de cada cartão e exemplos JSON para mocks

### 5.1 Cartão 1 — Sprint e Atividades (`GET /api/atividades/quadro`)
- **Sem Sprint em andamento (`sprint == null`):** exibe `"Nenhuma Sprint em andamento"` com atalho para selecionar uma Sprint encerrada em `sprintsSelecionaveis`.
- **Com Sprint e `total > 0`, porém `atrasadas == 0`:** exibe `0` explícito.

```json
{
  "sprint": null,
  "sprintsSelecionaveis": [
    { "id": 12, "nome": "Sprint 2026.10", "inicio": "2026-10-01", "fim": "2026-10-15", "situacao": "ENCERRADA" }
  ],
  "capacidades": { "podeCriarAtividade": true, "podeCriarAtividadeCompartilhada": true, "podeGerenciarSprints": true },
  "resumo": { "total": 0, "naoIniciadas": 0, "emAndamento": 0, "pausadas": 0, "concluidas": 0, "poucoProgresso": 0, "atrasadas": 0, "transferidas": 0, "semResponsavelAtivo": 0, "concluidasNoEncerramento": 0, "naoConcluidasNoEncerramento": 0, "retiradas": 0 },
  "colunas": { "naoIniciada": [], "emAndamento": [], "pausada": [], "concluida": [] }
}
```

### 5.2 Cartão 2 — Frequência e horas validadas (`GET /api/pessoas/indicadores?mes=2026-10`)
- **Zero com população elegível:** `possuiDadosElegiveis: true`, `frequenciaPercentual: 0.00`, `totalMinutosValidados: 0`.
- **Sem população elegível (`JUSTIFICADA` apenas ou sem registros):** `possuiDadosElegiveis: false`, `frequenciaPercentual: null`, `mensagemFrequencia: "Sem dados para calcular"`.

```json
{
  "inicio": "2026-10-01",
  "fim": "2026-10-31",
  "resumoEquipe": {
    "totalRegistrosValidados": 2,
    "presentesValidadas": 0,
    "ausentesValidadas": 0,
    "justificadasValidadas": 2,
    "elegiveisFrequencia": 0,
    "possuiDadosElegiveis": false,
    "frequenciaPercentual": null,
    "mensagemFrequencia": "Sem dados para calcular",
    "totalMinutosValidados": 0,
    "presentesSemHorarioValidadas": 0
  },
  "porSubsistema": [],
  "porIntegrante": []
}
```

### 5.3 Cartão 3 — Próximos Eventos (`GET /api/eventos?apenasProximos=true`)
- **Ausência de dados nos próximos 30 dias:** `{ "capacidadesModulo": ..., "itens": [] }` → interface exibe `"Sem dados no período"`.
- **Sucesso:** cada item inclui `referenciaAbertura` (ex.: `"/eventos/15"`).

### 5.4 Cartão 4 — Aceites pendentes (`GET /api/governanca/minhas-pendencias`)
- **Zero pendências:** `{ "totalPendentes": 0, "totalComCienciaSemAceite": 0, "itens": [] }`.
- **Pendência com Ciência registrada e Vigência futura:** item retornado com `referenciaAbertura: "/governanca/versoes/8"`, `cienciaEm != null`, `aceiteEm == null`.

### 5.5 Cartão 5 — Saldo e Previsão (`GET /api/financeiro/resumo`)
- **Sem dados:** `possuiMovimentacoesAtivas: false`, `possuiPrevisoesPendentes: false`, saldos `0` → interface exibe `"Sem dados no período"`.
- **Zero com dados:** `possuiMovimentacoesAtivas: true`, `saldoEfetivoCentavos: 0` → interface exibe `R$ 0,00`.
- **Falha técnica de uma fonte (HTTP `5xx` ou rede):** apenas o cartão afetado exibe `"Indisponível no momento"` com botão de nova tentativa; os demais cartões seguem operacionais.
