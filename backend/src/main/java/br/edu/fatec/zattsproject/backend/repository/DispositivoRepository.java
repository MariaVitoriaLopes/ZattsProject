package br.edu.fatec.zattsproject.backend.repository;

import br.edu.fatec.zattsproject.backend.model.Dispositivo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DispositivoRepository extends MongoRepository<Dispositivo, String> {
    Optional<Dispositivo> findByMacAddress(String macAddress);

    List<Dispositivo> findByUsuarioId(String usuarioId);
}