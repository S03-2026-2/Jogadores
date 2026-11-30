package com.jogadores.jogadores.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

/**
 * Rotas públicas: SPA (arquivos estáticos), cadastro, login, validação de token e documentação.
 * Todas as outras exigem um JWT válido; sem ele, a resposta é 401.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filtros(
            HttpSecurity http,
            FiltroAutenticacao filtroAutenticacao) throws Exception {

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(HttpMethod.POST, "/jogadores", "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/validar").permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/app.js", "/style.css").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**", "/error").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(filtroAutenticacao, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public FilterRegistrationBean<FiltroAutenticacao> registroFiltroAutenticacao(FiltroAutenticacao filtro) {

        FilterRegistrationBean<FiltroAutenticacao> registro = new FilterRegistrationBean<>(filtro);

        registro.setEnabled(false);
        return registro;
    }
}
