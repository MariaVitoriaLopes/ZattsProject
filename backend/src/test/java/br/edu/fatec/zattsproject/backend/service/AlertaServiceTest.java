package br.edu.fatec.zattsproject.backend.service;

import br.edu.fatec.zattsproject.backend.model.Alerta;
import br.edu.fatec.zattsproject.backend.repository.AlertaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlertaServiceTest {

    private final AlertaRepository repository =
            mock(AlertaRepository.class);

    private final AlertaService service =
            new AlertaService(repository);

    private Alerta criarAlertaValido() {

        Alerta alerta = mock(Alerta.class);

        when(alerta.getUsuarioId()).thenReturn("usuario1");
        when(alerta.getNome()).thenReturn("Alerta de consumo");
        when(alerta.getTipo()).thenReturn("CONSUMO");
        when(alerta.getValorLimite()).thenReturn(100.0);
        when(alerta.getPercentualLimite()).thenReturn(null);

        return alerta;
    }

    @Test
    void deveRejeitarAlertaNulo() {

        assertEquals(
                AlertaService.ResultadoAlerta.CAMPOS_OBRIGATORIOS,
                service.cadastrar(null)
        );
    }

    @Test
    void deveRejeitarAlertaSemNome() {

        Alerta alerta = criarAlertaValido();

        when(alerta.getNome()).thenReturn("");

        assertEquals(
                AlertaService.ResultadoAlerta.CAMPOS_OBRIGATORIOS,
                service.cadastrar(alerta)
        );
    }

    @Test
    void deveRejeitarAlertaSemLimite() {

        Alerta alerta = criarAlertaValido();

        when(alerta.getValorLimite()).thenReturn(null);
        when(alerta.getPercentualLimite()).thenReturn(null);

        assertEquals(
                AlertaService.ResultadoAlerta.LIMITE_INVALIDO,
                service.cadastrar(alerta)
        );
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, -50})
    void deveRejeitarLimiteInvalido(double limite) {

        Alerta alerta = criarAlertaValido();

        when(alerta.getValorLimite()).thenReturn(limite);

        assertEquals(
                AlertaService.ResultadoAlerta.LIMITE_INVALIDO,
                service.cadastrar(alerta)
        );

        verify(repository, never()).save(any(Alerta.class));
    }

    @Test
    void deveCadastrarAlertaValido() {

        Alerta alerta = criarAlertaValido();

        assertEquals(
                AlertaService.ResultadoAlerta.SUCESSO,
                service.cadastrar(alerta)
        );

        verify(repository).save(alerta);
    }

    @Test
    void deveAtivarAlerta() {

        Alerta alerta = criarAlertaValido();

        when(alerta.getAtivo()).thenReturn(false);

        when(repository.findByIdAndUsuarioId("alerta1", "usuario1"))
                .thenReturn(Optional.of(alerta));

        assertEquals(
                AlertaService.ResultadoAlerta.SUCESSO,
                service.ativar("alerta1", "usuario1", true)
        );

        verify(alerta).setAtivo(true);
        verify(alerta).setUltimoDisparoEm(null);
        verify(repository).save(alerta);
    }

    @Test
    void deveDesativarAlerta() {

        Alerta alerta = criarAlertaValido();

        when(alerta.getAtivo()).thenReturn(true);

        when(repository.findByIdAndUsuarioId("alerta1", "usuario1"))
                .thenReturn(Optional.of(alerta));

        assertEquals(
                AlertaService.ResultadoAlerta.SUCESSO,
                service.ativar("alerta1", "usuario1", false)
        );

        verify(alerta).setAtivo(false);
        verify(repository).save(alerta);
    }

    @Test
    void deveExcluirAlertaExistente() {

        Alerta alerta = criarAlertaValido();

        when(repository.findByIdAndUsuarioId("alerta1", "usuario1"))
                .thenReturn(Optional.of(alerta));

        assertEquals(
                AlertaService.ResultadoAlerta.SUCESSO,
                service.excluir("alerta1", "usuario1")
        );

        verify(repository).delete(alerta);
    }

    @Test
    void naoDeveExcluirAlertaInexistente() {

        when(repository.findByIdAndUsuarioId("alerta1", "usuario1"))
                .thenReturn(Optional.empty());

        assertEquals(
                AlertaService.ResultadoAlerta.NAO_ENCONTRADO,
                service.excluir("alerta1", "usuario1")
        );

        verify(repository, never()).delete(any(Alerta.class));
    }

    @Test
    void naoDeveAtualizarAlertaInexistente() {

        when(repository.findByIdAndUsuarioId("alerta1", "usuario1"))
                .thenReturn(Optional.empty());

        assertEquals(
                AlertaService.ResultadoAlerta.NAO_ENCONTRADO,
                service.atualizar(
                        "alerta1",
                        "usuario1",
                        criarAlertaValido()
                )
        );
    }
}