package br.com.leandroas.pagamentos.transacao;

import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record TransacaoPagamentoResponse(
    @Schema(example = "7d152a01-d70a-43d7-98da-a196a13f5a18") UUID id,
    @Schema(example = "PENDENTE", nullable = true) StatusPagamento statusAnterior,
    @Schema(example = "APROVADO") StatusPagamento novoStatus,
    @Schema(example = "2026-12-04T12:00:00Z") Instant data,
    @Schema(example = "Estado retornado pelo gateway.") String mensagem
) {

    public static TransacaoPagamentoResponse de(TransacaoPagamento transacao) {
        return new TransacaoPagamentoResponse(
            transacao.getId(), transacao.getStatusAnterior(), transacao.getNovoStatus(),
            transacao.getData(), transacao.getMensagem()
        );
    }
}
