package com.procobajaerp.backend.governanca.controller;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.procobajaerp.backend.TesteDeIntegracao;
import com.procobajaerp.backend.equipe.domain.Perfil;

class BibliotecaGovernancaControllerTest extends TesteDeIntegracao {

    private long estatutoDocId;
    private long rascunhoDocId;
    private long rascunhoEstatutoId;
    private long versaoFuturaId;
    private OffsetDateTime inicioV1;
    private OffsetDateTime inicioV2;

    @BeforeEach
    void cenarioBase() {
        long capitao = usuario("capitao", Perfil.CAPITAO_ADMIN, null);
        long gestor = usuario("gestor", Perfil.GESTOR, null);
        gestorFinanceiro(gestor, capitao);

        long chassi = subsistemaComLider("Chassi", "liderchassi");
        usuario("membro-chassi", Perfil.MEMBRO, chassi);
        usuario("orientador", Perfil.ORIENTADOR, null);

        OffsetDateTime agora = OffsetDateTime.now(ZoneOffset.UTC);
        inicioV1 = agora.minusDays(20);
        inicioV2 = agora.minusDays(5);
        OffsetDateTime inicioFutura = agora.plusDays(7);

        // Documento 1 ("Estatuto da Equipe"): v1 (substituída/encerrada), v2 (VIGENTE), v3 (RASCUNHO)
        estatutoDocId = jdbc.queryForObject("""
                INSERT INTO documentos_governanca (titulo, tipo, descricao, criado_por_usuario_id)
                VALUES ('Estatuto da Equipe', 'ESTATUTO', 'Regras gerais da equipe', ?)
                RETURNING id""", Long.class, capitao);

        jdbc.update("""
                INSERT INTO versoes_governanca (documento_governanca_id, numero_versao, conteudo, status,
                    criada_por_usuario_id, aprovada_por_usuario_id, aprovada_em, publicada_em,
                    vigencia_inicio, vigencia_fim)
                VALUES (?, 1, 'Texto antigo v1', 'PUBLICADA'::status_versao_governanca, ?, ?, ?, ?, ?, ?)""",
                estatutoDocId, gestor, capitao, inicioV1, inicioV1, inicioV1, inicioV2);

        long v2Id = jdbc.queryForObject("""
                INSERT INTO versoes_governanca (documento_governanca_id, numero_versao, conteudo, status,
                    criada_por_usuario_id, aprovada_por_usuario_id, aprovada_em, publicada_em,
                    vigencia_inicio)
                VALUES (?, 2, 'Texto vigente v2', 'PUBLICADA'::status_versao_governanca, ?, ?, ?, ?, ?)
                RETURNING id""", Long.class, estatutoDocId, capitao, capitao, inicioV2, inicioV2, inicioV2);

        jdbc.update("""
                INSERT INTO historico_edicoes_governanca (versao_governanca_id, editado_por_usuario_id, resumo_alteracao)
                VALUES (?, ?, 'Ajuste interno do estatuto v2')""", v2Id, gestor);

        rascunhoEstatutoId = jdbc.queryForObject("""
                INSERT INTO versoes_governanca (documento_governanca_id, numero_versao, conteudo, status,
                    criada_por_usuario_id)
                VALUES (?, 3, 'Rascunho confidencial v3', 'RASCUNHO'::status_versao_governanca, ?)
                RETURNING id""", Long.class, estatutoDocId, gestor);

        // Documento 2 ("Norma Futura de Oficina"): v1 (CANCELADA), v2 (FUTURA)
        long normaDocId = jdbc.queryForObject("""
                INSERT INTO documentos_governanca (titulo, tipo, descricao, criado_por_usuario_id)
                VALUES ('Norma de Oficina', 'NORMA', 'Segurança em bancada', ?)
                RETURNING id""", Long.class, capitao);

        jdbc.update("""
                INSERT INTO versoes_governanca (documento_governanca_id, numero_versao, conteudo, status,
                    criada_por_usuario_id, aprovada_por_usuario_id, aprovada_em, publicada_em,
                    vigencia_inicio, vigencia_fim, fim_por_usuario_id, motivo_fim)
                VALUES (?, 1, 'Norma cancelada', 'PUBLICADA'::status_versao_governanca, ?, ?, ?, ?, ?, ?, ?, 'Cancelada antes de vigorar')""",
                normaDocId, gestor, capitao, agora.minusDays(2), agora.minusDays(2),
                agora.plusDays(1), agora.plusDays(1), capitao);

        versaoFuturaId = jdbc.queryForObject("""
                INSERT INTO versoes_governanca (documento_governanca_id, numero_versao, conteudo, status,
                    criada_por_usuario_id, aprovada_por_usuario_id, aprovada_em, publicada_em,
                    vigencia_inicio)
                VALUES (?, 2, 'Norma futura v2', 'PUBLICADA'::status_versao_governanca, ?, ?, ?, ?, ?)
                RETURNING id""", Long.class, normaDocId, capitao, capitao, agora.minusHours(2),
                agora.minusHours(2), inicioFutura);

        // Documento 3 apenas em RASCUNHO (invisível para perfis não administrativos)
        rascunhoDocId = jdbc.queryForObject("""
                INSERT INTO documentos_governanca (titulo, tipo, descricao, criado_por_usuario_id)
                VALUES ('Diretriz em Elaboração', 'DIRETRIZ', 'Ainda não publicada', ?)
                RETURNING id""", Long.class, gestor);
        jdbc.update("""
                INSERT INTO versoes_governanca (documento_governanca_id, numero_versao, conteudo, status,
                    criada_por_usuario_id)
                VALUES (?, 1, 'Rascunho privado inicial', 'RASCUNHO'::status_versao_governanca, ?)""",
                rascunhoDocId, gestor);
    }

