package br.com.armazenagem.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.dto.IngredienteRequest;
import br.com.armazenagem.dto.IngredienteResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.repository.IngredienteRepository;
import br.com.armazenagem.repository.IngredienteSpecs;
import br.com.armazenagem.repository.MovimentacaoRepository;

@Service
public class IngredienteService {

    private final IngredienteRepository ingredienteRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final Clock clock;

    public IngredienteService(IngredienteRepository ingredienteRepository,
            MovimentacaoRepository movimentacaoRepository, Clock clock) {
        this.ingredienteRepository = ingredienteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.clock = clock;
    }

    @Transactional
    public IngredienteResponse cadastrar(IngredienteRequest request) {
        String nome = request.nome().strip();
        if (ingredienteRepository.existsByNomeIgnoreCase(nome)) {
            throw duplicado(nome);
        }
        Ingrediente novo = new Ingrediente(nome, request.tipo(), agora());
        return IngredienteResponse.de(salvar(novo));
    }

    @Transactional(readOnly = true)
    public List<IngredienteResponse> listar(String nome, TipoIngrediente tipo) {
        List<Specification<Ingrediente>> filtros = new ArrayList<>();
        if (nome != null && !nome.isBlank()) {
            filtros.add(IngredienteSpecs.nomeContem(nome.strip()));
        }
        if (tipo != null) {
            filtros.add(IngredienteSpecs.doTipo(tipo));
        }
        return ingredienteRepository.findAll(Specification.allOf(filtros), Sort.by("nome")).stream()
                .map(IngredienteResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public IngredienteResponse buscar(Long id) {
        return IngredienteResponse.de(buscarEntidade(id));
    }

    @Transactional
    public IngredienteResponse alterar(Long id, IngredienteRequest request) {
        Ingrediente ingrediente = buscarEntidade(id);
        String nome = request.nome().strip();

        if (ingredienteRepository.existsByNomeIgnoreCaseAndIdNot(nome, id)) {
            throw duplicado(nome);
        }
        // O histórico guarda o tipo de cada movimentação; trocar o tipo de um
        // ingrediente já movimentado deixaria estoque e histórico incoerentes.
        if (request.tipo() != ingrediente.getTipo() && movimentacaoRepository.existsByIngredienteId(id)) {
            throw new RegraDeNegocioException(HttpStatus.CONFLICT, CodigoErro.INGREDIENTE_EM_USO,
                    "O tipo de '%s' não pode ser alterado porque o ingrediente já tem movimentações."
                            .formatted(ingrediente.getNome()));
        }

        ingrediente.alterar(nome, request.tipo(), agora());
        return IngredienteResponse.de(salvar(ingrediente));
    }

    @Transactional
    public void excluir(Long id) {
        Ingrediente ingrediente = buscarEntidade(id);
        if (movimentacaoRepository.existsByIngredienteId(id)) {
            throw new RegraDeNegocioException(HttpStatus.CONFLICT, CodigoErro.INGREDIENTE_EM_USO,
                    "'%s' não pode ser excluído porque já tem movimentações."
                            .formatted(ingrediente.getNome()));
        }
        ingredienteRepository.delete(ingrediente);
    }

    private Ingrediente buscarEntidade(Long id) {
        return ingredienteRepository.findById(id)
                .orElseThrow(() -> new NaoEncontradoException("Ingrediente %d não encontrado.".formatted(id)));
    }

    /**
     * Grava e força o envio ao banco. A restrição de unicidade do nome é a
     * garantia final contra dois cadastros simultâneos com o mesmo nome.
     */
    private Ingrediente salvar(Ingrediente ingrediente) {
        try {
            return ingredienteRepository.saveAndFlush(ingrediente);
        } catch (DataIntegrityViolationException e) {
            throw duplicado(ingrediente.getNome());
        }
    }

    private static RegraDeNegocioException duplicado(String nome) {
        return new RegraDeNegocioException(HttpStatus.CONFLICT, CodigoErro.INGREDIENTE_DUPLICADO,
                "Já existe um ingrediente com o nome '%s'.".formatted(nome));
    }

    /** O banco guarda microssegundos; truncar aqui mantém a resposta igual ao que foi gravado. */
    private Instant agora() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
