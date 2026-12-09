package br.com.caderneta.clientes;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    @Query("select c from Cliente c where c.lojaId = :lojaId and c.removido = false order by lower(c.nome), c.id")
    List<Cliente> listarDaLoja(@Param("lojaId") UUID lojaId);

    Optional<Cliente> findByIdAndLojaIdAndRemovidoFalse(UUID id, UUID lojaId);
}
