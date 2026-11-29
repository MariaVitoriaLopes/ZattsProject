package br.edu.fatec.zattsproject.backend.repository;

import br.edu.fatec.zattsproject.backend.model.Configuracao;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ConfiguracaoRepository extends MongoRepository<Configuracao, String> {
    Optional<Configuracao> findByUsuarioId(String usuarioId);
}