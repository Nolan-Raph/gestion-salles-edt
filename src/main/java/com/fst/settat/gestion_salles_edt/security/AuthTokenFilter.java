package com.fst.settat.gestion_salles_edt.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Intercepteur de requêtes (Filtre exécuté une seule fois par requête HTTP).
 * Il intercepte les appels vers les API, extrait le token JWT si présent, le valide,
 * et injecte l'identité de l'utilisateur dans le contexte de sécurité de Spring.
 */
public class AuthTokenFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private UserDetailsServiceImpl userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            // 1. Extraction du token depuis l'en-tête "Authorization" (Format: Bearer <token>)
            String jwt = parseJwt(request);
            
            // 2. Si le token est présent et structurellement valide
            if (jwt != null && jwtUtils.validateJwtToken(jwt)) {
                // Récupération de l'email (username) chiffré dans le token
                String username = jwtUtils.getUserNameFromJwtToken(jwt);

                // 3. Chargement des droits et autorités de l'utilisateur depuis la base de données
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                
                // 4. Création de l'objet d'authentification officiel de Spring Security
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());
                
                // Injection des détails de la requête Web d'origine (IP, Session)
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                // 5. Stockage de l'utilisateur authentifié dans le contexte global du thread de la requête
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (Exception e) {
            // Journalisation de l'erreur en cas d'échec de l'établissement du contexte d'identité
            logger.error("Impossible d'établir l'authentification de l'utilisateur : {}", e);
        }

        // Passage de la main au filtre suivant de la chaîne Spring Security
        filterChain.doFilter(request, response);
    }

    /**
     * Méthode utilitaire pour parser l'en-tête de requêtes HTTP.
     * Isole la chaîne alphanumérique brute du JWT.
     */
    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");

        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7); // Extraction après les 7 caractères de "Bearer "
        }
        return null;
    }
}