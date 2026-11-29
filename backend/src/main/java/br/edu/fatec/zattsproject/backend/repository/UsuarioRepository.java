package br.edu.fatec.zattsproject.backend.repository;

import java.util.Optional;
import br.edu.fatec.zattsproject.backend.model.Usuario;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UsuarioRepository extends MongoRepository<Usuario, String> {
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmailAndIdNot(String email, String id);
}
