package br.com.armazenagem.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UnidadeTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "KG | 350.000 | 350 kg",
            "KG | 600     | 600 kg",
            "KG | 12.500  | 12,5 kg",
            "KG | 0.001   | 0,001 kg",
            "KG | 0.000   | 0 kg",
            "L  | 500.000 | 500 L",
            "L  | 99.990  | 99,99 L",
    })
    void formataSemZerosADireitaEComVirgula(Unidade unidade, String quantidade, String esperado) {
        assertThat(unidade.formatar(new BigDecimal(quantidade))).isEqualTo(esperado);
    }
}
