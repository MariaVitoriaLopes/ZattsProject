package br.edu.fatec.zattsproject.backend.repository;

import br.edu.fatec.zattsproject.backend.model.ContaEnergia;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ContaEnergiaRepository extends MongoRepository<ContaEnergia, String> {
    List<ContaEnergia> findByUsuarioId(String usuarioId);
}
