# Contrato da API · Governança (Módulo 07)

Contrato compartilhado entre backend e frontend para o Módulo 07 (**Governança**), referente à issue `#63` (`[M07-01]`) e às entregas dependentes (`#85`, `#125`, `#151`, `#165`, `#166`, `#174`, equivalentes de frontend e consulta pessoal do Dashboard `#176` / `#182`).

- **Referências:** [Guia do módulo](../modulos/governanca.md) · [Dashboard e Indicadores](../modulos/dashboard-e-indicadores.md) · [Guia de modelagem](../modelagem.md) · [Vocabulário do domínio](../../../CONTEXT.md) · [Arquitetura do backend](../../../backend/ARCHITECTURE.md)
- **Limite de escopo de banco:** o contrato usa integralmente o esquema vigente na `develop` (`DBML v6`, migrações Flyway `V1` a `V11`), sem criar nem alterar tabelas, colunas, índices, enums ou triggers.
- **Não bloqueio de navegação:** possuir Ciência ou Aceite pendente em Governança **nunca bloqueia** o uso das demais rotas e telas do ERP (`403` ocorre apenas quando `trocaDeSenhaPendente == true` ou por falta de permissão na operação).

---

## 1. Sessão, CSRF, fuso horário e formatos

- **Autenticação e sessão:** cookie `JSESSIONID` (`HttpOnly`) enviado com `credentials: "same-origin"` ([ADR 0001](../../adr/0001-sessao-no-servidor.md)). Sessão ausente retorna `401 Unauthorized`.
- **Proteção CSRF:** todas as requisições mutáveis (`POST`, `PUT`, `DELETE`) exigem token obtido em `GET /api/auth/csrf` no cabeçalho `X-XSRF-TOKEN`.
- **Bloqueio por Senha provisória:** qualquer rota `/api/governanca/**` retorna `403 Forbidden` com `trocaDeSenhaPendente == true` enquanto o Usuário mantiver senha provisória.
- **Datas e fuso horário explícito:**
  - Instantes (`OffsetDateTime` / `timestamptz`): ISO-8601 com offset/UTC explícito (ex.: `"2026-12-01T18:00:00Z"` ou `"2026-12-01T15:00:00-03:00"`). Recomenda-se enviar offset explícito ou UTC; o servidor normaliza e compara em instante absoluto (`America/Sao_Paulo` para exibição civil na UI).
  - Parâmetro histórico `em` em `/documentos/{id}/vigente?em=...`: `OffsetDateTime` ISO-8601 com offset explícito.

---

## 2. Domínios, estados derivados (`V4`/`V11`) e permissões

| Tipo | Valores | Origem / Derivação |
|---|---|---|
| `StatusVersaoGovernanca` | `RASCUNHO`, `PUBLICADA` | Enum `status_versao_governanca` (`versoes_governanca.status`) |
| `SituacaoVigencia` | `RASCUNHO`, `FUTURA`, `VIGENTE`, `ENCERRADA`, `CANCELADA` | Derivado no instante atual a partir de `status`, `vigenciaInicio`, `vigenciaFim` e `fimPor`:<br>• `status == RASCUNHO` → `RASCUNHO`<br>• `status == PUBLICADA` e `vigenciaFim != null` e `vigenciaFim.equals(vigenciaInicio)` → `CANCELADA`<br>• `status == PUBLICADA` e `agora < vigenciaInicio` → `FUTURA`<br>• `status == PUBLICADA` e `vigenciaFim != null && !agora.isBefore(vigenciaFim)` → `ENCERRADA`<br>• caso contrário → `VIGENTE` |
| `SituacaoAceitePessoal` | `PENDENTE`, `CIENTE_PENDENTE_ACEITE`, `ACEITO`, `DISPENSADA_HISTORICA` | Derivado do registro em `aceites_governanca` e da `SituacaoVigencia` da Versão |

### Matriz de capacidades por Perfil

- **`CAPITAO_ADMIN`:** cria Documentos e Rascunhos, edita Rascunhos, marca ou publica diretamente (inclusive Rascunho próprio sem marcação `pronta`), publica com vigência imediata ou futura, encerra vigência, cancela entrada em vigor de versão futura, consulta Rascunhos/históricos/acompanhamento da equipe e registra a própria Ciência/Aceite.
- **`GESTOR` (inclusive com `gestorFinanceiro: true`):** cria Documentos e Rascunhos, edita Rascunhos, marca como Pronto para publicação (`POST /pronta`), consulta Rascunhos, histórico de edições e acompanhamento da equipe (`/acompanhamento`), e registra a própria Ciência/Aceite. **Não publica, não encerra e não cancela vigências (`403`).**
- **`LIDER`, `MEMBRO` e `ORIENTADOR`:** consultam exclusivamente Versões `PUBLICADA` (vigentes, futuras e históricas) e o catálogo autorizado, registram a própria Ciência e o próprio Aceite e consultam seus comprovantes e pendências. **Não veem Rascunhos nem histórico de edição (`404` no acesso direto e ocultos de listagens e contagens) e recebem `403` em qualquer escrita administrativa ou acompanhamento da equipe.**

