package br.com.leandroas.pagamentos.transacao;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransacaoPagamentoRepository extends JpaRepository<TransacaoPagamento, UUID> {

    List<TransacaoPagamento> findByPagamentoIdAndPagamentoClienteIdOrderByDataAscIdAsc(
        UUID pagamentoId, UUID clienteId);
}
