package com.fiap.execution.adapters.in.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fiap.execution.application.dto.MensagemSaga;
import com.fiap.execution.application.ports.in.ProcessarComandoExecucaoUseCase;
import com.fiap.execution.support.EventosEmMemoria;
import com.fiap.execution.support.LocalStackTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static com.fiap.execution.application.dto.TiposMensagem.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fluxo do execution de ponta a ponta no serviço, com DynamoDB real (LocalStack). */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("execution-service: fluxo com DynamoDB real")
class FluxoExecucaoTest extends LocalStackTestBase {

    private static final AtomicLong SEQ = new AtomicLong(System.nanoTime() % 1_000_000L);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private ProcessarComandoExecucaoUseCase comandos;
    @Autowired private EventosEmMemoria eventos;

    private final UUID sagaId = UUID.randomUUID();
    private long osId;

    @BeforeEach
    void setUp() {
        osId = SEQ.incrementAndGet();
        eventos.limpar();
    }

    private static JwtRequestPostProcessor papel(String role) {
        return jwt().jwt(j -> j.subject(role.toLowerCase() + "@oficina.com").claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private JsonNode chamar(MockHttpServletRequestBuilder req, String role, int esperado) throws Exception {
        String corpo = mvc.perform(req.with(papel(role))).andExpect(status().is(esperado))
                .andReturn().getResponse().getContentAsString();
        return corpo.isBlank() ? null : mapper.readTree(corpo);
    }

    private JsonNode json(MockHttpServletRequestBuilder req, Object body, String role, int esperado) throws Exception {
        return chamar(req.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)), role, esperado);
    }

    private String criarServico(String nome, double preco) throws Exception {
        return json(post("/api/v1/catalogo/servicos"), Map.of("nome", nome, "precoMaoDeObra", preco), "ADMIN", 201)
                .get("id").asText();
    }

    private String criarPeca(String nome, double preco, int estoque) throws Exception {
        return json(post("/api/v1/catalogo/pecas"), Map.of("nome", nome, "precoVenda", preco,
                "quantidadeEstoque", estoque, "quantidadeMinima", 1), "ADMIN", 201).get("id").asText();
    }

    private int estoque(String pecaId) throws Exception {
        return chamar(get("/api/v1/catalogo/pecas/{id}", pecaId), "FUNCIONARIO", 200).get("quantidadeEstoque").asInt();
    }

    private void comando(String tipo, Map<String, Object> dados) {
        comandos.processar(new MensagemSaga(UUID.randomUUID().toString(), tipo, sagaId, osId, "corr", Instant.now(), dados));
    }

    private List<String> tipos() {
        return eventos.daOs(osId).stream().map(MensagemSaga::tipo).toList();
    }

    private Map<String, Object> item(String tipo, String id, int qtd) {
        return Map.of("tipo", tipo, "itemId", id, "quantidade", qtd);
    }

    private void ateReparo(String servico, String peca, int qtdPeca) throws Exception {
        comando(INICIAR_DIAGNOSTICO, Map.of("queixaCliente", "barulho", "urgente", false));
        chamar(post("/api/v1/execucoes/{id}/diagnostico/iniciar", osId), "FUNCIONARIO", 200);
        json(post("/api/v1/execucoes/{id}/diagnostico/concluir", osId),
                Map.of("itens", List.of(item("SERVICO", servico, 1), item("PECA", peca, qtdPeca))), "FUNCIONARIO", 200);
        comando(EXECUTAR_REPARO, Map.of("orcamentoId", "orc-1"));
    }

    @Test
    @DisplayName("diagnóstico com preços do catálogo, reparo baixa estoque, adicional aprovado e conclusão")
    void fluxoCompleto() throws Exception {
        String servico = criarServico("Troca de pastilhas", 150.0);
        String pastilha = criarPeca("Pastilha", 100.0, 10);
        String disco = criarPeca("Disco", 200.0, 5);

        ateReparo(servico, pastilha, 2);
        MensagemSaga diagnostico = eventos.daOs(osId).get(1);
        assertThat(diagnostico.tipo()).isEqualTo(DIAGNOSTICO_CONCLUIDO);
        assertThat(diagnostico.itens()).hasSize(2);
        assertThat(diagnostico.itens().get(0)).containsEntry("descricao", "Troca de pastilhas");

        chamar(get("/api/v1/execucoes").param("status", "AGUARDANDO_REPARO"), "FUNCIONARIO", 200);
        JsonNode reparo = chamar(post("/api/v1/execucoes/{id}/reparo/iniciar", osId), "FUNCIONARIO", 200);
        assertThat(reparo.get("status").asText()).isEqualTo("EM_REPARO");
        assertThat(estoque(pastilha)).isEqualTo(8);

        json(post("/api/v1/execucoes/{id}/reparo/adicional", osId), Map.of("itens", List.of(item("PECA", disco, 2))),
                "FUNCIONARIO", 200);
        comando(RESPONDER_ORCAMENTO_ADICIONAL, Map.of("orcamentoId", "orc-2", "aprovado", true));
        assertThat(estoque(disco)).isEqualTo(3);

        chamar(post("/api/v1/execucoes/{id}/reparo/concluir", osId), "FUNCIONARIO", 200);
        assertThat(chamar(get("/api/v1/execucoes/{id}", osId), "ADMIN", 200).get("itens").size()).isEqualTo(3);
        assertThat(tipos()).containsExactly(DIAGNOSTICO_INICIADO, DIAGNOSTICO_CONCLUIDO, REPARO_INICIADO,
                ORCAMENTO_ADICIONAL_SOLICITADO, REPARO_CONCLUIDO);
        assertThat(eventos.daOs(osId).get(2).dados()).containsEntry("orcamentoId", "orc-1");
    }

