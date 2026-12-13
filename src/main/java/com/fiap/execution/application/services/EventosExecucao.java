package com.fiap.execution.application.services;

import com.fiap.execution.application.dto.MensagemSaga;
import com.fiap.execution.application.ports.out.EventoSagaPublisherPort;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Monta e publica os eventos do execution no formato do SAGA_CONTRATOS.md. */
@Component
public class EventosExecucao {

    private final EventoSagaPublisherPort publisher;

    public EventosExecucao(EventoSagaPublisherPort publisher) {
        this.publisher = publisher;
    }

    public void publicar(String tipo, OrdemExecucao ordem, Map<String, Object> dados) {
        publisher.publicar(MensagemSaga.evento(tipo, ordem.getSagaId(), ordem.getOsId(), ordem.getCorrelationId(), dados));
    }

    public static List<Map<String, Object>> itens(List<ItemExecucao> itens) {
        return itens.stream().map(i -> {
            Map<String, Object> m = new HashMap<>();
            m.put("tipo", i.tipo().name());
            m.put("itemId", i.itemId());
            m.put("descricao", i.descricao());
            m.put("quantidade", i.quantidade());
            m.put("precoUnitario", i.precoUnitario());
            return m;
        }).toList();
    }
}
