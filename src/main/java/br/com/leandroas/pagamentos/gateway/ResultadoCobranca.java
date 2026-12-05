package br.com.leandroas.pagamentos.gateway;

import br.com.leandroas.pagamentos.pagamento.StatusPagamento;

// Status nulo preserva o estado atual quando o provedor retornar um estado não suportado.
public record ResultadoCobranca(
    String idGateway, StatusPagamento status, String mensagem, String prepayId, String urlCheckout
) {
}
