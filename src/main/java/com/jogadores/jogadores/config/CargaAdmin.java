package com.jogadores.jogadores.config;

import com.jogadores.jogadores.model.Jogador;
import com.jogadores.jogadores.repository.JogadorRepository;
import com.jogadores.jogadores.service.CodificadorSenha;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Cria o administrador inicial, já que todo cadastro pela API vira JOGADOR.
 * Os dados vêm de ADMIN_EMAIL e ADMIN_SENHA; sem senha, nada é criado.
 * Se o e-mail já estiver cadastrado, nada é feito.
 */
@Component
public class CargaAdmin implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaAdmin.class);

    private final JogadorRepository jogadorRepository;
    private final CodificadorSenha codificador;
    private final String nome;
    private final String email;
    private final String senha;

    public CargaAdmin(JogadorRepository jogadorRepository,
                      CodificadorSenha codificador,
                      @Value("${admin.nome:Administrador}") String nome,
                      @Value("${admin.email:}") String email,
                      @Value("${admin.senha:}") String senha) {
        this.jogadorRepository = jogadorRepository;
        this.codificador = codificador;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(String... args) {
        if (email.isBlank() || senha.isBlank()) {
            log.warn("ADMIN_EMAIL/ADMIN_SENHA não definidos: nenhum administrador inicial foi criado");
            return;
        }
        if (jogadorRepository.existsByEmail(email)) {
            return;
        }
        jogadorRepository.save(Jogador.criarAdmin(nome, email, senha, codificador));
        log.info("Administrador inicial criado: {}", email);
    }
}
