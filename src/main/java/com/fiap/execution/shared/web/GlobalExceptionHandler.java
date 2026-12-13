package com.fiap.execution.shared.web;

import com.fiap.execution.application.exceptions.NaoEncontradoException;
import com.fiap.execution.domain.exceptions.EstoqueInsuficienteException;
import com.fiap.execution.domain.exceptions.ExecucaoStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDateTime;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NaoEncontradoException.class)
    public ResponseEntity<ApiErrorResponse> naoEncontrado(NaoEncontradoException e) {
        return erro(HttpStatus.NOT_FOUND, "NAO_ENCONTRADO", e.getMessage(), List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> acessoNegado(AccessDeniedException e) {
        return erro(HttpStatus.FORBIDDEN, "ACESSO_NEGADO", e.getMessage(), List.of());
    }

    @ExceptionHandler({ExecucaoStatusException.class, EstoqueInsuficienteException.class})
    public ResponseEntity<ApiErrorResponse> conflito(RuntimeException e) {
        return erro(HttpStatus.CONFLICT, "CONFLITO", e.getMessage(), List.of());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorResponse> requisicaoInvalida(RuntimeException e) {
        return erro(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA", e.getMessage(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> validacao(MethodArgumentNotValidException e) {
        List<String> detalhes = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage()).toList();
        return erro(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Existem campos inválidos na requisição.", detalhes);
    }

    private static ResponseEntity<ApiErrorResponse> erro(HttpStatus status, String codigo, String mensagem,
                                                         List<String> detalhes) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(LocalDateTime.now(), status.value(),
                status.getReasonPhrase(), codigo, mensagem, detalhes));
    }
}
