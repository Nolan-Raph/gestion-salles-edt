package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.services.EmailService;
import com.fst.settat.gestion_salles_edt.services.NotificationService;
import com.fst.settat.gestion_salles_edt.services.ConflitService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    @Autowired private ReservationRepository reservationRepository;
    @Autowired private SeanceRepository seanceRepository;
    @Autowired private EmailService emailService;
    @Autowired private NotificationService notificationService;
    @Autowired private ConflitService conflitService;

    /**
     * Création d'une demande de réservation — Déclenche une notification BDD textuelle explicite pour le responsable.
     */
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ENSEIGNANT') or hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public Reservation create(@RequestBody Reservation reservation, Principal principal) {
        reservation.setStatut("EN_ATTENTE");
        Reservation savedReservation = reservationRepository.save(reservation);

        try {
            // Nom de l'enseignant demandeur — priorité à l'entité Enseignant si présente
            String nomProf;
            if (savedReservation.getEnseignant() != null && savedReservation.getEnseignant().getUser() != null) {
                nomProf = "Pr. " + savedReservation.getEnseignant().getUser().getNom()
                        + " " + savedReservation.getEnseignant().getUser().getPrenom();
            } else {
                nomProf = (principal != null) ? principal.getName() : "Un enseignant";
            }

            String nomSalle = (savedReservation.getSalle() != null) ? savedReservation.getSalle().getNom() : "Non spécifiée";
            String dateRes  = (savedReservation.getDateReservation() != null) ? savedReservation.getDateReservation().toString() : "Non spécifiée";
            String nomMatiere = (savedReservation.getMatiere() != null) ? savedReservation.getMatiere().getNom() : "Général";

            // Message pour la notification interne (cloche)
            String messageNotif = nomProf + " sollicite la salle " + nomSalle + " pour le " + dateRes
                                  + " (Module : " + nomMatiere + ").";

            // 1. Notification interne — ciblée sur le responsable de la filière concernée
            notificationService.notifierResponsableFiliere(savedReservation.getId(), messageNotif);

            // 2. Email au responsable de la filière concernée
            if (savedReservation.getGroupe() != null
                    && savedReservation.getGroupe().getNiveau() != null
                    && savedReservation.getGroupe().getNiveau().getFiliere() != null) {

                Filiere filiere = savedReservation.getGroupe().getNiveau().getFiliere();

                if (filiere.getResponsableFiliere() != null
                        && filiere.getResponsableFiliere().getUser() != null
                        && filiere.getResponsableFiliere().getUser().getUsername() != null) {

                    String emailResponsable = filiere.getResponsableFiliere().getUser().getUsername();

                    String sujet = "📩 [FST Settat] Nouvelle demande de réservation — " + filiere.getNom();
                    String corps = "Bonjour,"


                            + "Une nouvelle demande de réservation a été soumise pour votre filière (" + filiere.getNom() + ") :"


                            + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

                            + "👤 Enseignant : " + nomProf + " "

                            + "📚 Matière    : " + nomMatiere + " "

                            + "📍 Salle      : " + nomSalle + " "

                            + "📅 Date       : " + dateRes + " "

                            + "🕐 Horaire    : " + savedReservation.getHeureDebut() + " → " + savedReservation.getHeureFin() + " "

                            + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"


                            + "Merci de vous connecter à votre espace pour valider ou refuser cette demande."


                            + "Cordialement, Service de Planification — FST Settat";

                    emailService.envoyerNotificationIndividuelle(emailResponsable, sujet, corps);
                }
            }

        } catch (Exception e) {
            System.err.println("Erreur lors de la création de la notification responsable: " + e.getMessage());
        }

        return savedReservation;
    }

    /**
     * Validation d'une demande — Déclenche un e-mail et une notification interne à l'enseignant.
     */
    @PatchMapping("/{id}/valider")
    @PreAuthorize("hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
    @Transactional
    public ResponseEntity<?> validerReservation(@PathVariable Long id) {
        try {
            Reservation res = reservationRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Réservation introuvable avec l'ID : " + id));

            LocalTime hDebut = res.getHeureDebut();
            LocalTime hFin = res.getHeureFin();

            // ── Construire une séance provisoire pour passer au ConflitService ──
            Seance seanceProvisoire = new Seance();
            seanceProvisoire.setDate(res.getDateReservation());
            seanceProvisoire.setHeureDebut(hDebut);
            seanceProvisoire.setHeureFin(hFin);
            seanceProvisoire.setSalle(res.getSalle());
            seanceProvisoire.setEnseignant(res.getEnseignant());
            seanceProvisoire.setGroupe(res.getGroupe());
            seanceProvisoire.setMatiere(res.getMatiere());

            // ── 1. Vérification centralisée via ConflitService ──────────────
            // Enchaîne : indisponibilité salle → conflit salle → conflit enseignant → conflit groupe
            java.util.Optional<String> conflit = conflitService.verifierTousConflitsLibre(seanceProvisoire);
            if (conflit.isPresent()) {
                return ResponseEntity.badRequest().body("Action refusée : " + conflit.get());
            }

            // ── 2. Vérification spécifique réservations : créneau déjà validé pour cette salle ──
            boolean conflitReservation = reservationRepository.existsReservationConflictouelle(
                res.getDateReservation(), hDebut, hFin, res.getSalle().getId()
            );
            if (conflitReservation) {
                return ResponseEntity.badRequest()
                    .body("Action refusée : Une autre réservation a déjà été validée pour cette salle.");
            }

            // ── 3. Avertissement sous-utilisation (non bloquant — juste loggé) ──
            if (res.getGroupe() != null) {
                conflitService.avertissementSousUtilisation(res.getSalle().getId(), res.getGroupe().getId())
                        .ifPresent(avert -> System.out.println("⚠️ [VALIDATION RÉSERVATION] " + avert));
            }

            // ── Validation : mise à jour statut + création de la séance ──────
            res.setStatut("VALIDEE");
            reservationRepository.save(res);

            Seance nouvelleSeance = new Seance();
            nouvelleSeance.setDate(res.getDateReservation());
            nouvelleSeance.setHeureDebut(res.getHeureDebut());
            nouvelleSeance.setHeureFin(res.getHeureFin());
            nouvelleSeance.setEnseignant(res.getEnseignant());
            nouvelleSeance.setSalle(res.getSalle());
            nouvelleSeance.setType(res.getMotif() != null && !res.getMotif().trim().isEmpty() ? res.getMotif() : "Cours");
            nouvelleSeance.setTypePlanification(TypePlanification.LIBRE); // visible dans tous les calendriers

            if (res.getMatiere() != null) nouvelleSeance.setMatiere(res.getMatiere());
            if (res.getGroupe() != null) nouvelleSeance.setGroupe(res.getGroupe());

            seanceRepository.save(nouvelleSeance);

            // Notification par email et système — Enseignant
            if (res.getEnseignant() != null && res.getEnseignant().getUser().getUsername() != null) {
                String sujet = "Validation de votre demande de réservation - FST Settat";
                String contenu = "Bonjour Pr. " + res.getEnseignant().getUser().getNom() + ",\n\n" +
                        "Nous vous informons que votre demande de réservation de salle a été validée par l'administration.\n\n" +
                        "Détails de la séance générée :\n" +
                        "- Salle : " + res.getSalle().getNom() + "\n" +
                        "- Date : " + res.getDateReservation() + "\n" +
                        "- Horaire : " + hDebut + " à " + hFin + "\n\n" +
                        "Cordialement,\nLe Service Planification FST Settat.";
                emailService.envoyerNotificationIndividuelle(res.getEnseignant().getUser().getUsername(), sujet, contenu);

                String messageInterne = "Votre demande de réservation pour la salle " + res.getSalle().getNom() + " le " + res.getDateReservation() + " a été VALIDÉE.";
                notificationService.notifier(res.getEnseignant().getUser().getUsername(), messageInterne);
            }

            // Notification par email — Étudiants du groupe concerné
            if (nouvelleSeance.getGroupe() != null) {
                String sujetEtudiants = "📅 [EDT FST Settat] Nouvelle séance ajoutée à votre emploi du temps";
                String contenuEtudiants = "Bonjour,\n\n"
                        + "Une nouvelle séance vient d'être ajoutée à votre emploi du temps suite à une réservation validée :\n\n"
                        + emailService.genererDetailsSeance(nouvelleSeance)
                        + "\nCordialement,\nService de Planification - FST Settat.";

                emailService.notifierEtudiantsPourSeance(nouvelleSeance, sujetEtudiants, contenuEtudiants);
            }

            return ResponseEntity.ok("La réservation a été validée avec succès.");

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur interne lors de la création de la séance : " + e.getMessage());
        }
    }

    /**
     * Refus d'une demande — Déclenche un e-mail et une notification interne à l'enseignant.
     */
    @PatchMapping("/{id}/refuser")
    @PreAuthorize("hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public ResponseEntity<?> refuserReservation(@PathVariable Long id, @RequestParam(value = "motif", required = false) String motif) {
        try {
            Reservation res = reservationRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Réservation non trouvée"));
            
            res.setStatut("REFUSEE");
            String motifFinal = motif != null ? motif : "Aucun motif spécifié.";
            res.setMotifRefus(motifFinal);
            
            reservationRepository.save(res);

            if (res.getEnseignant() != null && res.getEnseignant().getUser().getUsername() != null) {
                String sujet = "Refus de votre demande de réservation - FST Settat";
                String contenu = "Bonjour Pr. " + res.getEnseignant().getUser().getNom() + ",\n\n" +
                        "Votre demande de réservation pour la salle " + res.getSalle().getNom() + " le " + res.getDateReservation() + " a été refusée.\n" +
                        "Motif du refus : " + motifFinal + "\n\n" +
                        "Cordialement,\nLe Service Planification FST Settat.";
                emailService.envoyerNotificationIndividuelle(res.getEnseignant().getUser().getUsername(), sujet, contenu);

                String messageInterne = "Votre demande de réservation pour la salle " + res.getSalle().getNom() + " le " + res.getDateReservation() + " a été REFUSÉE. Motif : " + motifFinal;
                notificationService.notifier(res.getEnseignant().getUser().getUsername(), messageInterne);
            }

            return ResponseEntity.ok("La réservation a été refusée.");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Erreur lors du refus : " + e.getMessage());
        }
    }

    @GetMapping
    public List<Reservation> getAll() {
        return reservationRepository.findAll();
    }
}