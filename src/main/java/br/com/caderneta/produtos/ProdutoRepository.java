package br.com.caderneta.produtos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProdutoRepository extends JpaRepository<Produto, UUID> {

    @Query("select p from Produto p where p.lojaId = :lojaId order by lower(p.nome), lower(p.variante), p.id")
    List<Produto> listarDaLoja(@Param("lojaId") UUID lojaId);

    Optional<Produto> findByIdAndLojaId(UUID id, UUID lojaId);
}
