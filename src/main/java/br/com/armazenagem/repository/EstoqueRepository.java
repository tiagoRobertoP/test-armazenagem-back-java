package br.com.armazenagem.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Estoque;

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
}
