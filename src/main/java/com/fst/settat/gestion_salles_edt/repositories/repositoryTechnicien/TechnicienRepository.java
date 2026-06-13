// ATTENTION : La ligne package change pour intégrer ton nouveau sous-dossier '.repositoryTechnicien'
package com.fst.settat.gestion_salles_edt.repositories.repositoryTechnicien;

import com.fst.settat.gestion_salles_edt.entities.Technicien;
import org.springframework.data.jpa.repository.JpaRepository;


/**
 * Interface Repository pour l'entité Technicien.
 * Placé dans le sous-package 'repositoryTechnicien' pour une organisation optimale.
 * * En héritant de JpaRepository, Spring Data génère automatiquement 
 * toutes les requêtes SQL de base (CRUD) en arrière-plan :
 * - save(Technicien)  -> Insérer ou mettre à jour un technicien
 * - findById(id)      -> Trouver un technicien par son identifiant
 * - findAll()         -> Récupérer la liste complète des techniciens
 * - deleteById(id)    -> Supprimer un technicien de la base de données
 */

public interface TechnicienRepository extends JpaRepository<Technicien, Long> {
    
    // Pour l'instant, les méthodes de base de JpaRepository suffisent amplement.
    // Si tu as besoin plus tard de chercher un technicien par son nom ou son email,
    // c'est ici qu'il faudra ajouter les méthodes personnalisées.
}