---

## 3. Regras de revisão, concorrência e vigência

1. **Invalidação automática de `pronta` (`#125`):** quando um Rascunho marcado como Pronto tem `conteudo` alterado em `PUT /api/governanca/versoes/{id}`, `prontaEm` e `prontaPor` são limpos automaticamente (`null`).
2. **Revisão desatualizada na publicação (`#151`):**
   - Cada versão expõe `revisaoHash` (hash SHA-256 determinístico do `conteudo`, `prontaEm` e último `historico_edicoes_governanca.id`).
   - Ao chamar `POST /api/governanca/versoes/{id}/publicacao`, o cliente pode enviar `revisaoEsperada`. Se o Rascunho mudou após a leitura/revisão na tela, o servidor retorna **`409 Conflict` (`codigo: "RASCUNHO_DESATUALIZADO"`)** sem publicar.
3. **Prontidão por autoria (`#151`):** se o Rascunho foi criado ou editado por `GESTOR`, a publicação exige `prontaEm != null` (`409 RASCUNHO_NAO_PRONTO`). Rascunho criado e editado exclusivamente pelo `CAPITAO_ADMIN` pode ser publicado diretamente sem marcação prévia.
4. **Vigência imediata vs futura e unicidade (`#151`, `#165`):**
   - Cada Documento admite no máximo **uma** Versão `FUTURA` publicada (`409 VERSAO_FUTURA_JA_EXISTENTE`).
   - A leitura pública é liberada imediatamente após a publicação mesmo quando `situacaoVigencia == FUTURA`.
   - Ao cancelar (`POST /cancelamento`) uma Versão `FUTURA` antes de `vigenciaInicio`, a Versão anteriormente substituída na mesma data volta a `vigenciaFim = null` (`VIGENTE`), preservando ambos os registros e Aceites no histórico.
5. **Trigger de imutabilidade (`V11`):** após `status == PUBLICADA`, o conteúdo, datas originais e número da Versão são imutáveis (`trg_governanca_publicada_imutavel`); somente `vigenciaFim`, `fimPor` e `motivoFim` podem ser gravados no encerramento/cancelamento.
6. **Ciência, Aceite, ingresso, desativação e reativação (`#166`, `#174`):**
   - Na publicação, todos os Usuários ativos naquele momento (inclusive o Capitão) recebem `aceites_governanca` (`atribuidaEm = publicadaEm`).
   - Ciência isolada preserva `cienciaEm`; Aceite posterior preserva `cienciaEm` original e grava `aceiteEm`; repetições e chamadas concorrentes mantêm um único registro por `(versaoId, usuarioId)` com as datas originais.
   - Em Versão `FUTURA`, quem estava ativo na publicação pode confirmar antecipadamente; quem entra depois só recebe a pendência quando `vigenciaInicio` é atingida (quando passa a `VIGENTE`).
   - Conta desativada sai do acompanhamento ativo atual (`/acompanhamento` lista apenas ativos em `integrantesAtivos` e preserva confirmações anteriores em `historicoContasInativas`); ao ser reativada, volta a ter exigidos apenas os Aceites faltantes das Versões `VIGENTE` (e das `FUTURA` quando entrarem em vigor).
   - Versões `ENCERRADA`, `CANCELADA` ou substituídas saem das pendências atuais (`minhas-pendencias` e `totais.pendentes`), preservando comprovantes e histórico.

---

## 4. Modelo de erros (`ProblemDetail` · RFC 9457)

