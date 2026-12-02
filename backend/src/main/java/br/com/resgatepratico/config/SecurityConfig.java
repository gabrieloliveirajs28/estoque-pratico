package br.com.resgatepratico.config;

import java.util.Locale;
import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfFilter;

import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.UsuarioRepository;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarioRepository) {
        return emailInformado -> {
            String email = emailInformado.trim().toLowerCase(Locale.ROOT);
            Usuario usuario = usuarioRepository.findByEmail(email)
                    .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado."));

            return new UsuarioAutenticado(usuario);
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, UsuarioRepository usuarios) throws Exception {
        // Antes do CSRF: sessão revogada retorna 401 também em operações de escrita.
        http.addFilterBefore(new VerificarSessaoFilter(usuarios), CsrfFilter.class);
        http.authorizeHttpRequests(autorizacao -> autorizacao
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/", "/index.html", "/assets/**").permitAll()
                .requestMatchers("/api/health", "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/dashboard").hasAnyRole("GERENTE", "FUNCIONARIO")
                .requestMatchers("/api/emprestimos", "/api/emprestimos/**").hasAnyRole("GERENTE", "FUNCIONARIO")
                .requestMatchers("/api/usuarios", "/api/usuarios/**").hasRole("GERENTE")
                .requestMatchers(HttpMethod.POST, "/api/movimentacoes/saida").hasAnyRole("GERENTE", "FUNCIONARIO")
                .requestMatchers(HttpMethod.GET, "/api/movimentacoes/saidas").hasAnyRole("GERENTE", "FUNCIONARIO")
                .requestMatchers("/api/movimentacoes", "/api/movimentacoes/**").hasRole("GERENTE")
                .requestMatchers(HttpMethod.GET, "/api/itens", "/api/itens/**")
                    .hasAnyRole("GERENTE", "FUNCIONARIO")
                .requestMatchers("/api/itens", "/api/itens/**").hasRole("GERENTE")
                .anyRequest().authenticated()
        );

        http.formLogin(formulario -> formulario
                .loginProcessingUrl("/api/auth/login")
                .usernameParameter("email")
                .successHandler((requisicao, resposta, autenticacao) ->
                        resposta.setStatus(HttpStatus.NO_CONTENT.value()))
                .failureHandler((requisicao, resposta, erro) ->
                        resposta.sendError(HttpStatus.UNAUTHORIZED.value(), "Credenciais inválidas."))
                .permitAll()
        );

        http.logout(saida -> saida
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((requisicao, resposta, autenticacao) ->
                        resposta.setStatus(HttpStatus.NO_CONTENT.value()))
        );

        http.exceptionHandling(erros -> erros
                .authenticationEntryPoint((requisicao, resposta, erro) ->
                        resposta.sendError(HttpStatus.UNAUTHORIZED.value()))
                .accessDeniedHandler((requisicao, resposta, erro) ->
                        resposta.sendError(HttpStatus.FORBIDDEN.value()))
        );

        return http.build();
    }
}

