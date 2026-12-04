package br.com.leandroas.pagamentos.pagamento;

public class PagamentoNaoEncontradoException extends RuntimeException {

    public PagamentoNaoEncontradoException() {
        super("Pagamento não encontrado.");
    }
}