| Status HTTP | Quando ocorre | Campos extras |
|---|---|---|
| `400 Bad Request` | JSON inválido, data malformada ou falha de Bean Validation (`@NotBlank`, `@NotNull`). | `erros` |
| `401 Unauthorized` | Sessão ausente ou expirada. | — |
| `403 Forbidden` | Perfil sem autorização (ex.: `GESTOR` publicando/encerrando/cancelando; não-admin criando/editando/marcando pronto/acessando `/acompanhamento`) ou `trocaDeSenhaPendente == true`. | — |
| `404 Not Found` | Documento ou Versão inexistente, ou Rascunho/documento só-rascunho acessado diretamente por `LIDER`/`MEMBRO`/`ORIENTADOR`, ou consulta `/vigente` sem Versão ativa no instante pedido. | — |
| `409 Conflict` | `RASCUNHO_JA_EXISTENTE`, `VERSAO_PUBLICADA_IMUTAVEL`, `RASCUNHO_NAO_PRONTO`, `RASCUNHO_DESATUALIZADO`, `VERSAO_JA_PUBLICADA`, `VERSAO_FUTURA_JA_EXISTENTE`, `ESTADO_INCOMPATIVEL`, `RASCUNHO_SEM_ACOMPANHAMENTO`, `VERSAO_NAO_ACEITAVEL`. | `codigo`, `statusAtual` |
| `422 Unprocessable Content` | `VIGENCIA_NO_PASSADO` (tentativa de publicar `vigenciaInicio` anterior ao instante atual). | `codigo`, `erros` |

---

## 5. Catálogo de endpoints (`/api/governanca`)

### 5.1 Opções e Biblioteca (`#85`)
- `GET /api/governanca/opcoes` → `{ capacidades: { podeCriarEditarRascunho, podeMarcarPronta, podePublicar, podeEncerrarOuCancelar, podeAcompanharEquipe }, tiposExistentes: string[] }`.
- `GET /api/governanca/documentos` — filtros opcionais: `busca` (título/tipo), `tipo`, `situacao` (`SituacaoVigencia`), `incluirRascunhos` (`boolean`, ignorado para perfis não administrativos) → lista de `DocumentoGovernancaResumo`.
- `GET /api/governanca/documentos/{id}` → `DocumentoGovernancaDetalhe` com resumo, `versaoVigenteAtual`, `versaoFuturaAtual` e `versoes` autorizadas (`RASCUNHO` oculto de lista, histórico e contagens para não-admins).
- `GET /api/governanca/documentos/{id}/vigente?em=2026-12-01T12:00:00Z` → `VersaoGovernancaDetalhe` vigente naquele instante (ou agora se `em` omitido).
- `GET /api/governanca/versoes/{id}` → `VersaoGovernancaDetalhe` (com `revisaoHash` e `historicoEdicoes` para Capitão/Gestor; `404` se `RASCUNHO` acessado por `LIDER`/`MEMBRO`/`ORIENTADOR`).

### 5.2 Rascunhos, Publicação, Encerramento e Cancelamento (`#125`, `#151`, `#165`)
- `POST /api/governanca/documentos` (`201`) — `{ titulo, tipo, descricao?, conteudo, resumoAlteracao? }` → cria Documento + v1 `RASCUNHO`.
- `POST /api/governanca/documentos/{id}/rascunhos` (`201`) — `{ conteudo?, resumoAlteracao? }` → prepara próxima Versão `RASCUNHO`.
- `PUT /api/governanca/versoes/{id}` (`200`) — `{ conteudo, resumoAlteracao }` → edita Rascunho e invalida `pronta` se `conteudo` mudou.
- `POST /api/governanca/versoes/{id}/pronta` (`200`) → marca Rascunho como Pronto para publicação.
- `POST /api/governanca/versoes/{id}/publicacao` (`200`) — `{ vigenciaInicio?, revisaoEsperada? }` (exclusivo `CAPITAO_ADMIN`).
- `POST /api/governanca/versoes/{id}/encerramento` (`200`) — `{ motivo }` (exclusivo `CAPITAO_ADMIN`).
- `POST /api/governanca/versoes/{id}/cancelamento` (`200`) — `{ motivo }` (exclusivo `CAPITAO_ADMIN`).

### 5.3 Ciência, Aceite, Pendências Pessoais e Dashboard (`#166`, `#176`, `#182`)
- `POST /api/governanca/versoes/{id}/ciencia` (`200`) → registra Ciência isolada (idempotente).
- `POST /api/governanca/versoes/{id}/aceite` (`200`) → registra Ciência (se ainda ausente) + Aceite (idempotente).
- `GET /api/governanca/versoes/{id}/comprovante` (`200`) → comprovante com `usuario`, `documentoId`, `tituloDocumento`, `tipoDocumento`, `versaoId`, `numeroVersao`, `situacaoVigencia`, `situacaoAceite`, `vigenciaInicio`, `atribuidaEm`, `cienciaEm`, `aceiteEm`.
- `GET /api/governanca/minhas-pendencias` (`200`) → contrato consumido pelo Módulo 08 (Dashboard):
  `{ totalPendentes, totalComCienciaSemAceite, itens: [{ documentoId, titulo, tipo, versaoId, numeroVersao, situacaoVigencia, vigenciaInicio, cienciaEm, aceiteEm, atribuidaEm, situacaoAceite, referenciaAbertura }] }`.
