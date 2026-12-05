package br.com.leandroas.pagamentos.pagamento.dto;

import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PagamentoResponse(
    @Schema(example = "bd504dfa-a440-4a36-9dc5-713f474e5070") UUID id,
    @Schema(example = "49.90") BigDecimal valor,
    @Schema(example = "BRL") String moeda,
    @Schema(example = "Pedido 123") String descricao,
    @Schema(example = "PENDENTE") StatusPagamento status,
    @Schema(description = "Identificador externo, ausente no stub", example = "cobranca-exemplo", nullable = true)
    String idGateway,
    @Schema(example = "prepay-exemplo", nullable = true) String prepayIdGateway,
    @Schema(example = "https://checkout.example.invalid/pedido", nullable = true) String urlCheckout,
    @Schema(example = "pagsmile") String gatewayUtilizado,
    @Schema(example = "2026-12-04T12:00:00Z") Instant criadoEm,
    @Schema(example = "2026-12-04T12:00:00Z") Instant atualizadoEm
) {

    public static PagamentoResponse de(Pagamento pagamento) {
        return new PagamentoResponse(
            pagamento.getId(), pagamento.getValor(), pagamento.getMoeda(), pagamento.getDescricao(),
            pagamento.getStatus(), pagamento.getIdGateway(), pagamento.getPrepayIdGateway(),
            pagamento.getUrlCheckout(), pagamento.getGatewayUtilizado(),
            pagamento.getCriadoEm(), pagamento.getAtualizadoEm()
        );
    }
}
