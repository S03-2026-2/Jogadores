package com.jogadores.jogadores.security;

import com.jogadores.jogadores.model.Papel;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

@Component
public class JwtTokenProvider implements TokenProvider {

    // O "iat" padrão do JWT só guarda segundos. Este claim guarda a emissão em
    // milissegundos, para a revogação por troca de senha não ter janela de 1 s.
    private static final String CLAIM_EMITIDO_EM_MS = "emitidoEmMs";

    private final SecretKey chaveSecreta;
    private final long expiracaoMinutos;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String chaveSecreta,
            @Value("${jwt.expiracao-minutos}") long expiracaoMinutos) {

        this.chaveSecreta = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(chaveSecreta)
        );

        this.expiracaoMinutos = expiracaoMinutos;
    }

    @Override
    public String gerarToken(int jogadorId, Papel papel) {

        Instant agora = Instant.now();

        Instant expiracao =
                agora.plus(expiracaoMinutos, ChronoUnit.MINUTES);

        return Jwts.builder()
                .subject(String.valueOf(jogadorId))
                .claim("papel", papel.name())
                .issuedAt(Date.from(agora))
                .claim(CLAIM_EMITIDO_EM_MS, agora.toEpochMilli())
                .expiration(Date.from(expiracao))
                .signWith(chaveSecreta)
                .compact();
    }

    @Override
    public boolean validarToken(String token) {
        return lerToken(token).isPresent();
    }

    @Override
    public int extrairJogadorId(String token) {

        Claims claims = extrairClaims(token);

        return Integer.parseInt(
                claims.getSubject()
        );
    }

    @Override
    public Papel extrairPapel(String token) {

        Claims claims = extrairClaims(token);

        String papel = claims.get(
                "papel",
                String.class
        );

        return Papel.valueOf(papel);
    }

    @Override
    public LocalDateTime extrairEmitidoEm(String token) {
        Claims claims = extrairClaims(token);

        Long emitidoEmMs = claims.get(CLAIM_EMITIDO_EM_MS, Long.class);

        Instant emitidoEm = emitidoEmMs != null
                ? Instant.ofEpochMilli(emitidoEmMs)
                : claims.getIssuedAt().toInstant();

        return LocalDateTime.ofInstant(emitidoEm, ZoneId.systemDefault());
    }

    private Claims extrairClaims(String token) {

        return Jwts.parser()
                .verifyWith(chaveSecreta)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    @Override
    public Optional<DadosToken> lerToken(String token) {
        try {
            Claims claims = extrairClaims(token);

            int jogadorId = Integer.parseInt(claims.getSubject());
            String papelToken = claims.get("papel", String.class);

            if (jogadorId <= 0 || papelToken == null || claims.getExpiration() == null) {
                return Optional.empty();
            }

            Papel papel = Papel.valueOf(papelToken);
            Long emitidoEmMs = claims.get(CLAIM_EMITIDO_EM_MS, Long.class);

            if (emitidoEmMs == null && claims.getIssuedAt() == null) {
                return Optional.empty();
            }

            Instant emitidoEm = emitidoEmMs != null ? Instant.ofEpochMilli(emitidoEmMs) : claims.getIssuedAt().toInstant();
            LocalDateTime dataEmissao = LocalDateTime.ofInstant(emitidoEm, ZoneId.systemDefault());
            return Optional.of(new DadosToken(jogadorId, papel, dataEmissao));

        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
