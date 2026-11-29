package br.com.armazenagem.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.armazenagem.config.ArmazemProperties;
import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Estoque;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.dto.CompartimentoResponse;
import br.com.armazenagem.dto.ItemEstoqueResponse;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.repository.CompartimentoRepository;
import br.com.armazenagem.repository.EstoqueRepository;

@Service
public class CompartimentoService {

    /** Casas decimais das quantidades, igual à coluna DECIMAL(10,3). */
    private static final int ESCALA = 3;

    private final CompartimentoRepository compartimentoRepository;
    private final EstoqueRepository estoqueRepository;
    private final ArmazemProperties propriedades;
    private final Clock clock;

    public CompartimentoService(CompartimentoRepository compartimentoRepository,
            EstoqueRepository estoqueRepository, ArmazemProperties propriedades, Clock clock) {
        this.compartimentoRepository = compartimentoRepository;
        this.estoqueRepository = estoqueRepository;
        this.propriedades = propriedades;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CompartimentoResponse> listar() {
        Map<Long, List<Estoque>> saldosPorCompartimento = estoqueRepository.findAllComSaldo().stream()
                .collect(Collectors.groupingBy(estoque -> estoque.getCompartimento().getId()));

        return compartimentoRepository.findAllByOrderByCodigoAsc().stream()
                .map(compartimento -> montar(compartimento,
                        saldosPorCompartimento.getOrDefault(compartimento.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public CompartimentoResponse buscar(String codigo) {
        Compartimento compartimento = compartimentoRepository
                .findByCodigo(codigo.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NaoEncontradoException(
                        "Compartimento '%s' não encontrado. Os compartimentos são C1, C2, C3, C4 e C5."
                                .formatted(codigo)));

        return montar(compartimento, estoqueRepository.findComSaldoPorCompartimento(compartimento));
    }

    private CompartimentoResponse montar(Compartimento compartimento, List<Estoque> saldos) {
        BigDecimal ocupada = saldos.stream()
                .map(Estoque::getQuantidade)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(ESCALA);
        boolean vazio = ocupada.signum() == 0;

        LocalDate trocaLiberadaEm = vazio ? diaDaLiberacao(compartimento) : null;

        // Vazio e sem bloqueio pendente: o tipo guardado no banco já não vale,
        // e o compartimento é apresentado como livre.
        TipoIngrediente tipo = vazio && trocaLiberadaEm == null ? null : compartimento.getTipoAtual();

        BigDecimal capacidade = tipo == null ? null : tipo.getCapacidadeMaxima().setScale(ESCALA);
        BigDecimal disponivel = tipo == null ? null : capacidade.subtract(ocupada);

        return new CompartimentoResponse(
                compartimento.getCodigo(),
                tipo,
                tipo == null ? null : tipo.getUnidade(),
                capacidade,
                ocupada,
                disponivel,
                vazio,
                trocaLiberadaEm,
                saldos.stream().map(ItemEstoqueResponse::de).toList());
    }

    /**
     * Um compartimento que armazenou um tipo hoje só aceita outro tipo amanhã.
     * Devolve esse "amanhã" se a última movimentação foi hoje, ou {@code null}
     * se o compartimento nunca foi usado ou já está liberado.
     */
    private LocalDate diaDaLiberacao(Compartimento compartimento) {
        if (compartimento.getTipoAtual() == null || compartimento.getUltimaMovimentacaoEm() == null) {
            return null;
        }
        LocalDate hoje = LocalDate.now(clock.withZone(propriedades.zona()));
        LocalDate diaDaUltimaMovimentacao = compartimento.getUltimaMovimentacaoEm()
                .atZone(propriedades.zona())
                .toLocalDate();

        return diaDaUltimaMovimentacao.isBefore(hoje) ? null : diaDaUltimaMovimentacao.plusDays(1);
    }
}
