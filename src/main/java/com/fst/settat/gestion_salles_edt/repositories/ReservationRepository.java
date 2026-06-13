package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Repository dédié à la gestion du cycle de vie des réservations ponctuelles soumises par les enseignants.
 */

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /**
     * Filtre les réservations selon leur état dans le workflow décisionnel ("EN_ATTENTE", "VALIDEE", "REFUSEE").
     * Indispensable pour l'écran de validation de l'administrateur.
     */
    List<Reservation> findByStatut(String statut); 

    /**
     * Récupère l'historique complet des demandes d'un enseignant via son ID technique.
     */
    List<Reservation> findByEnseignantId(Long id); 

    /**
     * Recherche les réservations associées à un enseignant à partir de son adresse email (username).
     * Utilisé pour sécuriser l'affichage sur le tableau de bord personnel de l'intervenant connecté.
     */
    @Query("SELECT r FROM Reservation r WHERE r.enseignant.user.username = :username")
List<Reservation> findByEnseignantUsername(@Param("username") String username);
    /**
     * ALGORITHME DE CONFLIT POUR LA PLANIFICATION LIBRE DES RÉSERVATIONS
     * Vérifie s'il existe au moins une réservation déjà "VALIDEE" qui occupe la salle ciblée 
     * à la même date sur un créneau horaire superposé.
     * Retourne true s'il y a collision, false sinon.
     */
    @Query("SELECT COUNT(r) > 0 FROM Reservation r WHERE r.dateReservation = :date " +
           "AND r.salle.id = :salleId " +
           "AND r.statut = 'VALIDEE' " +
           "AND r.heureDebut < :hFin " + 
           "AND r.heureFin > :hDebut")
    boolean existsReservationConflictouelle(
        @Param("date") LocalDate date,
        @Param("hDebut") LocalTime hDebut,
        @Param("hFin") LocalTime hFin,
        @Param("salleId") Long salleId
    );
}