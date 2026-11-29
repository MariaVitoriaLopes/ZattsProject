package br.edu.fatec.zattsproject.backend.repository;

import br.edu.fatec.zattsproject.backend.model.Previsao;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PrevisaoRepository extends MongoRepository<Previsao, String> {
    List<Previsao> findByUsuarioId(String usuarioId);
}