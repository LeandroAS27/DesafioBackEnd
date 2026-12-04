package br.com.leandroas.pagamentos.pagamento;

public class ConflitoIdempotenciaException extends RuntimeException {

    public ConflitoIdempotenciaException() {
        super("Idempotency-Key já utilizada com um corpo diferente.");
    }
}
