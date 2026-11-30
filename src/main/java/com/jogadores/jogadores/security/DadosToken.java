package com.jogadores.jogadores.security;

import com.jogadores.jogadores.model.Papel;
import java.time.LocalDateTime;

public record DadosToken(
        int jogadorId,
        Papel papel,
        LocalDateTime emitidoEm
) {
}
