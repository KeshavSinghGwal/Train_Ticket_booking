package com.bookbyown.backend.security;

import com.bookbyown.backend.repository.RevokedTokenRepository;
import com.bookbyown.backend.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final RevokedTokenRepository revokedTokenRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository,
                                   RevokedTokenRepository revokedTokenRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.revokedTokenRepository = revokedTokenRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7);
            try {
                if (jwtService.isValid(token, "access")) {
                    Claims claims = jwtService.parse(token);
                    if (!revokedTokenRepository.existsByJtiHash(claims.getId())) {
                        Optional<Long> id = parseId(claims.getSubject());
                        if (id.isPresent()) {
                            userRepository.findById(id.get()).filter(u -> u.isEnabled()).ifPresent(user -> {
                                UserPrincipal principal = new UserPrincipal(user);
                                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                        principal, null, principal.getAuthorities());
                                SecurityContextHolder.getContext().setAuthentication(auth);
                            });
                        }
                    }
                }
            } catch (Exception ignored) {
                // Invalid tokens are handled by the security entry point as unauthenticated.
            }
        }
        chain.doFilter(request, response);
    }

    private Optional<Long> parseId(String subject) {
        try { return Optional.of(Long.valueOf(subject)); }
        catch (NumberFormatException e) { return Optional.empty(); }
    }
}
