package br.edu.fatec.zattsproject.backend.service;

import br.edu.fatec.zattsproject.backend.model.Usuario;
import br.edu.fatec.zattsproject.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutenticacaoServiceTest {

    private final UsuarioRepository repository =
            mock(UsuarioRepository.class);

    private final PasswordEncoder passwordEncoder =
            mock(PasswordEncoder.class);

    private final AutenticacaoService service =
            new AutenticacaoService(
                    repository,
                    passwordEncoder
            );

    @Test
    void deveRejeitarCamposVazios() {
        assertEquals(
                AutenticacaoService.ResultadoCadastro
                        .CAMPOS_OBRIGATORIOS,
                service.cadastrar("", "", "")
        );
    }

    @Test
    void deveRejeitarEmailInvalido() {
        assertEquals(
                AutenticacaoService.ResultadoCadastro
                        .EMAIL_INVALIDO,
                service.cadastrar(
                        "email-invalido",
                        "Senha123!",
                        "Senha123!"
                )
        );
    }

    @Test
    void deveRejeitarSenhasDiferentes() {
        assertEquals(
                AutenticacaoService.ResultadoCadastro
                        .SENHAS_DIFERENTES,
                service.cadastrar(
                        "teste@example.com",
                        "Senha123!",
                        "Outra123!"
                )
        );
    }

    @Test
    void deveRejeitarSenhaFraca() {
        assertEquals(
                AutenticacaoService.ResultadoCadastro
                        .SENHA_INVALIDA,
                service.cadastrar(
                        "teste@example.com",
                        "123",
                        "123"
                )
        );
    }

    @Test
    void deveRejeitarEmailJaCadastrado() {
        when(repository.findByEmail("teste@example.com"))
                .thenReturn(Optional.of(mock(Usuario.class)));

        assertEquals(
                AutenticacaoService.ResultadoCadastro
                        .EMAIL_JA_CADASTRADO,
                service.cadastrar(
                        "teste@example.com",
                        "Senha123!",
                        "Senha123!"
                )
        );

        verify(repository, never()).save(any(Usuario.class));
    }

    @Test
    void deveCadastrarUsuarioComSenhaCodificada() {
        when(repository.findByEmail("teste@example.com"))
                .thenReturn(Optional.empty());

        when(passwordEncoder.encode("Senha123!"))
                .thenReturn("hash-simulado");

        assertEquals(
                AutenticacaoService.ResultadoCadastro.SUCESSO,
                service.cadastrar(
                        "teste@example.com",
                        "Senha123!",
                        "Senha123!"
                )
        );

        ArgumentCaptor<Usuario> captor =
                ArgumentCaptor.forClass(Usuario.class);

        verify(repository).save(captor.capture());

        assertEquals(
                "hash-simulado",
                captor.getValue().getSenha()
        );
    }

    @Test
    void deveAutenticarUsuarioValido() {
        Usuario usuario = Usuario.builder()
                .email("teste@example.com")
                .senha("hash-simulado")
                .build();

        when(repository.findByEmail("teste@example.com"))
                .thenReturn(Optional.of(usuario));

        when(passwordEncoder.matches(
                "Senha123!", "hash-simulado"))
                .thenReturn(true);

        assertEquals(
                AutenticacaoService.ResultadoLogin.SUCESSO,
                service.autenticar(
                        "teste@example.com",
                        "Senha123!"
                )
        );
    }

    @Test
    void deveRejeitarUsuarioInexistente() {
        when(repository.findByEmail("teste@example.com"))
                .thenReturn(Optional.empty());

        assertEquals(
                AutenticacaoService.ResultadoLogin
                        .CREDENCIAIS_INVALIDAS,
                service.autenticar(
                        "teste@example.com",
                        "Senha123!"
                )
        );
    }

    @Test
    void deveRejeitarSenhaIncorreta() {
        Usuario usuario = Usuario.builder()
                .email("teste@example.com")
                .senha("hash-simulado")
                .build();

        when(repository.findByEmail("teste@example.com"))
                .thenReturn(Optional.of(usuario));

        when(passwordEncoder.matches(
                "SenhaErrada!", "hash-simulado"))
                .thenReturn(false);

        assertEquals(
                AutenticacaoService.ResultadoLogin
                        .CREDENCIAIS_INVALIDAS,
                service.autenticar(
                        "teste@example.com",
                        "SenhaErrada!"
                )
        );
    }
}