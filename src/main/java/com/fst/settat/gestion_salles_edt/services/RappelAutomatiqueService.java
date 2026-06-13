package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.fst.settat.gestion_salles_edt.entities.TypePlanification;
import com.fst.settat.gestion_salles_edt.repositories.SeanceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * ─────────────────────────────────────────────────────────────────────────
 * SERVICE : RappelAutomatiqueService
 * ─────────────────────────────────────────────────────────────────────────
 * Envoie automatiquement un email de rappel 30 minutes avant le début
 * de chaque séance planifiée (TypePlanification.LIBRE uniquement).
 *
 * Fonctionnement :
 *  - S'exécute toutes les 5 minutes (fixedRate = 5 * 60 * 1000 ms)
 *  - Récupère toutes les séances d'aujourd'hui
 *  - Filtre celles qui commencent dans [28, 32] minutes
 *    (fenêtre de 4 min pour compenser les petits décalages d'exécution)
 *  - Envoie un email à l'enseignant + aux étudiants du groupe
 *
 * Aucune dépendance externe nécessaire — utilise EmailService déjà existant.
 */
@Service
public class RappelAutomatiqueService {

    @Autowired private SeanceRepository seanceRepository;
    @Autowired private EmailService     emailService;

    /**
     * Tâche planifiée — s'exécute toutes les 5 minutes.
     * fixedRate = 300 000 ms = 5 minutes
     * initialDelay = 60 000 ms = attend 1 minute après le démarrage avant le 1er run
     */
    @Scheduled(fixedRate = 300_000, initialDelay = 60_000)
    public void envoyerRappelsAvantCours() {
        LocalDate aujourd_hui = LocalDate.now();
        LocalTime maintenant  = LocalTime.now();

        // Fenêtre : séances qui commencent entre 28 et 32 minutes à partir de maintenant
        LocalTime debut28 = maintenant.plusMinutes(28);
        LocalTime debut32 = maintenant.plusMinutes(32);

        // Récupérer toutes les séances publiées (LIBRE) d'aujourd'hui
        List<Seance> seancesAujourdhui = seanceRepository.findByDateBetween(
                aujourd_hui, aujourd_hui);

        int rappelsEnvoyes = 0;

        for (Seance seance : seancesAujourdhui) {
            // Ne traiter que les séances publiées (pas les permanentes non déployées)
            if (seance.getTypePlanification() != TypePlanification.LIBRE) continue;

            LocalTime heureDebut = seance.getHeureDebut();
            if (heureDebut == null) continue;

            // Vérifier si la séance commence dans la fenêtre [28, 32] minutes
            boolean dansLaFenetre = !heureDebut.isBefore(debut28)
                                 && !heureDebut.isAfter(debut32);

            if (!dansLaFenetre) continue;

            // Construire le message de rappel
            String nomMatiere   = seance.getMatiere()  != null ? seance.getMatiere().getNom()  : "Cours";
            String nomSalle     = seance.getSalle()     != null ? seance.getSalle().getNom()    : "Salle non spécifiée";
            String nomGroupe    = seance.getGroupe()    != null ? seance.getGroupe().getNom()   : "Groupe";
            String nomNiveau    = (seance.getGroupe() != null && seance.getGroupe().getNiveau() != null)
                                  ? seance.getGroupe().getNiveau().getIntitule() : "";

            String sujet = "⏰ Rappel FST Settat — " + nomMatiere + " dans 30 minutes";

            String corpsCommun = "Bonjour,\n\n"
                    + "Rappel automatique : votre séance commence dans environ 30 minutes.\n\n"
                    + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n"
                    + "📚 Matière   : " + nomMatiere + "\n"
                    + "🕐 Horaire   : " + heureDebut + " → " + seance.getHeureFin() + "\n"
                    + "📍 Salle     : " + nomSalle + "\n"
                    + "👥 Public    : " + nomGroupe
                        + (nomNiveau.isEmpty() ? "" : " (" + nomNiveau + ")") + "\n"
                    + "📅 Date      : " + aujourd_hui.format(
                        java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + "\n"
                    + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n"
                    + "Bonne séance !\n"
                    + "Service de Planification — FST Settat";

            // 1. Email à l'enseignant
            if (seance.getEnseignant() != null
                    && seance.getEnseignant().getUser() != null
                    && seance.getEnseignant().getUser().getUsername() != null
                    && seance.getEnseignant().getUser().getUsername().contains("@")) {

                String nomProf = "Pr. " + seance.getEnseignant().getUser().getPrenom()
                        + " " + seance.getEnseignant().getUser().getNom();
                String corpsEnseignant = corpsCommun.replace("Bonjour,",
                        "Bonjour " + nomProf + ",");

                emailService.envoyerNotificationIndividuelle(
                        seance.getEnseignant().getUser().getUsername(),
                        sujet, corpsEnseignant);
            }

            // 2. Emails aux étudiants du groupe
            if (seance.getGroupe() != null) {
                emailService.notifierEtudiantsPourSeance(seance, sujet, corpsCommun);
            }

            rappelsEnvoyes++;
            System.out.println("⏰ [RAPPEL] Notification envoyée pour : "
                    + nomMatiere + " à " + heureDebut
                    + " — Salle " + nomSalle);
        }

        if (rappelsEnvoyes > 0) {
            System.out.println("⏰ [RAPPEL] " + rappelsEnvoyes + " rappel(s) envoyé(s) à "
                    + maintenant.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        }
    }
}