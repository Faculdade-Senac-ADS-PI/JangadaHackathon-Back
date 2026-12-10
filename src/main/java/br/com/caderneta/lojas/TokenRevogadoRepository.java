package br.com.caderneta.lojas;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TokenRevogadoRepository extends JpaRepository<TokenRevogado, String> {

    /** Limpeza: tokens que já expiraram não precisam mais ficar na lista. */
    @Modifying
    @Query("delete from TokenRevogado t where t.expiraEm < :limite")
    int apagarExpirados(@Param("limite") Instant limite);
}
