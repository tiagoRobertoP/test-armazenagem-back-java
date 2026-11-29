package br.com.armazenagem.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import br.com.armazenagem.domain.Ingrediente;

@Repository
public interface IngredienteRepository
        extends JpaRepository<Ingrediente, Long>, JpaSpecificationExecutor<Ingrediente> {

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);
}
