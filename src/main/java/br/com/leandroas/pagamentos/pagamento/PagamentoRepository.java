package br.com.leandroas.pagamentos.pagamento;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagamentoRepository extends JpaRepository<Pagamento, UUID>, JpaSpecificationExecutor<Pagamento> {

    Optional<Pagamento> findByIdAndClienteId(UUID id, UUID clienteId);

    // O bloqueio evita que sincronizações concorrentes repitam uma transição já aplicada.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select pagamento from Pagamento pagamento where pagamento.id = :id and pagamento.cliente.id = :clienteId")
    Optional<Pagamento> buscarDoClienteParaAtualizacao(@Param("id") UUID id, @Param("clienteId") UUID clienteId);

    Optional<Pagamento> findByClienteIdAndIdempotencyKey(UUID clienteId, String idempotencyKey);
}
