package com.jogadores.jogadores;

import com.jogadores.jogadores.model.Papel;
import com.jogadores.jogadores.repository.JogadorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class JogadoresApplicationTests {

	@Autowired
	private JogadorRepository jogadorRepository;

	@Test
	void contextLoads() {
	}

	@Test
	void criaAdministradorInicialNaSubida() {
		var admin = jogadorRepository.findByEmail("admin@teste.local").orElseThrow();
		assertEquals(Papel.ADMIN, admin.getPapel());
	}

}
