package com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant;

import com.fst.settat.gestion_salles_edt.entities.Etudiant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import java.util.List; 
import java.util.Optional;

/**
 * Repository pour la gestion des accès base de données de l'entité Etudiant.
 * Fournit les requêtes clés pour la récupération des profils et les notifications ciblées.
 * * @author FST Settat Backend Team
 */

public interface EtudiantRepository extends JpaRepository<Etudiant, Long> {

    // --- GARDER UNIQUEMENT CELLES-CI ---
    
    // Utilisez celle-ci pour vos recherches par username
    @Query("SELECT e FROM Etudiant e WHERE e.user.username = :username")
    Optional<Etudiant> findByEtudiantUsername(@Param("username") String username);

    List<Etudiant> findByGroupeId(Long groupeId);
    List<Etudiant> findByGroupeNiveauId(Long niveauId);
    long countByNiveauId(Long niveauId);
    List<Etudiant> findByNiveauId(Long niveauId); 
    Optional<Etudiant> findByUser_Id(Long userId);
    List<Etudiant> findByNiveauFiliereId(Long niveauId);
    
    // --- SUPPRIMEZ OU COMMENTEZ TOUT LE RESTE ---
    // Supprimez : Optional<Etudiant> findByUsername(String username);
    // Supprimez : Optional<Etudiant> findByUser_Username(String username);
    // Supprimez : Optional<Etudiant> findByUserUsername(String username);
}

    
