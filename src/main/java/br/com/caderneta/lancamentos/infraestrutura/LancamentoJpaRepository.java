package br.com.caderneta.lancamentos.infraestrutura;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface LancamentoJpaRepository extends JpaRepository<LancamentoEntity, UUID> {

    Optional<LancamentoEntity> findByLojaIdAndIdAndRemovidoFalse(UUID lojaId, UUID id);

    List<LancamentoEntity> findByLojaIdAndClienteIdAndRemovidoFalse(UUID lojaId, UUID clienteId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update LancamentoEntity l set l.removido = true where l.lojaId = :lojaId and l.id = :id and l.removido = false")
    int desfazer(@Param("lojaId") UUID lojaId, @Param("id") UUID id);
}
