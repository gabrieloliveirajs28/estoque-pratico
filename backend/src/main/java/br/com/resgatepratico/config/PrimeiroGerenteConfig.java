package br.com.resgatepratico.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.Usuario;
import br.com.resgatepratico.repository.UsuarioRepository;

@Configuration
public class PrimeiroGerenteConfig {

    @Bean
    public CommandLineRunner criarPrimeiroGerente(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.gerente.nome}") String nome,
            @Value("${app.bootstrap.gerente.email}") String email,
            @Value("${app.bootstrap.gerente.senha}") String senha
    ) {
        return argumentos -> {
            if (usuarioRepository.count() > 0) {
                return;
            }

            if (email.isBlank() || senha.isBlank()) {
                throw new IllegalStateException(
                        "Banco sem usuários. Defina BOOTSTRAP_MANAGER_EMAIL e BOOTSTRAP_MANAGER_PASSWORD."
                );
            }

            Usuario gerente = new Usuario(
                    nome.trim(),
                    email.trim().toLowerCase(Locale.ROOT),
                    passwordEncoder.encode(senha),
                    Perfil.GERENTE
            );
            usuarioRepository.save(gerente);
        };
    }
}

