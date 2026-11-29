package br.com.armazenagem.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TipoIngredienteTest {

    @Test
    void secoComporta600Quilos() {
        assertThat(TipoIngrediente.SECO.getCapacidadeMaxima()).isEqualByComparingTo("600");
        assertThat(TipoIngrediente.SECO.getUnidade()).isEqualTo(Unidade.KG);
    }

    @Test
    void liquidoComporta500Litros() {
        assertThat(TipoIngrediente.LIQUIDO.getCapacidadeMaxima()).isEqualByComparingTo("500");
        assertThat(TipoIngrediente.LIQUIDO.getUnidade()).isEqualTo(Unidade.L);
    }

    @Test
    void refrigeradoComporta400Quilos() {
        assertThat(TipoIngrediente.REFRIGERADO.getCapacidadeMaxima()).isEqualByComparingTo("400");
        assertThat(TipoIngrediente.REFRIGERADO.getUnidade()).isEqualTo(Unidade.KG);
    }

    @Test
    void existemApenasTresTipos() {
        assertThat(TipoIngrediente.values()).hasSize(3);
    }
}
