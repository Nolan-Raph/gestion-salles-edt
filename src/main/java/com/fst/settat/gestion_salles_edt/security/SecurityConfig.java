package com.fst.settat.gestion_salles_edt.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public AuthTokenFilter authenticationJwtTokenFilter() { return new AuthTokenFilter(); }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration c) throws Exception {
        return c.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth

                // ── Ressources statiques & export iCal public ──────────────────
                .requestMatchers("/css/**", "/js/**", "/images/**", "/webjars/**").permitAll()
                .requestMatchers("/public/export/ical/**").permitAll()

                // ── Swagger UI & OpenAPI ───────────────────────────────────────
                .requestMatchers(
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml"
                ).permitAll()

                // ── API Auth (JWT login) ───────────────────────────────────────
                .requestMatchers("/api/auth/**").permitAll()

                // ── APIs de lecture publique ──────────────────────────────────
                .requestMatchers("/api/seances/events").permitAll()
                .requestMatchers("/api/salles").permitAll()
                .requestMatchers("/api/enseignants").permitAll()
                .requestMatchers("/api/groupes").permitAll()
                .requestMatchers("/api/matieres").permitAll()
                // API séances par salle (lecture seule — consultable par tous les rôles)
                .requestMatchers("/api/seances/salle/**").authenticated()

                // ── Vue planning salle — accessible à tous les rôles connectés ─
                .requestMatchers("/salles/planning/**").authenticated()
                .requestMatchers("/salles/planning").authenticated()

                // ── ADMIN ─────────────────────────────────────────────────────
                .requestMatchers("/admin/**").hasAuthority("ROLE_ADMIN")

                // ── RESPONSABLE PÉDAGOGIQUE ───────────────────────────────────
                .requestMatchers("/responsable_pedagogique/**").hasAuthority("ROLE_RESPONSABLE_PEDAGOGIQUE")
                .requestMatchers("/api/seances/**").hasAuthority("ROLE_RESPONSABLE_PEDAGOGIQUE")

                // ── ENSEIGNANT ────────────────────────────────────────────────
                .requestMatchers("/enseignant/**").hasAuthority("ROLE_ENSEIGNANT")

                // ── ÉTUDIANT ──────────────────────────────────────────────────
                .requestMatchers("/etudiant/**").hasAnyAuthority("ROLE_ETUDIANT",
                                                                  "ROLE_RESPONSABLE_PEDAGOGIQUE")

                // ── TECHNICIEN ────────────────────────────────────────────────
                .requestMatchers("/technicien/**").hasAnyAuthority("ROLE_TECHNICIEN",
                                                                    "ROLE_RESPONSABLE_PEDAGOGIQUE")

                // ── Tout le reste : authentifié ───────────────────────────────
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .successHandler((request, response, authentication) -> {
                    for (var authority : authentication.getAuthorities()) {
                        switch (authority.getAuthority()) {
                            case "ROLE_ADMIN"                  -> { response.sendRedirect("/admin/dashboard"); return; }
                            case "ROLE_RESPONSABLE_PEDAGOGIQUE"-> { response.sendRedirect("/responsable_pedagogique/dashboard"); return; }
                            case "ROLE_ENSEIGNANT"             -> { response.sendRedirect("/enseignant/mon-planning"); return; }
                            case "ROLE_ETUDIANT"               -> { response.sendRedirect("/etudiant/planning"); return; }
                            case "ROLE_TECHNICIEN"             -> { response.sendRedirect("/technicien/dashboard"); return; }
                        }
                    }
                    response.sendRedirect("/login");
                })
                .permitAll()
            )
            .logout(logout -> logout.logoutSuccessUrl("/login").permitAll());

        http.addFilterBefore(authenticationJwtTokenFilter(), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}