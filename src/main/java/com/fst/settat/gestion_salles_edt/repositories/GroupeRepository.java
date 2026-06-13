package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Groupe;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;


public interface GroupeRepository extends JpaRepository<Groupe, Long> {
    List<Groupe> findByNiveauId(Long niveauId);

     Optional<Groupe> findFirstByNiveauId(Long niveauId);
    
    
    // Ajout de cette méthode pour une recherche sécurisée
    Optional<Groupe> findByNomAndNiveauId(String nom, Long niveauId);
}