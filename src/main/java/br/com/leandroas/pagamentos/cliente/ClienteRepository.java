package br.com.leandroas.pagamentos.cliente;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    Optional<Cliente> findByHashChaveApiAndAtivoTrue(String hashChaveApi);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cliente from Cliente cliente where cliente.id = :clienteId and cliente.ativo = true")
    Optional<Cliente> buscarAtivoParaCriacao(@Param("clienteId") UUID clienteId);
}
