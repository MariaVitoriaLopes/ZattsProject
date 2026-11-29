package br.edu.fatec.zattsproject.backend.repository;

import java.util.List;
import br.edu.fatec.zattsproject.backend.model.ContaEnergia;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ContaEnergiaRepository extends MongoRepository<ContaEnergia, String> {
    List<ContaEnergia> findByUsuarioId(String usuarioId);
}