    @Test
    @DisplayName("falha no reparo e cancelamento da saga devolvem as peças ao estoque")
    void compensacao() throws Exception {
        String servico = criarServico("Revisão", 90.0);
        String oleo = criarPeca("Óleo", 40.0, 6);
        ateReparo(servico, oleo, 4);
        chamar(post("/api/v1/execucoes/{id}/reparo/iniciar", osId), "FUNCIONARIO", 200);
        assertThat(estoque(oleo)).isEqualTo(2);

        json(post("/api/v1/execucoes/{id}/reparo/falha", osId), Map.of("motivo", "motor fundido"), "FUNCIONARIO", 200);
        comando(CANCELAR_EXECUCAO, Map.of("motivo", "reparo falhou"));

        assertThat(estoque(oleo)).isEqualTo(6);
        assertThat(tipos()).endsWith(REPARO_FALHOU, EXECUCAO_CANCELADA);
        assertThat(chamar(get("/api/v1/execucoes/{id}", osId), "FUNCIONARIO", 200).get("status").asText())
                .isEqualTo("CANCELADA");
    }

    @Test
    @DisplayName("sem estoque o reparo falha sem baixar nada")
    void semEstoque() throws Exception {
        String servico = criarServico("Suspensão", 300.0);
        String amortecedor = criarPeca("Amortecedor", 500.0, 1);
        ateReparo(servico, amortecedor, 2);

        JsonNode r = chamar(post("/api/v1/execucoes/{id}/reparo/iniciar", osId), "FUNCIONARIO", 200);

        assertThat(r.get("status").asText()).isEqualTo("FALHOU");
        assertThat(estoque(amortecedor)).isEqualTo(1);
        assertThat(tipos()).last().isEqualTo(REPARO_FALHOU);
    }

    @Test
    @DisplayName("catálogo: atualização, entrada de estoque, permissões e erros")
    void catalogo() throws Exception {
        String servico = criarServico("Alinhamento", 80.0);
        String peca = criarPeca("Pneu", 400.0, 0);
        json(put("/api/v1/catalogo/servicos/{id}", servico), Map.of("nome", "Alinhamento 3D", "precoMaoDeObra", 95.0,
                "categoria", "CORRETIVA"), "ADMIN", 200);
        json(put("/api/v1/catalogo/pecas/{id}", peca), Map.of("nome", "Pneu aro 15", "precoVenda", 420.0,
                "quantidadeMinima", 4), "ADMIN", 200);
        json(post("/api/v1/catalogo/pecas/{id}/entrada", peca), Map.of("quantidade", 8), "FUNCIONARIO", 200);

        assertThat(estoque(peca)).isEqualTo(8);
        JsonNode servicos = chamar(get("/api/v1/catalogo/servicos"), "FUNCIONARIO", 200);
        assertThat(servicos.findValuesAsText("nome")).contains("Alinhamento 3D");
        assertThat(chamar(get("/api/v1/catalogo/pecas"), "ADMIN", 200).findValuesAsText("nome")).contains("Pneu aro 15");

        json(post("/api/v1/catalogo/servicos"), Map.of("nome", "X", "precoMaoDeObra", 1), "FUNCIONARIO", 403);
        json(post("/api/v1/catalogo/servicos"), Map.of("nome", ""), "ADMIN", 400);
        chamar(get("/api/v1/catalogo/pecas/{id}", "nao-existe"), "ADMIN", 404);
        json(post("/api/v1/catalogo/pecas/{id}/entrada", "nao-existe"), Map.of("quantidade", 1), "ADMIN", 404);
        json(put("/api/v1/catalogo/servicos/{id}", "nao-existe"), Map.of("nome", "a", "precoMaoDeObra", 1), "ADMIN", 404);
        chamar(get("/api/v1/execucoes"), "CLIENTE", 403);
        chamar(get("/api/v1/execucoes/{id}", 999_999_999L), "ADMIN", 404);
        chamar(get("/api/v1/execucoes/{id}", "abc"), "ADMIN", 400);
        mvc.perform(get("/api/v1/execucoes")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("comando repetido e transição fora de ordem não quebram")
    void robustez() throws Exception {
        MensagemSaga inicio = new MensagemSaga("rep-" + osId, INICIAR_DIAGNOSTICO, sagaId, osId, null, Instant.now(), Map.of());
        comandos.processar(inicio);
        comandos.processar(inicio);
        comando(INICIAR_DIAGNOSTICO, Map.of());
        comando(EXECUTAR_REPARO, Map.of());

        chamar(post("/api/v1/execucoes/{id}/reparo/concluir", osId), "FUNCIONARIO", 409);
        json(post("/api/v1/execucoes/{id}/diagnostico/concluir", osId),
                Map.of("itens", List.of(item("SERVICO", "nao-existe", 1))), "FUNCIONARIO", 404);
        assertThat(chamar(get("/api/v1/execucoes"), "FUNCIONARIO", 200).findValuesAsText("osId"))
                .contains(String.valueOf(osId));
        assertThat(tipos()).isEmpty();
    }
}
