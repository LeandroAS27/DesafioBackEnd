package br.com.leandroas.pagamentos.gateway.pagsmile;

import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MapeadorStatusPagsmile {

    private static final Logger LOGGER = LoggerFactory.getLogger(MapeadorStatusPagsmile.class);

    public StatusPagamento mapearStatus(String statusRecebido) {
        if (statusRecebido == null) {
            LOGGER.warn("Status Pagsmile sem mapeamento: status=NULO");
            return null;
        }
        return switch (statusRecebido) {
            case "INITIAL", "PROCESSING", "AUTHORIZED" -> StatusPagamento.PENDENTE;
            case "SUCCESS" -> StatusPagamento.APROVADO;
            case "REFUSED" -> StatusPagamento.RECUSADO;
            case "CANCEL", "EXPIRED" -> StatusPagamento.CANCELADO;
            default -> preservarEstado(statusRecebido);
        };
    }

    private StatusPagamento preservarEstado(String statusRecebido) {
        String nomeSeguro = "INVALIDO";
        if (statusRecebido.matches("[A-Z_]{1,64}")) {
            nomeSeguro = statusRecebido;
        }
        LOGGER.warn("Status Pagsmile sem mapeamento: status={}", nomeSeguro);
        return null;
    }
}
