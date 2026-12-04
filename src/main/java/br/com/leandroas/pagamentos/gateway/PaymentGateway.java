package br.com.leandroas.pagamentos.gateway;

import br.com.leandroas.pagamentos.pagamento.Pagamento;

/** Isola a regra de pagamentos dos contratos particulares de cada provedor. */
public interface PaymentGateway {

    /** Cria uma cobrança ou lança uma falha de integração sem expor credenciais. */
    ResultadoCobranca criarCobranca(Pagamento pagamento);

    /** Consulta o estado externo de uma cobrança já identificada. */
    ResultadoCobranca consultarStatus(String idGateway);
}
