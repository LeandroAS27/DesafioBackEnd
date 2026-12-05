package br.com.leandroas.pagamentos.gateway.pagsmile;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PagsmileConsultaRequest(
    @JsonProperty("app_id") String appId,
    @JsonProperty("timestamp") String instante,
    @JsonProperty("out_trade_no") String numeroPedido
) {
}
