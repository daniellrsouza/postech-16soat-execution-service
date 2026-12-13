package com.fiap.execution.application.ports.out;

import com.fiap.execution.application.dto.MensagemSaga;

/** Publica os eventos do execution no tópico SNS execution-events. */
public interface EventoSagaPublisherPort {
    void publicar(MensagemSaga evento);
}
