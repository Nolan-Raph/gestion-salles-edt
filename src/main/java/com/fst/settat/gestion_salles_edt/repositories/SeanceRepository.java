package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.fst.settat.gestion_salles_edt.entities.TypePlanification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Repository central de l'application gérant la table des séances du calendrier global (Emploi du temps).
 * Mis à jour pour supporter la distinction entre planification libre et emploi du temps permanent.
 */

public interface SeanceRepository extends JpaRepository<Seance, Long> {

    /**
     * LOGIQUE DE DETECTION MULTI-CONFLIT UNIFIÉE
     * Détecte instantanément si une ressource essentielle (la Salle, l'Enseignant, ou le Groupe)
     * est déjà mobilisée ailleurs lors de la même plage horaire à cette date.
     */
    @Query("SELECT s FROM Seance s WHERE s.date = :date " +
           "AND (s.salle.id = :salleId OR s.enseignant.id = :enseignantId OR s.groupe.id = :groupeId) " +
           "AND s.heureDebut < :hFin " + 
           "AND s.heureFin > :hDebut")
    List<Seance> findConflitsLibres(
            @Param("date") LocalDate date,
            @Param("hDebut") LocalTime hDebut,
            @Param("hFin") LocalTime hFin,
            @Param("salleId") Long salleId,
            @Param("enseignantId") Long enseignantId,
            @Param("groupeId") Long groupeId
    );

    /**
     * CONFLIT CIBLÉ : Vérifie la disponibilité de la Salle uniquement.
     */
    @Query("SELECT s FROM Seance s WHERE s.date = :date AND s.salle.id = :salleId " +
           "AND s.heureDebut < :hFin AND s.heureFin > :hDebut")
    List<Seance> findConflitsSalle(@Param("date") LocalDate date, 
                                   @Param("hDebut") LocalTime hDebut, 
                                   @Param("hFin") LocalTime hFin, 
                                   @Param("salleId") Long salleId);

    /**
     * CONFLIT CIBLÉ : Vérifie la disponibilité de l'Enseignant uniquement (anti-double réservation).
     */
    @Query("SELECT s FROM Seance s WHERE s.date = :date AND s.enseignant.id = :enseignantId " +
           "AND s.heureDebut < :hFin AND s.heureFin > :hDebut")
    List<Seance> findConflitsEnseignant(@Param("date") LocalDate date, 
                                        @Param("hDebut") LocalTime hDebut, 
                                        @Param("hFin") LocalTime hFin, 
                                        @Param("enseignantId") Long enseignantId);

    /**
     * CONFLIT CIBLÉ : Vérifie que le Groupe d'étudiants n'a pas un autre cours simultané.
     */
    @Query("SELECT s FROM Seance s WHERE s.date = :date AND s.groupe.id = :groupeId " +
           "AND s.heureDebut < :hFin AND s.heureFin > :hDebut")
    List<Seance> findConflitsGroupe(@Param("date") LocalDate date, 
                                    @Param("hDebut") LocalTime hDebut, 
                                    @Param("hFin") LocalTime hFin, 
                                    @Param("groupeId") Long groupeId);

    /**
     * NOUVEAU - DETECTION DES CHEVAUCHEMENTS DANS LA MATRICE PERMANENTE
     * Recherche toutes les séances permanentes positionnées sur un même jour de la semaine et une même plage horaire.
     */
    @Query("SELECT s FROM Seance s WHERE s.typePlanification = 'PERMANENT' " +
           "AND s.jourSemaine = :jourSemaine " +
           "AND s.heureDebut < :hFin " +
           "AND s.heureFin > :hDebut")
    List<Seance> findOverlappingPermanentSeances(
            @Param("jourSemaine") DayOfWeek jourSemaine,
            @Param("hDebut") LocalTime hDebut,
            @Param("hFin") LocalTime hFin
    );

    /**
     * NOUVEAU - PRÉVENTION ANTI-DOUBLON LORS DU DÉPLOYEMENT
     * Vérifie s'il existe déjà une séance réelle déployée (TypePlanification.LIBRE) 
     * pour un groupe, à une date et à une heure de début spécifiques.
     */
    boolean existsByGroupeIdAndDateAndHeureDebutAndTypePlanification(
            Long groupeId, 
            LocalDate date, 
            LocalTime heureDebut, 
            TypePlanification typePlanification
    );

    /**
     * NOUVEAU - RECHERCHE FILTRÉE PAR TYPE ET GROUPE :
     * Extrait uniquement l'emploi du temps permanent/fixe d'un groupe d'étudiants cible.
     */
    List<Seance> findByGroupeIdAndTypePlanification(Long groupeId, TypePlanification typePlanification);

    /**
     * NOUVEAU - RECHERCHE FILTRÉE PAR TYPE ET ENSEIGNANT :
     * Extrait l'ensemble des interventions fixes d'un enseignant (tous groupes confondus) pour sa grille hebdomadaire.
     */
    List<Seance> findByEnseignantIdAndTypePlanification(Long enseignantId, TypePlanification typePlanification);

    /**
     * STATISTIQUES & BI : Compte le nombre total de séances effectuées sur un module.
     * Essentiel pour suivre la progression du volume horaire consommé.
     */
    long countByMatiereId(Long matiereId);

    /**
     * RECHERCHE FILTRÉE POUR L'EDT ÉTUDIANT : Extrait les cours d'un groupe précis.
     */
    List<Seance> findByGroupeId(Long groupeId);

    /**
     * RECHERCHE FILTRÉE POUR L'EDT ENSEIGNANT : Extrait les cours d'un intervenant via son ID.
     */
    List<Seance> findByEnseignantId(Long enseignantId);

    /**
     * RECHERCHE FILTRÉE PAR SALLE : Extrait le planning d'occupation d'un local.
     */
    List<Seance> findBySalleId(Long salleId);
    
    /**
     * RECHERCHE TEMPORELLE : Extrait l'ensemble des cours compris entre deux dates.
     * Parfaitement adapté pour l'affichage hebdomadaire/mensuel de la vue calendrier.
     */
    List<Seance> findByDateBetween(LocalDate start, LocalDate end);

    /**
     * RECHERCHE SÉCURISÉE ENSEIGNANT : Extrait les séances d'un enseignant via son identifiant de connexion (Email).
     */
   @Query("SELECT s FROM Seance s WHERE s.enseignant.user.username = :username")
List<Seance> findByEnseignantUsername(@Param("username") String username);
    /**Pour que l'etudiant ne regarde pas juste les séances qui concerne son groupe 
     * mais aussi la section entière
     */

    @Query("SELECT s FROM Seance s WHERE s.typePlanification = 'LIBRE' AND " +
       "(s.groupe.id = :groupeId OR (s.groupe.niveau.id = :niveauId AND s.groupe.nom = 'Section Entière'))")
List<Seance> findConsultationEtudiant(@Param("groupeId") Long groupeId, @Param("niveauId") Long niveauId);

/**
     * Récupère l'ensemble des séances réelles (LIBRE) destinées à un étudiant
     * en combinant son sous-groupe spécifique et les cours en amphi du niveau complet.
     */
    @Query("SELECT s FROM Seance s WHERE s.typePlanification = :typePlanif AND " +
           "(s.groupe.id = :groupeId OR (s.groupe.niveau.id = :niveauId AND s.groupe.nom = 'Section Entière'))")
    List<Seance> findSeancesPourConsultationEtudiant(
            @Param("groupeId") Long groupeId, 
            @Param("niveauId") Long niveauId, 
            @Param("typePlanif") TypePlanification typePlanif
    );
} 