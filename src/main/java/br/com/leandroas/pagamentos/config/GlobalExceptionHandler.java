package br.com.leandroas.pagamentos.config;

import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.pagamento.ConflitoIdempotenciaException;
import br.com.leandroas.pagamentos.pagamento.PagamentoNaoEncontradoException;
import br.com.leandroas.pagamentos.pagamento.TransicaoStatusPagamentoInvalidaException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(PagamentoNaoEncontradoException.class)
    public ProblemDetail tratarPagamentoNaoEncontrado(PagamentoNaoEncontradoException excecao) {
        return criarProblema(HttpStatus.NOT_FOUND, "Pagamento não encontrado", excecao.getMessage());
    }

    @ExceptionHandler(ConflitoIdempotenciaException.class)
    public ProblemDetail tratarConflitoIdempotencia(ConflitoIdempotenciaException excecao) {
        return criarProblema(HttpStatus.CONFLICT, "Conflito de idempotência", excecao.getMessage());
    }

    @ExceptionHandler(TransicaoStatusPagamentoInvalidaException.class)
    public ProblemDetail tratarTransicaoInvalida(TransicaoStatusPagamentoInvalidaException excecao) {
        return criarProblema(HttpStatus.CONFLICT, "Transição de status inválida", excecao.getMessage());
    }

    @ExceptionHandler(FalhaIntegracaoGatewayException.class)
    public ProblemDetail tratarFalhaGateway() {
        return criarProblema(HttpStatus.BAD_GATEWAY, "Falha no gateway",
            "Pagamento registrado com ERRO_INTEGRACAO. Repita o POST com a mesma Idempotency-Key e o mesmo corpo.");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail tratarAutenticacao() {
        return criarProblema(HttpStatus.UNAUTHORIZED, "Não autenticado", "Informe uma X-API-Key válida.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail tratarAcessoNegado() {
        return criarProblema(HttpStatus.FORBIDDEN, "Acesso negado", "Acesso não permitido.");
    }

    @ExceptionHandler({
        MethodArgumentNotValidException.class, HandlerMethodValidationException.class,
        MethodArgumentTypeMismatchException.class, MissingRequestHeaderException.class,
        HttpMessageNotReadableException.class, ConstraintViolationException.class, IllegalArgumentException.class
    })
    public ProblemDetail tratarValidacao() {
        return criarProblema(HttpStatus.BAD_REQUEST, "Requisição inválida",
            "Confira o corpo, os parâmetros e os headers conforme a documentação da API.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail tratarErroInesperado(Exception excecao) {
        LOGGER.error("Falha interna: tipo={}", excecao.getClass().getSimpleName());
        return criarProblema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Não foi possível concluir a operação.");
    }

    private ProblemDetail criarProblema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}
