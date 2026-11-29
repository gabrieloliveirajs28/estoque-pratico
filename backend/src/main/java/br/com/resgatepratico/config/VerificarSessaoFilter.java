package br.com.resgatepratico.config;

import java.io.IOException;
import java.util.Objects;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import br.com.resgatepratico.repository.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class VerificarSessaoFilter extends OncePerRequestFilter {
    private final UsuarioRepository usuarios;

    public VerificarSessaoFilter(UsuarioRepository usuarios) { this.usuarios = usuarios; }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta,
            FilterChain cadeia) throws ServletException, IOException {
        var autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioAutenticado acesso) {
            var atual = usuarios.findByEmail(acesso.getUsername());
            boolean valido = atual.filter(u -> u.isAtivo() && Objects.equals(u.getId(), acesso.getId())
                    && u.getVersaoAcesso() == acesso.getVersaoAcesso()
                    && acesso.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + u.getPerfil().name())))
                    .isPresent();
            if (!valido) {
                new SecurityContextLogoutHandler().logout(requisicao, resposta, autenticacao);
                resposta.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                resposta.setCharacterEncoding("UTF-8");
                resposta.setContentType("application/problem+json");
                resposta.getWriter().write("{\"status\":401,\"title\":\"Unauthorized\",\"detail\":\"Entre novamente no sistema.\"}");
                return;
            }
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
