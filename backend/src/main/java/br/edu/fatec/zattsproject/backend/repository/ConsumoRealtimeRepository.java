package br.edu.fatec.zattsproject.backend.repository;

import br.edu.fatec.zattsproject.backend.model.ConsumoRealtime;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ConsumoRealtimeRepository extends MongoRepository<ConsumoRealtime, String> {
    List<ConsumoRealtime> findByUsuarioIdAndDataHoraBetween(String usuarioId, LocalDateTime inicio,
                                                            LocalDateTime fim);

    List<ConsumoRealtime> findByDispositivoIdAndDataHoraBetween(String dispositivoId,
                                                                LocalDateTime inicio,
                                                                LocalDateTime fim);
}