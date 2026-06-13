package com.fst.settat.gestion_salles_edt.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;
import java.security.Key;
import java.util.Date;

/**
 * Composant utilitaire fournissant les primitives cryptographiques pour la gestion des JSON Web Tokens (JWT).
 * Gère la génération, l'extraction de données de claims et la validation de signature.
 */
@Component
public class JwtUtils {

    // Clé secrète robuste encodée pour l'algorithme HMAC-SHA256
    private final String jwtSecret = "MaCleSecreteSuperLonguePourLeProjetPFESettat2026";
    
    // Durée de validité du jeton fixée à 24 heures (exprimée en millisecondes)
    private final int jwtExpirationMs = 86400000;

    /**
     * Transforme la chaîne de caractères secrète en une instance d'objet Key sécurisée.
     */
    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes());
    }

    /**
     * Génère un Token JWT signé cryptographiquement contenant l'adresse email de l'utilisateur.
     * @param username Email de l'utilisateur servant d'identifiant unique.
     * @return Chaîne JWT compacte.
     */
    public String generateToken(String username) {
        return Jwts.builder()
                .setSubject(username)                                      // Propriétaire du token
                .setIssuedAt(new Date())                                   // Date d'émission
                .setExpiration(new Date((new Date()).getTime() + jwtExpirationMs)) // Date d'expiration (Maintenant + 24h)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)       // Signature cryptographique
                .compact();
    }

    /**
     * Extrait l'identifiant (Subject/Email) contenu dans le corps d'un jeton JWT valide.
     */
    public String getUserNameFromJwtToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getSubject();
    }

    /**
     * Analyse la signature et la temporalité d'un jeton reçu pour valider son authenticité.
     * Capture les exceptions liées à l'expiration, aux altérations ou aux mauvais formats de clés.
     */
    public boolean validateJwtToken(String authToken) {
        try {
            Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(authToken);
            return true; // Le jeton est intègre et valide
        } catch (JwtException | IllegalArgumentException e) {
            System.err.println("Token invalide : " + e.getMessage());
        }
        return false; // Le jeton a été rejeté
    }
}