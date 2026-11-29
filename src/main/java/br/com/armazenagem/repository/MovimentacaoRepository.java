package br.com.armazenagem.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import br.com.armazenagem.domain.Movimentacao;

@Repository
public interface MovimentacaoRepository
        extends JpaRepository<Movimentacao, Long>, JpaSpecificationExecutor<Movimentacao> {

    boolean existsByIngredienteId(Long ingredienteId);

    /**
     * Página do histórico já com compartimento e ingrediente carregados na mesma
     * consulta, para não buscar um a um ao montar a resposta.
     */
    @Override
    @EntityGraph(attributePaths = {"compartimento", "ingrediente"})
    Page<Movimentacao> findAll(Specification<Movimentacao> filtros, Pageable paginacao);
}
