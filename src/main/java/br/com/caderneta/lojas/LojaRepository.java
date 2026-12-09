package br.com.caderneta.lojas;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LojaRepository extends JpaRepository<Loja, UUID> {

    Optional<Loja> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);
}
