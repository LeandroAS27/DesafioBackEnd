package br.com.leandroas.pagamentos.gateway.pagsmile;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PagsmileCriarCheckoutRequest(
    @JsonProperty("app_id") String appId,
    @JsonProperty("out_trade_no") String numeroPedido,
    @JsonProperty("notify_url") String urlNotificacao,
    @JsonProperty("timestamp") String instante,
    @JsonProperty("subject") String assunto,
    @JsonProperty("order_amount") String valor,
    @JsonProperty("order_currency") String moeda,
    @JsonProperty("content") String descricao,
    @JsonProperty("buyer_id") String clienteId,
    @JsonProperty("trade_type") String tipo
) {
}