- `GET /api/governanca/meus-aceites` (`200`) → histórico pessoal completo (pendências atuais, Aceites concluídos e registros de Versões substituídas, encerradas ou canceladas).

### 5.4 Acompanhamento da equipe (`#174`)
- `GET /api/governanca/versoes/{id}/acompanhamento` (`200`) — exclusivo `CAPITAO_ADMIN` e `GESTOR` (inclui `gestorFinanceiro: true`):
  `{ versaoId, numeroVersao, tituloDocumento, situacaoVigencia, vigenciaInicio, vigenciaFim, motivoFim, totais: { elegiveisAtivos, cienciaRegistrada, aceitesConcluidos, cientesSemAceite, pendentes }, integrantesAtivos: [...], historicoContasInativas: [...] }`.

---

## 6. Exemplos JSON para mocks e testes

### 6.1 Conflito por revisão desatualizada (`POST /api/governanca/versoes/8/publicacao` → `409`)

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "O rascunho foi alterado após a revisão carregada na tela. Atualize antes de publicar.",
  "codigo": "RASCUNHO_DESATUALIZADO",
  "statusAtual": "RASCUNHO"
}
```

### 6.2 Pendências pessoais para o Dashboard (`GET /api/governanca/minhas-pendencias`)

```json
{
  "totalPendentes": 2,
  "totalComCienciaSemAceite": 1,
  "itens": [
    {
      "documentoId": 1,
      "titulo": "Estatuto da Equipe ProcoBaja",
      "tipo": "ESTATUTO",
      "versaoId": 3,
      "numeroVersao": 2,
      "situacaoVigencia": "VIGENTE",
      "vigenciaInicio": "2026-12-01T15:00:00Z",
      "cienciaEm": "2026-12-01T16:10:00Z",
      "aceiteEm": null,
      "atribuidaEm": "2026-12-01T15:00:00Z",
      "situacaoAceite": "CIENTE_PENDENTE_ACEITE",
      "referenciaAbertura": "/governanca/documentos/1?versao=3"
    },
    {
      "documentoId": 2,
      "titulo": "Manual de Segurança na Oficina",
      "tipo": "NORMA",
      "versaoId": 5,
      "numeroVersao": 1,
      "situacaoVigencia": "FUTURA",
      "vigenciaInicio": "2026-12-10T03:00:00Z",
      "cienciaEm": null,
      "aceiteEm": null,
      "atribuidaEm": "2026-12-01T18:00:00Z",
      "situacaoAceite": "PENDENTE",
      "referenciaAbertura": "/governanca/documentos/2?versao=5"
    }
  ]
}
```

### 6.3 Comprovante com Ciência sem Aceite (`GET /api/governanca/versoes/3/comprovante`)

```json
{
  "usuario": { "id": 14, "nome": "Ana Silva" },
  "documentoId": 1,
  "tituloDocumento": "Estatuto da Equipe ProcoBaja",
  "tipoDocumento": "ESTATUTO",
  "versaoId": 3,
  "numeroVersao": 2,
  "situacaoVigencia": "VIGENTE",
  "situacaoAceite": "CIENTE_PENDENTE_ACEITE",
  "vigenciaInicio": "2026-12-01T15:00:00Z",
  "atribuidaEm": "2026-12-01T15:00:00Z",
  "cienciaEm": "2026-12-01T16:10:00Z",
  "aceiteEm": null
}
```

### 6.4 Acompanhamento da equipe após cancelamento/desativação (`GET /api/governanca/versoes/5/acompanhamento`)

```json
{
  "versaoId": 5,
  "numeroVersao": 1,
  "tituloDocumento": "Manual de Segurança na Oficina",
  "situacaoVigencia": "CANCELADA",
  "vigenciaInicio": "2026-12-10T03:00:00Z",
  "vigenciaFim": "2026-12-10T03:00:00Z",
  "motivoFim": "Substituída por revisão revisada antes da entrada em vigor.",
  "totais": {
    "elegiveisAtivos": 0,
    "cienciaRegistrada": 1,
    "aceitesConcluidos": 1,
    "cientesSemAceite": 0,
    "pendentes": 0
  },
  "integrantesAtivos": [],
  "historicoContasInativas": [
    {
      "usuario": { "id": 19, "nome": "Bruno Costa" },
      "ativoNaEquipe": false,
      "situacaoAceite": "ACEITO",
      "atribuidaEm": "2026-12-01T18:00:00Z",
      "cienciaEm": "2026-12-01T18:30:00Z",
      "aceiteEm": "2026-12-01T18:30:00Z"
    }
  ]
}
```
