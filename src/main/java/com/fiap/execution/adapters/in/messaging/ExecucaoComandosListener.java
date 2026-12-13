package com.fiap.execution.adapters.in.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fiap.execution.application.dto.MensagemSaga;
import com.fiap.execution.application.ports.in.ProcessarComandoExecucaoUseCase;
import io.awspring.cloud.sqs.annotation.SqsListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Consome a fila {@code execution-commands}. Erro devolve a mensagem à fila; depois do limite vai para a DLQ. */
@Component
@ConditionalOnProperty(name = "app.saga.mensageria", havingValue = "aws", matchIfMissing = true)
public class ExecucaoComandosListener {

    private static final Logger log = LoggerFactory.getLogger(ExecucaoComandosListener.class);

    private final ProcessarComandoExecucaoUseCase processarComando;
    private final ObjectMapper objectMapper;

    public ExecucaoComandosListener(ProcessarComandoExecucaoUseCase processarComando, ObjectMapper objectMapper) {
        this.processarComando = processarComando;
        this.objectMapper = objectMapper;
    }

    @SqsListener("${app.saga.fila-comandos}")
    public void receber(String corpo) throws Exception {
        MensagemSaga comando = objectMapper.readValue(corpo, MensagemSaga.class);
        if (comando.correlationId() != null) {
            MDC.put("correlationId", comando.correlationId());
        }
        try {
            log.info("Comando da saga recebido | {} | OS {}", comando.tipo(), comando.osId());
            processarComando.processar(comando);
        } finally {
            MDC.remove("correlationId");
        }
    }
}
