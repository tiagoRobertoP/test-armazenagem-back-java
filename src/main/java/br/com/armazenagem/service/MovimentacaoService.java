package br.com.armazenagem.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.armazenagem.config.RelogioDoArmazem;
import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Estoque;
import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.Movimentacao;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.MovimentacaoRequest;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.repository.CompartimentoRepository;
import br.com.armazenagem.repository.EstoqueRepository;
import br.com.armazenagem.repository.IngredienteRepository;
import br.com.armazenagem.repository.MovimentacaoRepository;

/**
 * Único ponto do sistema que altera o estoque.
 *
 * <p>Saldo, estado do compartimento e histórico são gravados na mesma
 * transação: se qualquer um falhar, nada é gravado. É isso que garante que não
 * existe entrada ou saída sem histórico.
 */
@Service
public class MovimentacaoService {

    private static final Logger log = LoggerFactory.getLogger(MovimentacaoService.class);

    /** Casas decimais das quantidades, igual à coluna DECIMAL(10,3). */
    private static final int ESCALA = 3;

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CompartimentoRepository compartimentoRepository;
    private final IngredienteRepository ingredienteRepository;
    private final EstoqueRepository estoqueRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final RelogioDoArmazem relogio;

    public MovimentacaoService(CompartimentoRepository compartimentoRepository,
            IngredienteRepository ingredienteRepository, EstoqueRepository estoqueRepository,
            MovimentacaoRepository movimentacaoRepository, RelogioDoArmazem relogio) {
        this.compartimentoRepository = compartimentoRepository;
        this.ingredienteRepository = ingredienteRepository;
        this.estoqueRepository = estoqueRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.relogio = relogio;
    }

    @Transactional
    public MovimentacaoResponse registrar(MovimentacaoRequest request) {
        // O bloqueio do compartimento vem primeiro: a partir daqui, nenhuma outra
        // movimentação neste compartimento avança até esta terminar.
        String codigo = request.compartimento().strip().toUpperCase(Locale.ROOT);
        Compartimento compartimento = compartimentoRepository.findByCodigoParaAtualizacao(codigo)
                .orElseThrow(() -> NaoEncontradoException.compartimento(request.compartimento()));
        Ingrediente ingrediente = ingredienteRepository.findById(request.ingredienteId())
                .orElseThrow(() -> NaoEncontradoException.ingrediente(request.ingredienteId()));

        BigDecimal quantidade = request.quantidade().setScale(ESCALA);
        Instant agora = relogio.agora();

        if (request.tipoOperacao() == TipoOperacao.ENTRADA) {
            darEntrada(compartimento, ingrediente, quantidade, agora);
        } else {
            darSaida(compartimento, ingrediente, quantidade, agora);
        }
        compartimentoRepository.save(compartimento);

        Movimentacao movimentacao = movimentacaoRepository.save(new Movimentacao(
                agora, request.tipoOperacao(), quantidade, request.responsavel().strip(),
                compartimento, ingrediente));

        log.info("Movimentação {} registrada: {} de {} de {} em {}, por {}",
                movimentacao.getId(), movimentacao.getTipoOperacao(),
                movimentacao.getUnidade().formatar(quantidade), ingrediente.getNome(),
                compartimento.getCodigo(), movimentacao.getResponsavel());
        return MovimentacaoResponse.de(movimentacao);
    }

    private void darEntrada(Compartimento compartimento, Ingrediente ingrediente, BigDecimal quantidade,
            Instant agora) {
        TipoIngrediente tipo = ingrediente.getTipo();
        BigDecimal ocupado = estoqueRepository.somarQuantidadePorCompartimento(compartimento);

        validarTipo(compartimento, tipo, ocupado);
        validarCapacidade(compartimento, tipo, ocupado, quantidade);

        Estoque estoque = estoqueRepository.findByCompartimentoAndIngrediente(compartimento, ingrediente)
                .orElseGet(() -> new Estoque(compartimento, ingrediente, BigDecimal.ZERO.setScale(ESCALA)));
        estoque.adicionar(quantidade);
        estoqueRepository.save(estoque);

        compartimento.registrarMovimentacao(tipo, agora);
    }

