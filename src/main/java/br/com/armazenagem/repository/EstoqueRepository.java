package br.com.armazenagem.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Estoque;
import br.com.armazenagem.domain.Ingrediente;

@Repository
public interface EstoqueRepository extends JpaRepository<Estoque, Long> {

    /** Saldos positivos de todos os compartimentos, já com o ingrediente carregado. */
    @Query("""
            select e from Estoque e
            join fetch e.ingrediente i
            where e.quantidade > 0
            order by i.nome
            """)
    List<Estoque> findAllComSaldo();

    /** Saldos positivos de um compartimento, já com o ingrediente carregado. */
    @Query("""
            select e from Estoque e
            join fetch e.ingrediente i
            where e.compartimento = :compartimento and e.quantidade > 0
            order by i.nome
            """)
    List<Estoque> findComSaldoPorCompartimento(@Param("compartimento") Compartimento compartimento);

    Optional<Estoque> findByCompartimentoAndIngrediente(Compartimento compartimento, Ingrediente ingrediente);

    /** Quantidade total armazenada no compartimento; zero se não houver nada. */
    @Query("select coalesce(sum(e.quantidade), 0) from Estoque e where e.compartimento = :compartimento")
    BigDecimal somarQuantidadePorCompartimento(@Param("compartimento") Compartimento compartimento);
}
