package com.fst.settat.gestion_salles_edt.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuration Swagger / OpenAPI 3.
 *
 * Documentation accessible sur :
 *   → http://localhost:8080/swagger-ui.html        (interface graphique)
 *   → http://localhost:8080/v3/api-docs            (JSON brut OpenAPI 3)
 *   → http://localhost:8080/v3/api-docs.yaml       (YAML)
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI fstSettatOpenAPI() {
        return new OpenAPI()
                // ── Informations générales ────────────────────────────────
                .info(new Info()
                        .title("FST Settat — API Gestion Salles & EDT")
                        .description("""
                                **Projet de Fin d'Études — LST SITD 2025-2026**
                                
                                Application web de gestion des salles, amphithéâtres et emplois du temps
                                de la Faculté des Sciences et Techniques de Settat.
                                
                                **Fonctionnalités principales :**
                                - Catalogue des salles et gestion des indisponibilités
                                - Planification des séances avec détection de conflits en temps réel
                                - Emplois du temps par filière, niveau, enseignant et salle
                                - Réservations ponctuelles avec workflow de validation
                                - Notifications email automatiques
                                
                                **Étudiant :** MBA Raphael Nolan — LST SITD  
                                **Encadrant :** Pr. Makroum El Mostafa — FST Settat
                                """)
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("MBA Raphael Nolan")
                                .email("raphaelnolan04@gmail.com"))
                        .license(new License()
                                .name("Usage pédagogique — FST Settat")
                                .url("https://www.uh1.ac.ma/fst-settat")))

                // ── Serveurs ──────────────────────────────────────────────
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Développement local"),
                        new Server().url("http://localhost:8080").description("Docker (port 8080)")))

                // ── Authentification JWT ──────────────────────────────────
                .addSecurityItem(new SecurityRequirement().addList("JWT Bearer"))
                .components(new Components()
                        .addSecuritySchemes("JWT Bearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .name("Authorization")
                                        .description("Entrez le token JWT obtenu via /api/auth/signin")));
    }
}
