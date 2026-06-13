package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Enseignant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * Repository gérant l'accès aux données spécifiques de l'entité Enseignant.
 * Hérite de JpaRepository pour fournir les opérations CRUD de base.
 */

public interface EnseignantRepository extends JpaRepository<Enseignant, Long> {
    // Les requêtes génériques d'accès (save, findById, findAll, delete) sont incluses par défaut.
    // L'héritage avec la table 'users' est géré de manière transparente par Spring Data JPA.
    Optional<Enseignant> findByUserUsername(String username);
    Optional<Enseignant> findByUserId(Long userId);
}
