package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Salle;
import org.springframework.data.jpa.repository.JpaRepository;


/**
 * Repository gérant le parc immobilier de l'établissement (Amphis, Salles de TP, Salles de TD).
 */

public interface SalleRepository extends JpaRepository<Salle, Long> {
    // Fournit toutes les méthodes d'accès de base à l'infrastructure.
}