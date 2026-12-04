package br.com.leandroas.pagamentos.pagamento;

public class TransicaoStatusPagamentoInvalidaException extends RuntimeException {

    public TransicaoStatusPagamentoInvalidaException(StatusPagamento anterior, StatusPagamento novo) {
        super("Transição de " + anterior + " para " + novo + " não permitida.");
    }
}
