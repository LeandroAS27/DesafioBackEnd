package br.com.leandroas.pagamentos.pagamento;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PagamentoRepository extends JpaRepository<Pagamento, UUID>, JpaSpecificationExecutor<Pagamento> {

    Optional<Pagamento> findByIdAndClienteId(UUID id, UUID clienteId);

    Optional<Pagamento> findByClienteIdAndIdempotencyKey(UUID clienteId, String idempotencyKey);
}
