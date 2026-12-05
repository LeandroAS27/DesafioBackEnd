package br.com.leandroas.pagamentos.gateway.pagsmile;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PagsmileResposta(
    @JsonProperty("code") String codigo,
    @JsonProperty("msg") String mensagem,
    @JsonProperty("sub_code") String subcodigo,
    @JsonProperty("trade_no") String numeroTransacao,
    @JsonProperty("out_trade_no") String numeroPedido,
    @JsonProperty("web_url") String urlCheckout,
    @JsonProperty("prepay_id") String prepayId,
    @JsonProperty("trade_status") String status
) {
}
