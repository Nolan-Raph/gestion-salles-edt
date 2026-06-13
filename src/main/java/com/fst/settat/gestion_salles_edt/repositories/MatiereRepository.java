package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Matiere;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Repository pour l'entité Matiere.
 * Permet de gérer les opérations CRUD et les requêtes personnalisées liées aux matières enseignées dans l'établissement.
 * En héritant de JpaRepository, Spring Data JPA génère automatiquement les méthodes de base pour :
 * - save(Matiere)     -> Insérer ou mettre à jour une matière
 * - findById(id)      -> Trouver une matière par son identifiant
 * - findAll()         -> Récupérer la liste complète des matières
 * - deleteById(id)    -> Supprimer une matière de la base de données
 */
public interface MatiereRepository extends JpaRepository<Matiere, Long> {
    
    // Pour trouver les matières par filière via la relation Niveau
    List<Matiere> findByNiveauFiliereId(Long filiereId);
    
    // Pour trouver les matières par niveau (très utile pour l'affichage)
    List<Matiere> findByNiveauId(Long niveauId);
}