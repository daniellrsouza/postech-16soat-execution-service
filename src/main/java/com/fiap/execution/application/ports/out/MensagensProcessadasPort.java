package com.fiap.execution.application.ports.out;

/** Idempotência do consumidor (entrega at-least-once do SQS). */
public interface MensagensProcessadasPort {
    boolean registrarSeNova(String messageId);
}
