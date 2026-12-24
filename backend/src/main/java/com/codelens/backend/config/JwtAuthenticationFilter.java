
package com.codelens.backend.config;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.codelens.backend.service.JwtService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        System.out.println("========== JWT FILTER ==========");
        System.out.println("Request: " + request.getRequestURI());
        System.out.println("Authorization present: " + (header != null));
        System.out.println("Bearer format: "
                + (header != null && header.startsWith("Bearer ")));

        if (header == null || !header.startsWith("Bearer ")) {
            System.out.println("RESULT: No Bearer token received");
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(7).trim();
        System.out.println("Token length: " + token.length());

        try {
            String email = jwtService.extractEmail(token);
            boolean valid = email != null
                    && jwtService.isTokenValid(token, email);

            System.out.println("JWT parsed successfully: true");
            System.out.println("JWT validation successful: " + valid);

            if (valid
                    && SecurityContextHolder.getContext().getAuthentication() == null) {

                var principal = User.withUsername(email)
                        .password("")
                        .authorities("ROLE_USER")
                        .build();

                var authentication =
                        new UsernamePasswordAuthenticationToken(
                                principal, null, principal.getAuthorities());

                authentication.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);

                System.out.println("RESULT: Authentication established");
            } else {
                System.out.println("RESULT: Authentication not established");
            }

        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException ex) {
            System.out.println("JWT VALIDATION FAILED: "
                    + ex.getClass().getSimpleName());

            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write(
                    "{\"error\":\"Invalid or expired authentication token\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }
}