    private void darSaida(Compartimento compartimento, Ingrediente ingrediente, BigDecimal quantidade,
            Instant agora) {
        Optional<Estoque> estoque = estoqueRepository.findByCompartimentoAndIngrediente(compartimento, ingrediente);
        BigDecimal saldo = estoque.map(Estoque::getQuantidade).orElse(BigDecimal.ZERO);

        if (quantidade.compareTo(saldo) > 0) {
            throw estoqueInsuficiente(compartimento, ingrediente, saldo, quantidade);
        }

        Estoque comSaldo = estoque.orElseThrow();
        comSaldo.retirar(quantidade);
        estoqueRepository.save(comSaldo);

        // O tipo é mantido mesmo que o compartimento esvazie: é o que permite
        // recusar outro tipo até o dia seguinte.
        compartimento.registrarMovimentacao(compartimento.getTipoAtual(), agora);
    }

    /** Um compartimento não mistura tipos, e só troca de tipo vazio e no dia seguinte. */
    private void validarTipo(Compartimento compartimento, TipoIngrediente tipo, BigDecimal ocupado) {
        TipoIngrediente tipoAtual = compartimento.getTipoAtual();
        if (tipoAtual == null || tipoAtual == tipo) {
            return;
        }
        if (ocupado.signum() > 0) {
            throw recusa(CodigoErro.TIPO_INCOMPATIVEL,
                    "O compartimento %s está armazenando ingredientes %s e não pode receber um ingrediente %s."
                            .formatted(compartimento.getCodigo(), tipoAtual.getDescricaoPlural(),
                                    tipo.getDescricao()));
        }
        LocalDate liberacao = compartimento.diaDaLiberacao(relogio.hoje(), relogio.zona());
        if (liberacao != null) {
            throw recusa(CodigoErro.TROCA_DE_TIPO_NO_MESMO_DIA,
                    "O compartimento %s armazenou ingredientes %s hoje e só pode receber outro tipo a partir de %s."
                            .formatted(compartimento.getCodigo(), tipoAtual.getDescricaoPlural(),
                                    liberacao.format(DIA)));
        }
    }

    private void validarCapacidade(Compartimento compartimento, TipoIngrediente tipo, BigDecimal ocupado,
            BigDecimal quantidade) {
        BigDecimal livre = tipo.getCapacidadeMaxima().subtract(ocupado);
        if (quantidade.compareTo(livre) > 0) {
            Unidade unidade = tipo.getUnidade();
            throw recusa(CodigoErro.CAPACIDADE_EXCEDIDA,
                    "O compartimento %s comporta %s de ingredientes %s e tem %s livres; a entrada de %s não cabe."
                            .formatted(compartimento.getCodigo(), unidade.formatar(tipo.getCapacidadeMaxima()),
                                    tipo.getDescricaoPlural(), unidade.formatar(livre),
                                    unidade.formatar(quantidade)));
        }
    }

    private static RegraDeNegocioException estoqueInsuficiente(Compartimento compartimento,
            Ingrediente ingrediente, BigDecimal saldo, BigDecimal quantidade) {
        Unidade unidade = ingrediente.getTipo().getUnidade();
        if (saldo.signum() == 0) {
            return recusa(CodigoErro.ESTOQUE_INSUFICIENTE,
                    "O compartimento %s não tem %s em estoque; não é possível retirar %s."
                            .formatted(compartimento.getCodigo(), ingrediente.getNome(),
                                    unidade.formatar(quantidade)));
        }
        return recusa(CodigoErro.ESTOQUE_INSUFICIENTE,
                "O compartimento %s tem %s de %s; não é possível retirar %s."
                        .formatted(compartimento.getCodigo(), unidade.formatar(saldo), ingrediente.getNome(),
                                unidade.formatar(quantidade)));
    }

    /** As recusas por regra de armazenamento são sempre 400, como pede o enunciado. */
    private static RegraDeNegocioException recusa(CodigoErro codigo, String mensagem) {
        return new RegraDeNegocioException(HttpStatus.BAD_REQUEST, codigo, mensagem);
    }
}
