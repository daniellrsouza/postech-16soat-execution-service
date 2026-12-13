package com.fiap.execution.adapters.in.web;

import com.fiap.execution.application.dto.EntradaEstoqueRequestDTO;
import com.fiap.execution.application.dto.PecaRequestDTO;
import com.fiap.execution.application.dto.ServicoRequestDTO;
import com.fiap.execution.application.ports.in.CatalogoUseCase;
import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.Servico;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalogo")
@Tag(name = "Catálogo e estoque", description = "Serviços, peças, preços e entrada de estoque")
@SecurityRequirement(name = "bearerAuth")
public class CatalogoController {

    private final CatalogoUseCase catalogo;

    public CatalogoController(CatalogoUseCase catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/servicos")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    @Operation(summary = "Listar serviços")
    public List<Servico> listarServicos() {
        return catalogo.listarServicos();
    }

    @PostMapping("/servicos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Cadastrar serviço")
    public Servico criarServico(@Valid @RequestBody ServicoRequestDTO request) {
        return catalogo.criarServico(request);
    }

    @PutMapping("/servicos/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Atualizar serviço")
    public Servico atualizarServico(@PathVariable String id, @Valid @RequestBody ServicoRequestDTO request) {
        return catalogo.atualizarServico(id, request);
    }

    @GetMapping("/pecas")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    @Operation(summary = "Listar peças e insumos com estoque")
    public List<Peca> listarPecas() {
        return catalogo.listarPecas();
    }

    @GetMapping("/pecas/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    @Operation(summary = "Consultar peça")
    public Peca buscarPeca(@PathVariable String id) {
        return catalogo.buscarPeca(id);
    }

    @PostMapping("/pecas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Cadastrar peça")
    public Peca criarPeca(@Valid @RequestBody PecaRequestDTO request) {
        return catalogo.criarPeca(request);
    }

    @PutMapping("/pecas/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Atualizar dados da peça (o estoque muda só por entrada e baixa)")
    public Peca atualizarPeca(@PathVariable String id, @Valid @RequestBody PecaRequestDTO request) {
        return catalogo.atualizarPeca(id, request);
    }

    @PostMapping("/pecas/{id}/entrada")
    @PreAuthorize("hasAnyRole('ADMIN', 'FUNCIONARIO')")
    @Operation(summary = "Entrada de estoque")
    public Peca entrada(@PathVariable String id, @Valid @RequestBody EntradaEstoqueRequestDTO request) {
        return catalogo.entradaEstoque(id, request.quantidade());
    }
}
