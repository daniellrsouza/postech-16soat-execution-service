package com.fiap.execution.application.services;

import com.fiap.execution.application.dto.MensagemSaga;
import com.fiap.execution.application.ports.out.EstoquePort;
import com.fiap.execution.application.ports.out.EventoSagaPublisherPort;
import com.fiap.execution.application.ports.out.MensagensProcessadasPort;
import com.fiap.execution.application.ports.out.OrdemExecucaoRepositoryPort;
import com.fiap.execution.domain.exceptions.EstoqueInsuficienteException;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import com.fiap.execution.domain.model.StatusExecucao;
import com.fiap.execution.domain.model.TipoItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.fiap.execution.application.dto.TiposMensagem.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ComandosExecucaoService")
class ComandosExecucaoServiceTest {

    @Mock private OrdemExecucaoRepositoryPort repository;
    @Mock private EstoquePort estoque;
    @Mock private MensagensProcessadasPort mensagens;
    @Mock private EventoSagaPublisherPort publisher;

    private ComandosExecucaoService service;
    private final ItemExecucao peca = new ItemExecucao(TipoItem.PECA, "p", "Peça", 1, BigDecimal.ONE);

    @BeforeEach
    void setUp() {
        service = new ComandosExecucaoService(repository, estoque, mensagens, new EventosExecucao(publisher));
        when(mensagens.registrarSeNova(any())).thenReturn(true);
    }

    private MensagemSaga comando(String tipo, Map<String, Object> dados) {
        return new MensagemSaga(UUID.randomUUID().toString(), tipo, UUID.randomUUID(), 1L, "c", Instant.now(), dados);
    }

    private OrdemExecucao aguardandoAdicional() {
        OrdemExecucao o = OrdemExecucao.receber(1L, null, null, null, null, null, false);
        o.iniciarDiagnostico();
        o.concluirDiagnostico(List.of(peca));
        o.liberarParaReparo("o");
        o.registrarBaixa(o.iniciarReparo());
        o.solicitarAdicional(List.of(peca));
        when(repository.buscar(1L)).thenReturn(Optional.of(o));
        return o;
    }

    @Test
    @DisplayName("adicional aprovado sem estoque vira ReparoFalhou")
    void adicionalSemEstoque() {
        OrdemExecucao o = aguardandoAdicional();
        doThrow(new EstoqueInsuficienteException("sem peça")).when(estoque).baixar(any());

        service.processar(comando(RESPONDER_ORCAMENTO_ADICIONAL, Map.of("aprovado", "true")));

        assertThat(o.getStatus()).isEqualTo(StatusExecucao.FALHOU);
        ArgumentCaptor<MensagemSaga> captor = ArgumentCaptor.forClass(MensagemSaga.class);
        verify(publisher).publicar(captor.capture());
        assertThat(captor.getValue().tipo()).isEqualTo(REPARO_FALHOU);
    }

    @Test
    @DisplayName("adicional recusado não mexe no estoque")
    void adicionalRecusado() {
        OrdemExecucao o = aguardandoAdicional();
        service.processar(comando(RESPONDER_ORCAMENTO_ADICIONAL, Map.of("aprovado", false)));
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.EM_REPARO);
        verify(estoque, never()).baixar(any());
        verify(repository).salvar(o);
    }

    @Test
    @DisplayName("cancelar OS que nunca chegou ainda confirma ExecucaoCancelada")
    void cancelarSemOrdem() {
        when(repository.buscar(1L)).thenReturn(Optional.empty());
        service.processar(comando(CANCELAR_EXECUCAO, Map.of()));
        ArgumentCaptor<MensagemSaga> captor = ArgumentCaptor.forClass(MensagemSaga.class);
        verify(publisher).publicar(captor.capture());
        assertThat(captor.getValue().tipo()).isEqualTo(EXECUCAO_CANCELADA);
        verifyNoInteractions(estoque);
    }

    @Test
    @DisplayName("cancelar sem peças baixadas não chama o estoque")
    void cancelarSemPecas() {
        when(repository.buscar(1L)).thenReturn(Optional.of(OrdemExecucao.receber(1L, null, null, null, null, null, false)));
        service.processar(comando(CANCELAR_EXECUCAO, Map.of("motivo", "x")));
        verifyNoInteractions(estoque);
    }

    @Test
    @DisplayName("comando repetido, desconhecido ou para OS ausente é ignorado")
    void ignorados() {
        service.processar(comando("Outro", Map.of()));
        when(repository.buscar(1L)).thenReturn(Optional.empty());
        service.processar(comando(EXECUTAR_REPARO, Map.of()));
        when(mensagens.registrarSeNova(any())).thenReturn(false);
        service.processar(comando(INICIAR_DIAGNOSTICO, Map.of()));
        verify(repository, never()).salvar(any());
        verifyNoInteractions(publisher);
    }

    @Test
    @DisplayName("MensagemSaga lê booleano e decimais")
    void mensagem() {
        MensagemSaga m = new MensagemSaga("1", "T", null, 1L, null, null, Map.of("a", true, "b", "true", "c", "x"));
        assertThat(m.booleano("a")).isTrue();
        assertThat(m.booleano("b")).isTrue();
        assertThat(m.booleano("c")).isFalse();
        assertThat(m.booleano("nao")).isFalse();
        assertThat(MensagemSaga.decimal(null)).isEqualByComparingTo("0");
        assertThat(MensagemSaga.decimal(BigDecimal.ONE)).isEqualByComparingTo("1");
        assertThat(MensagemSaga.decimal("2")).isEqualByComparingTo("2");
        MensagemSaga vazia = new MensagemSaga("1", "T", null, 1L, null, null, null);
        assertThat(vazia.dados()).isEmpty();
        assertThat(vazia.itens()).isEmpty();
        assertThat(vazia.texto("x")).isNull();
    }
}
