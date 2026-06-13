package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fst.settat.gestion_salles_edt.entities.Role;
import java.util.Optional;
import java.util.List;

/**
 * Repository pilier pour la sécurité et l'authentification de l'application (Spring Security).
 * Traite globalement tous les utilisateurs du système quelle que soit leur spécialisation (Héritage JOINED).
 */

public interface UserRepository extends JpaRepository<User, Long> {
    
    /**
     * Recherche un utilisateur par son identifiant de connexion unique (Email).
     * Encapsulé dans un conteneur 'Optional' pour intercepter proprement l'absence d'utilisateur.
     */
    Optional<User> findByUsername(String username);
    List<User> findByRolesContaining(Role role);
}