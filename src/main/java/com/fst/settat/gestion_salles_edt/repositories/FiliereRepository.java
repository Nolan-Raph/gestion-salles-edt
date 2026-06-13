package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Filiere;
import org.springframework.data.jpa.repository.JpaRepository; 
import java.util.Optional;


public interface FiliereRepository extends JpaRepository<Filiere, Long> {
    Optional<Filiere> findByNom(String nom);

     Optional<Filiere> findByNomIgnoreCase(String nom);
}