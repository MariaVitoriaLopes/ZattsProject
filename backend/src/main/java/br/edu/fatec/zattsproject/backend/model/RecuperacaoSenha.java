package br.edu.fatec.zattsproject.backend.model;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "recuperacoes_senha")
public class RecuperacaoSenha {
    @Id
    private String id;
    private String usuarioId;
    private String tokenHash;
    private Instant expiraEm;
}
