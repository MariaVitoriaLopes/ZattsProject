package br.edu.fatec.zattsproject.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class CalculadoraTarifaServiceTest {

    private final CalculadoraTarifaService service =
            new CalculadoraTarifaService();

    @Test
    void deveCalcularCustoDireto() {
        assertEquals(
                65.00,
                service.calcularCustoDiretoAFerroEFogo(100),
                0.001
        );
    }

    @Test
    void deveRetornarZeroParaConsumoInvalido() {
        assertEquals(0.0,
                service.calcularCustoDiretoAFerroEFogo(0));

        assertEquals(0.0,
                service.calcularCustoDiretoAFerroEFogo(-10));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0.00",
            "50, 6.80",
            "51, 12.50",
            "100, 12.50",
            "101, 19.90",
            "200, 19.90",
            "201, 28.40"
    })
    void deveCalcularCipPorFaixa(
            double consumo,
            double valorEsperado) {

        assertEquals(
                valorEsperado,
                service.calcularCipPraiaGrande(consumo),
                0.001
        );
    }

    @Test
    void deveCalcularEstimativaComBandeiraVerde() {
        double resultado =
                service.calcularEstimativaOficialContaMensal(
                        100,
                        CalculadoraTarifaService
                                .BandeiraTarifaria.VERDE
                );

        assertEquals(100.50, resultado, 0.001);
    }

    @Test
    void deveCalcularEstimativaComBandeiraAmarela() {
        double resultado =
                service.calcularEstimativaOficialContaMensal(
                        100,
                        CalculadoraTarifaService
                                .BandeiraTarifaria.AMARELA
                );

        assertEquals(103.051913, resultado, 0.001);
    }

    @Test
    void deveUtilizarTarifaPersonalizada() {
        double resultado =
                service.calcularEstimativaOficialContaMensal(
                        100,
                        1.20,
                        CalculadoraTarifaService
                                .BandeiraTarifaria.VERDE
                );

        assertEquals(132.50, resultado, 0.001);
    }

    @Test
    void deveRetornarZeroNaEstimativaSemConsumo() {
        assertEquals(
                0.0,
                service.calcularEstimativaOficialContaMensal(
                        0,
                        CalculadoraTarifaService
                                .BandeiraTarifaria.VERDE
                )
        );
    }
}