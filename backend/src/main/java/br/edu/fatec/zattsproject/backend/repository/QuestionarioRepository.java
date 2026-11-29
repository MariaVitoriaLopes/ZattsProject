package br.edu.fatec.zattsproject.backend.repository;

import java.util.List;
import br.edu.fatec.zattsproject.backend.model.Questionario;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface QuestionarioRepository extends MongoRepository<Questionario, String> {
    List<Questionario> findByUsuarioId(String usuarioId);

    boolean existsByUsuarioIdAndStatus(String usuarioId, String status);
}