package br.com.armazenagem.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.armazenagem.domain.Compartimento;
import jakarta.persistence.LockModeType;

@Repository
public interface CompartimentoRepository extends JpaRepository<Compartimento, Long> {

    Optional<Compartimento> findByCodigo(String codigo);

    List<Compartimento> findAllByOrderByCodigoAsc();

    /**
     * Carrega o compartimento bloqueando a linha até o fim da transação
     * ({@code SELECT ... FOR UPDATE}). Movimentações simultâneas no mesmo
     * compartimento passam uma de cada vez, e cada uma valida a capacidade
     * já enxergando o resultado da anterior.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Compartimento c where c.codigo = :codigo")
    Optional<Compartimento> findByCodigoParaAtualizacao(@Param("codigo") String codigo);
}
