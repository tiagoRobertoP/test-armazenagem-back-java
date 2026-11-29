package br.com.armazenagem.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import br.com.armazenagem.domain.Compartimento;

@Repository
public interface CompartimentoRepository extends JpaRepository<Compartimento, Long> {

    Optional<Compartimento> findByCodigo(String codigo);

    List<Compartimento> findAllByOrderByCodigoAsc();
}
