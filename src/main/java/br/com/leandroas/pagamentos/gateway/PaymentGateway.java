package br.com.leandroas.pagamentos.gateway;

import br.com.leandroas.pagamentos.pagamento.Pagamento;

/** Isola a regra de pagamentos dos contratos particulares de cada provedor. */
public interface PaymentGateway {

    /** Cria uma cobrança ou lança uma falha de integração sem expor credenciais. */
    ResultadoCobranca criarCobranca(Pagamento pagamento);

    /** Consulta uma cobrança; na Pagsmile, recebe o UUID local enviado como out_trade_no. */
    ResultadoCobranca consultarStatus(String idGateway);
}