    @Test
    void consultaBibliotecaVersoesVigenciaHistoricaEProtegeRascunhosPorPerfil() throws Exception {
        // Capitão e Gestor (inclusive Gestor Financeiro) enxergam os 3 Documentos, Rascunhos, histórico e contagens reais.
        for (String admin : new String[] { "capitao", "gestor" }) {
            mvc.perform(get("/api/governanca/opcoes").session(login(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.capacidades.podeCriarEditarRascunho").value(true))
                    .andExpect(jsonPath("$.capacidades.podePublicar").value("capitao".equals(admin)));

            mvc.perform(get("/api/governanca/documentos").session(login(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(3)));

            mvc.perform(get("/api/governanca/documentos/{id}", estatutoDocId).session(login(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalVersoesVisiveis").value(3))
                    .andExpect(jsonPath("$.versoes[0].numeroVersao").value(3))
                    .andExpect(jsonPath("$.versoes[1].historicoEdicoes", hasSize(1)));

            mvc.perform(get("/api/governanca/versoes/{id}", rascunhoEstatutoId).session(login(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.situacaoVigencia").value("RASCUNHO"));
        }

        // Busca por título ou tipo e consulta da Versão vigente por instante histórico.
        mvc.perform(get("/api/governanca/documentos?busca=oficina").session(login("membro-chassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].titulo").value("Norma de Oficina"))
                .andExpect(jsonPath("$[0].situacaoPrincipal").value("FUTURA"));

        mvc.perform(get("/api/governanca/documentos/{id}/vigente?em={em}",
                estatutoDocId, inicioV1.plusDays(2).toString()).session(login("liderchassi")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroVersao").value(1))
                .andExpect(jsonPath("$.conteudo").value("Texto antigo v1"));

        mvc.perform(get("/api/governanca/documentos/{id}/vigente", estatutoDocId).session(login("orientador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroVersao").value(2))
                .andExpect(jsonPath("$.conteudo").value("Texto vigente v2"));

        // Líder, Membro e Orientador: leem Versão futura publicada, NÃO veem Rascunho em lista/busca/contagem/acesso direto.
        for (String leitor : new String[] { "liderchassi", "membro-chassi", "orientador" }) {
            mvc.perform(get("/api/governanca/documentos").session(login(leitor)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            mvc.perform(get("/api/governanca/documentos?situacao=RASCUNHO").session(login(leitor)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", empty()));

            mvc.perform(get("/api/governanca/documentos/{id}", estatutoDocId).session(login(leitor)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalVersoesVisiveis").value(2))
                    .andExpect(jsonPath("$.versoes", hasSize(2)))
                    .andExpect(jsonPath("$.versoes[0].numeroVersao").value(2))
                    .andExpect(jsonPath("$.versoes[0].historicoEdicoes", empty()));

            mvc.perform(get("/api/governanca/versoes/{id}", versaoFuturaId).session(login(leitor)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.situacaoVigencia").value("FUTURA"))
                    .andExpect(jsonPath("$.conteudo").value("Norma futura v2"));

            mvc.perform(get("/api/governanca/versoes/{id}", rascunhoEstatutoId).session(login(leitor)))
                    .andExpect(status().isNotFound());

            mvc.perform(get("/api/governanca/documentos/{id}", rascunhoDocId).session(login(leitor)))
                    .andExpect(status().isNotFound());
        }

        // Gestor Financeiro mantém permissões completas de Gestor (vê rascunho em elaboração).
        mvc.perform(get("/api/governanca/documentos/{id}", rascunhoDocId).session(login("gestor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versaoVigenteAtual").value(nullValue()))
                .andExpect(jsonPath("$.versoes", hasSize(1)));
    }
}
