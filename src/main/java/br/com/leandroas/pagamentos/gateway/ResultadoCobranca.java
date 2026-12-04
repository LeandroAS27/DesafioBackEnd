package br.com.leandroas.pagamentos.gateway;

import br.com.leandroas.pagamentos.pagamento.StatusPagamento;

public record ResultadoCobranca(String idGateway, StatusPagamento status, String mensagem) {
}
