package br.edu.fatec.zattsproject.backend.repository;

import br.edu.fatec.zattsproject.backend.model.Questionario;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface QuestionarioRepository extends MongoRepository<Questionario, String> {
    List<Questionario> findByUsuarioId(String usuarioId);

    boolean existsByUsuarioIdAndStatus(String usuarioId, String status);
}