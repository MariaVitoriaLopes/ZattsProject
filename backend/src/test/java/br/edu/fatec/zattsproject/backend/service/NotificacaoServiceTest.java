package br.edu.fatec.zattsproject.backend.service;

import br.edu.fatec.zattsproject.backend.model.Configuracao;
import br.edu.fatec.zattsproject.backend.model.Notificacao;
import br.edu.fatec.zattsproject.backend.repository.NotificacaoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificacaoServiceTest {

    private final NotificacaoRepository repository =
            mock(NotificacaoRepository.class);

    private final ConfiguracaoService configuracaoService =
            mock(ConfiguracaoService.class);

    private final NotificacaoService service =
            new NotificacaoService(repository, configuracaoService);

    @Test
    void deveCriarNotificacaoSemConfiguracao() {

        when(configuracaoService.buscarPorUsuario("usuario1"))
                .thenReturn(null);

        when(repository.save(any(Notificacao.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Notificacao resultado = service.criar(
                "usuario1",
                Notificacao.Categoria.ALERTA,
                "Limite atingido",
                "Consumo acima do limite",
                "alerta1"
        );

        assertNotNull(resultado);
        assertEquals("Limite atingido", resultado.getTitulo());
        assertEquals("usuario1", resultado.getUsuarioId());

        verify(repository).save(any(Notificacao.class));
    }

    @ParameterizedTest
    @EnumSource(Notificacao.Categoria.class)
    void naoDeveCriarNotificacaoComCategoriaDesativada(
            Notificacao.Categoria categoria) {

        Configuracao configuracao = mock(Configuracao.class);

        switch (categoria) {
            case GERAIS ->
                    when(configuracao.getNotifGerais()).thenReturn(false);
            case CONTA ->
                    when(configuracao.getNotifConta()).thenReturn(false);
            case ALERTA ->
                    when(configuracao.getNotifAlerta()).thenReturn(false);
            case CONSUMO ->
                    when(configuracao.getNotifConsumo()).thenReturn(false);
            case META ->
                    when(configuracao.getNotifMeta()).thenReturn(false);
        }

        when(configuracaoService.buscarPorUsuario("usuario1"))
                .thenReturn(configuracao);

        Notificacao resultado = service.criar(
                "usuario1",
                categoria,
                "Teste",
                "Mensagem de teste",
                null
        );

        assertNull(resultado);

        verify(repository, never()).save(any(Notificacao.class));
    }

    @Test
    void deveMarcarNotificacaoComoLida() {

        Notificacao notificacao = mock(Notificacao.class);

        when(repository.findByIdAndUsuarioId("notif1", "usuario1"))
                .thenReturn(Optional.of(notificacao));

        assertTrue(
                service.marcarComoLida("notif1", "usuario1")
        );

        verify(notificacao).setLida(true);
        verify(repository).save(notificacao);
    }

    @Test
    void naoDeveMarcarNotificacaoInexistente() {

        when(repository.findByIdAndUsuarioId("notif1", "usuario1"))
                .thenReturn(Optional.empty());

        assertFalse(
                service.marcarComoLida("notif1", "usuario1")
        );

        verify(repository, never()).save(any(Notificacao.class));
    }

    @Test
    void deveMarcarTodasComoLidas() {

        Notificacao primeira = mock(Notificacao.class);
        Notificacao segunda = mock(Notificacao.class);

        List<Notificacao> notificacoes =
                List.of(primeira, segunda);

        when(repository.findByUsuarioIdAndLidaFalse("usuario1"))
                .thenReturn(notificacoes);

        service.marcarTodasComoLidas("usuario1");

        verify(primeira).setLida(true);
        verify(segunda).setLida(true);
        verify(repository).saveAll(notificacoes);
    }

    @Test
    void deveContarNotificacoesNaoLidas() {

        when(repository.countByUsuarioIdAndLidaFalse("usuario1"))
                .thenReturn(3L);

        assertEquals(
                3L,
                service.contarNaoLidas("usuario1")
        );
    }

    @Test
    void deveExcluirTodasNotificacoes() {

        service.excluirTodas("usuario1");

        verify(repository).deleteByUsuarioId("usuario1");
    }
}