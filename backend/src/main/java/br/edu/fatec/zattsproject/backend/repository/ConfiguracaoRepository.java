package br.edu.fatec.zattsproject.backend.repository;

import java.util.Optional;
import br.edu.fatec.zattsproject.backend.model.Configuracao;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ConfiguracaoRepository extends MongoRepository<Configuracao, String> {
    Optional<Configuracao> findByUsuarioId(String usuarioId);
}