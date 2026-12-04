package br.com.leandroas.pagamentos.transacao;

import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import java.time.Instant;

public record FiltroHistoricoTransacoes(StatusPagamento status, Instant dataInicio, Instant dataFim) {

    public FiltroHistoricoTransacoes {
        if (dataInicio != null && dataFim != null && dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("dataInicio deve ser anterior ou igual a dataFim.");
        }
    }
}
