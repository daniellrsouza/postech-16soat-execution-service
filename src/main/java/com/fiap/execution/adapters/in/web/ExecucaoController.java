package com.fiap.execution.adapters.in.web;

import com.fiap.execution.application.dto.ItensRequestDTO;
import com.fiap.execution.application.dto.MotivoRequestDTO;
import com.fiap.execution.application.dto.OrdemExecucaoResponseDTO;
import com.fiap.execution.application.ports.in.ExecucaoUseCase;
import com.fiap.execution.domain.model.StatusExecucao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/execucoes")
@PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
@Tag(name = "Execução", description = "Fila da oficina: diagnóstico, reparo e orçamento adicional")
@SecurityRequirement(name = "bearerAuth")
public class ExecucaoController {

    private final ExecucaoUseCase execucao;

    public ExecucaoController(ExecucaoUseCase execucao) {
        this.execucao = execucao;
    }

    @GetMapping
    @Operation(summary = "Fila de trabalho (urgentes primeiro); sem status traz todas em aberto")
    public List<OrdemExecucaoResponseDTO> fila(@RequestParam(required = false) StatusExecucao status) {
        return execucao.listarFila(status);
    }

    @GetMapping("/{osId}")
    @Operation(summary = "Consultar a execução de uma OS")
    public OrdemExecucaoResponseDTO buscar(@PathVariable Long osId) {
        return execucao.buscar(osId);
    }

    @PostMapping("/{osId}/diagnostico/iniciar")
    @Operation(summary = "Iniciar diagnóstico")
    public OrdemExecucaoResponseDTO iniciarDiagnostico(@PathVariable Long osId) {
        return execucao.iniciarDiagnostico(osId);
    }

    @PostMapping("/{osId}/diagnostico/concluir")
    @Operation(summary = "Concluir diagnóstico com serviços e peças do catálogo (gera o orçamento)")
    public OrdemExecucaoResponseDTO concluirDiagnostico(@PathVariable Long osId, @Valid @RequestBody ItensRequestDTO request) {
        return execucao.concluirDiagnostico(osId, request.itens());
    }

    @PostMapping("/{osId}/reparo/iniciar")
    @Operation(summary = "Iniciar reparo (baixa as peças do estoque)")
    public OrdemExecucaoResponseDTO iniciarReparo(@PathVariable Long osId) {
        return execucao.iniciarReparo(osId);
    }

    @PostMapping("/{osId}/reparo/adicional")
    @Operation(summary = "Pedir orçamento adicional durante o reparo")
    public OrdemExecucaoResponseDTO solicitarAdicional(@PathVariable Long osId, @Valid @RequestBody ItensRequestDTO request) {
        return execucao.solicitarAdicional(osId, request.itens());
    }

    @PostMapping("/{osId}/reparo/concluir")
    @Operation(summary = "Concluir reparo (finaliza a OS)")
    public OrdemExecucaoResponseDTO concluirReparo(@PathVariable Long osId) {
        return execucao.concluirReparo(osId);
    }

    @PostMapping("/{osId}/reparo/falha")
    @Operation(summary = "Registrar falha no reparo (dispara a compensação: estorno e cancelamento)")
    public OrdemExecucaoResponseDTO registrarFalha(@PathVariable Long osId, @Valid @RequestBody MotivoRequestDTO request) {
        return execucao.registrarFalha(osId, request.motivo());
    }
}
