package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Indisponibilite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository gérant les indisponibilités des locaux déclarées par les agents techniciens.
 */

public interface IndisponibiliteRepository extends JpaRepository<Indisponibilite, Long> {
    
    /**
     * Recherche toutes les indisponibilités associées à une salle spécifique.
     * Utile pour afficher l'historique des blocages d'un local.
     */
    List<Indisponibilite> findBySalleId(Long salleId);

    /**
     * Récupère toutes les indisponibilités de l'établissement triées par ordre chronologique décroissant.
     * Idéal pour le tableau de bord de l'administration.
     */
    List<Indisponibilite> findAllByOrderByDateDebutDesc();

    /**
     * ALGORITHME DE RECHERCHE DE CONFLITS D'INDISPONIBILITÉ
     * Détermine si une séance planifiée sur une plage LocalDateTime chevauche une indisponibilité active.
     * * Règle logique de chevauchement :
     * Le début de la séance proposée est strictement inférieur à la date de fin de l'indisponibilité
     * ET la fin de la séance proposée est strictement supérieure à la date de début de l'indisponibilité.
     */
    @Query("SELECT i FROM Indisponibilite i WHERE i.salle.id = :salleId " +
           "AND (:debutSeance < i.dateFin AND :finSeance > i.dateDebut)")
    List<Indisponibilite> findConflitsIndisponibilite(
        @Param("salleId") Long salleId,
        @Param("debutSeance") LocalDateTime debutSeance,
        @Param("finSeance") LocalDateTime finSeance
    );

    /**
     * NOUVEAU - RECHERCHE DES INDISPONIBILITÉS EN COURS OU FUTURES
     * Extrait toutes les indisponibilités d'une salle dont la date de fin n'est pas encore dépassée.
     * Essentiel pour intercepter les blocages de maintenance au moment de concevoir l'EDT Permanent.
     */
    List<Indisponibilite> findBySalleIdAndDateFinAfter(Long salleId, LocalDateTime moment);
}