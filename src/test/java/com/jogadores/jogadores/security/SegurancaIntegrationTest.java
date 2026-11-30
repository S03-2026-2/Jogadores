package com.jogadores.jogadores.security;

import com.jayway.jsonpath.JsonPath;
import com.jogadores.jogadores.model.Jogador;
import com.jogadores.jogadores.model.Papel;
import com.jogadores.jogadores.repository.JogadorRepository;
import com.jogadores.jogadores.service.CodificadorSenha;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:seguranca")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SegurancaIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JogadorRepository jogadorRepository;

    @Autowired
    private CodificadorSenha codificadorSenha;

    @Value("${jwt.secret}")
    private String chaveJwt;

    private Jogador jogador;
    private Jogador outroJogador;

    private static final String SENHA = "senha123";

    @BeforeEach
    void configurar() {
        jogador = jogadorRepository.save(
                new Jogador(
                        "Jogador Teste",
                        UUID.randomUUID() + "@teste.local",
                        SENHA,
                        codificadorSenha
                )
        );

        outroJogador = jogadorRepository.save(
                new Jogador(
                        "Outro Jogador",
                        UUID.randomUUID() + "@teste.local",
                        SENHA,
                        codificadorSenha
                )
        );
    }

    @Test
    void rotaProtegidaSemTokenRetorna401() throws Exception {
        mockMvc.perform(get("/jogadores"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInvalidoRetorna401() throws Exception {
        mockMvc.perform(get("/jogadores")
                        .header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenExpiradoRetorna401() throws Exception {
        JwtTokenProvider providerExpirado =
                new JwtTokenProvider(chaveJwt, -1);

        String token = providerExpirado.gerarToken(
                jogador.getId(), Papel.JOGADOR
        );

        mockMvc.perform(get("/jogadores/" + jogador.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jogadorPodeConsultarPropriosDados() throws Exception {
        String token = login(jogador.getEmail(), SENHA);

        mockMvc.perform(get("/jogadores/" + jogador.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jogador.getId()))
                .andExpect(jsonPath("$.papel").value("JOGADOR"));
    }

    @Test
    void jogadorNaoPodeConsultarOutroJogador() throws Exception {
        String token = login(jogador.getEmail(), SENHA);

        mockMvc.perform(get("/jogadores/" + outroJogador.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void jogadorNaoPodeListarJogadores() throws Exception {
        String token = login(jogador.getEmail(), SENHA);

        mockMvc.perform(get("/jogadores")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPodeListarJogadores() throws Exception {
        String token = login(
                "admin@teste.local", "senha-de-teste"
        );

        mockMvc.perform(get("/jogadores")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void adminPodeConsultarOutroJogador() throws Exception {
        String token = login(
                "admin@teste.local", "senha-de-teste"
        );

        mockMvc.perform(get("/jogadores/" + jogador.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(jogador.getId()));
    }

    @Test
    void trocaDeSenhaRevogaTokenAnterior() throws Exception {
        String token = login(jogador.getEmail(), SENHA);

        alterarSenha(token);

        mockMvc.perform(get("/jogadores/" + jogador.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/auth/validar")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valido").value(false));
    }

    @Test
    void novaSenhaPermiteLoginESenhaAntigaNao() throws Exception {
        String token = login(jogador.getEmail(), SENHA);

        alterarSenha(token);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "senha": "%s"
                                }
                                """.formatted(jogador.getEmail(), SENHA)))
                .andExpect(status().isUnauthorized());

        String novoToken = login(
                jogador.getEmail(), "novaSenha123"
        );

        mockMvc.perform(get("/jogadores/" + jogador.getId())
                        .header("Authorization", "Bearer " + novoToken))
                .andExpect(status().isOk());
    }

    private void alterarSenha(String token) throws Exception {
        mockMvc.perform(put("/auth/senha")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "senhaAtual": "senha123",
                                    "novaSenha": "novaSenha123"
                                }
                                """))
                .andExpect(status().isNoContent());
    }

    private String login(String email, String senha) throws Exception {
        String resposta = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s",
                                    "senha": "%s"
                                }
                                """.formatted(email, senha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return JsonPath.read(resposta, "$.token");
    }

    @Test
    void autorizacaoNegaAdminRedefinirSenhaDeOutro()
        throws Exception {

        String token = login(
            "admin@teste.local", "senha-de-teste"
        );

        mockMvc.perform(post("/autorizacoes/verificar")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "acao": "REDEFINIR_SENHA",
                    "jogadorIdAlvo": %d
                }
            """.formatted(jogador.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permitida").value(false));
    }

    @Test
    void swaggerDeveSerPublico() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
            .andExpect(status().is3xxRedirection());
    }

    @Test
    void documentacaoApiDeveSerPublica() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk());
    }

    @Test
    void validacaoSemTokenDeveRetornarInvalido()
        throws Exception {

        mockMvc.perform(get("/auth/validar"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.valido").value(false));
    }

    @Test
    void redefinirSenhaSemTokenRetorna401()
        throws Exception {

        mockMvc.perform(put("/auth/senha")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                    "senhaAtual": "senha123",
                    "novaSenha": "novaSenha123"
                }
            """))
            .andExpect(status().isUnauthorized());
    }
}
