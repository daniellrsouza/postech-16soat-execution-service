package com.fiap.execution.application.services;

import com.fiap.execution.application.dto.MensagemSaga;
import com.fiap.execution.application.ports.in.ProcessarComandoExecucaoUseCase;
import com.fiap.execution.application.ports.out.EstoquePort;
import com.fiap.execution.application.ports.out.MensagensProcessadasPort;
import com.fiap.execution.application.ports.out.OrdemExecucaoRepositoryPort;
import com.fiap.execution.domain.exceptions.EstoqueInsuficienteException;
import com.fiap.execution.domain.exceptions.ExecucaoStatusException;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.fiap.execution.application.dto.TiposMensagem.*;

/** Executa os comandos do orquestrador (os-service). Idempotente pelo messageId. */
@Service
public class ComandosExecucaoService implements ProcessarComandoExecucaoUseCase {

    private static final Logger log = LoggerFactory.getLogger(ComandosExecucaoService.class);

    private final OrdemExecucaoRepositoryPort repository;
    private final EstoquePort estoque;
    private final MensagensProcessadasPort mensagens;
    private final EventosExecucao eventos;

    public ComandosExecucaoService(OrdemExecucaoRepositoryPort repository, EstoquePort estoque,
                                   MensagensProcessadasPort mensagens, EventosExecucao eventos) {
        this.repository = repository;
        this.estoque = estoque;
        this.mensagens = mensagens;
        this.eventos = eventos;
    }

    @Override
    public void processar(MensagemSaga comando) {
        if (!mensagens.registrarSeNova(comando.messageId())) {
            log.info("Comando repetido ignorado | {} | {}", comando.tipo(), comando.messageId());
            return;
        }
        try {
            switch (comando.tipo()) {
                case INICIAR_DIAGNOSTICO -> receber(comando);
                case EXECUTAR_REPARO -> liberarParaReparo(comando);
                case RESPONDER_ORCAMENTO_ADICIONAL -> responderAdicional(comando);
                case CANCELAR_EXECUCAO -> cancelar(comando);
                default -> log.warn("Comando desconhecido ignorado | {} | OS {}", comando.tipo(), comando.osId());
            }
        } catch (ExecucaoStatusException e) {
            // Fora de ordem: tentar de novo não resolve, então registra e segue.
            log.warn("Comando {} ignorado para a OS {}: {}", comando.tipo(), comando.osId(), e.getMessage());
        }
    }

    private void receber(MensagemSaga comando) {
        if (repository.buscar(comando.osId()).isPresent()) {
            log.info("OS {} já está na oficina", comando.osId());
            return;
        }
        OrdemExecucao ordem = OrdemExecucao.receber(comando.osId(), comando.sagaId(), comando.correlationId(),
                comando.texto("clienteId"), comando.texto("veiculoId"), comando.texto("queixaCliente"),
                comando.booleano("urgente"));
        repository.salvar(ordem);
        log.info("OS {} entrou na fila de diagnóstico", comando.osId());
    }

    private void liberarParaReparo(MensagemSaga comando) {
        OrdemExecucao ordem = carregar(comando);
        ordem.liberarParaReparo(comando.texto("orcamentoId"));
        repository.salvar(ordem);
        log.info("OS {} entrou na fila de reparo", comando.osId());
    }

    private void responderAdicional(MensagemSaga comando) {
        OrdemExecucao ordem = carregar(comando);
        List<ItemExecucao> pecas = ordem.responderAdicional(comando.booleano("aprovado"));
        if (!pecas.isEmpty()) {
            try {
                estoque.baixar(pecas);
                ordem.registrarBaixa(pecas);
            } catch (EstoqueInsuficienteException e) {
                ordem.falhar(e.getMessage());
                repository.salvar(ordem);
                eventos.publicar(REPARO_FALHOU, ordem, Map.of("motivo", e.getMessage()));
                return;
            }
        }
        repository.salvar(ordem);
    }

    private void cancelar(MensagemSaga comando) {
        Optional<OrdemExecucao> encontrada = repository.buscar(comando.osId());
        if (encontrada.isPresent()) {
            OrdemExecucao ordem = encontrada.get();
            List<ItemExecucao> devolver = ordem.cancelar(comando.texto("motivo"));
            if (!devolver.isEmpty()) {
                estoque.devolver(devolver);
            }
            repository.salvar(ordem);
            eventos.publicar(EXECUCAO_CANCELADA, ordem, Map.of());
        } else {
            OrdemExecucao fantasma = OrdemExecucao.builder().osId(comando.osId()).sagaId(comando.sagaId())
                    .correlationId(comando.correlationId()).build();
            eventos.publicar(EXECUCAO_CANCELADA, fantasma, Map.of());
        }
        log.info("Execução da OS {} cancelada", comando.osId());
    }

    private OrdemExecucao carregar(MensagemSaga comando) {
        return repository.buscar(comando.osId())
                .orElseThrow(() -> new ExecucaoStatusException("OS " + comando.osId() + " não está na oficina"));
    }
}
