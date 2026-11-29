package br.edu.fatec.zattsproject.backend.repository;

import java.util.List;
import br.edu.fatec.zattsproject.backend.model.Previsao;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PrevisaoRepository extends MongoRepository<Previsao, String> {
    List<Previsao> findByUsuarioId(String usuarioId);
}