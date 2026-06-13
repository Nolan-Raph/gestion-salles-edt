package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.fst.settat.gestion_salles_edt.entities.Reservation;
import com.fst.settat.gestion_salles_edt.entities.Notification;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.services.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import com.fst.settat.gestion_salles_edt.entities.TypePlanification;
import com.fst.settat.gestion_salles_edt.entities.ResponsablePedagogique;
import com.fst.settat.gestion_salles_edt.repositories.ResponsablePedagogiqueRepository;

import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Contrôleur gérant le tableau de bord principal du Responsable Pédagogique,
 * incluant le calcul de l'occupation des salles, les volumes horaires et les exports.
 */
@Controller
@RequestMapping("/responsable_pedagogique")
public class ResponsableDashboardController {

    @Autowired private SalleRepository salleRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private SeanceRepository seanceRepository;
    @Autowired private NotificationService notificationService;
    @Autowired private ResponsablePedagogiqueRepository responsablePedagogiqueRepository;

    /**
     * Cette méthode s'exécute automatiquement avant chaque appel de route dans ce contrôleur.
     * Elle injecte de manière transparente les données requises par la navbar commune (fragment).
     */
    /**
     * Retrouve l'ID de la filière associée au responsable pédagogique connecté.
     * Retourne null si non identifiable (fallback : aucun filtrage).
     */
    private Long getFiliereIdDuResponsable(Principal principal) {
        if (principal == null || principal.getName() == null) return null;
        try {
            return responsablePedagogiqueRepository.findByUserUsername(principal.getName())
                    .map(ResponsablePedagogique::getFiliere)
                    .map(f -> f.getId())
                    .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Vérifie si une réservation concerne la filière donnée.
     */
    private boolean reservationConcerneFiliere(Reservation r, Long filiereId) {
        if (filiereId == null) return true; // pas de filtrage si filière inconnue
        return r.getGroupe() != null
                && r.getGroupe().getNiveau() != null
                && r.getGroupe().getNiveau().getFiliere() != null
                && r.getGroupe().getNiveau().getFiliere().getId().equals(filiereId);
    }

    @ModelAttribute
    public void addNavbarAttributes(Model model, Principal principal) {
        List<Notification> alertesNavbar = new ArrayList<>();

        if (principal != null && principal.getName() != null) {
            try {
                // 1. On tente d'abord de récupérer les vraies notifications système lues/non-lues
                alertesNavbar = notificationService.getNotificationsNonLues(principal.getName());
            } catch (Exception e) {
                System.err.println("Erreur lors de la récupération des notifications : " + e.getMessage());
            }
        }

        // 2. FALLBACK SÉCURISÉ : Si la table des notifications est vide mais qu'il y a des réservations en attente,
        // on génère des notifications virtuelles à la volée pour que la cloche s'active visuellement !
        if (alertesNavbar == null || alertesNavbar.isEmpty()) {
            try {
                Long filiereIdNav = getFiliereIdDuResponsable(principal);
                List<Reservation> enAttente = reservationRepository.findAll().stream()
                        .filter(r -> r.getStatut() != null && "EN_ATTENTE".equalsIgnoreCase(r.getStatut()))
                        .filter(r -> reservationConcerneFiliere(r, filiereIdNav))
                        .collect(Collectors.toList());

                for (Reservation res : enAttente) {
                    String nomProf = (res.getEnseignant() != null) ? res.getEnseignant().getUser().getNom() : "Un enseignant";
                    String nomSalle = (res.getSalle() != null) ? res.getSalle().getNom() : "une salle";
                    
                    Notification notifVirtuelle = new Notification(
                            "Nouvelle demande de réservation par Pr. " + nomProf + " (Salle : " + nomSalle + ")",
                            principal != null ? principal.getName() : "responsable"
                    );
                    alertesNavbar.add(notifVirtuelle);
                }
            } catch (Exception e) {
                System.err.println("Erreur lors de la génération du fallback des notifications : " + e.getMessage());
            }
        }

        // On injecte la liste finale sous le nom exact attendu par votre navbar fragment : "notifs"
        model.addAttribute("notifs", alertesNavbar);
    }

    /**
     * Génère et affiche les statistiques globales du Dashboard.
     */
    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {
        // ── Filtrage par filière du responsable connecté ──────────────────
        Long filiereIdResponsable = getFiliereIdDuResponsable(principal);

        List<Seance> toutesLesSeances = seanceRepository.findAll().stream()
                .filter(s -> filiereIdResponsable == null
                        || (s.getGroupe() != null
                            && s.getGroupe().getNiveau() != null
                            && s.getGroupe().getNiveau().getFiliere() != null
                            && s.getGroupe().getNiveau().getFiliere().getId().equals(filiereIdResponsable)))
                .collect(Collectors.toList());

        long totalSalles = salleRepository.count();
        
        List<Reservation> toutesLesReservations = reservationRepository.findAll();

        List<Reservation> reservationsAttenteListe = toutesLesReservations.stream()
                .filter(r -> r.getStatut() != null && "EN_ATTENTE".equalsIgnoreCase(r.getStatut()))
                .filter(r -> reservationConcerneFiliere(r, filiereIdResponsable))
                .collect(Collectors.toList());

        long reservationsAttente = reservationsAttenteListe.size();
        long totalHeures = toutesLesSeances.size() * 2;
        double occupationGlobale = (totalSalles > 0) ? (toutesLesSeances.size() * 100.0) / (totalSalles * 40) : 0;

        // --- CORRECTION ET SÉCURISATION DES MAPS ---
        
        // 1. Stats par type de salle
        Map<String, Long> statsParType = new HashMap<>();
        for (Seance s : toutesLesSeances) {
            if (s.getSalle() != null && s.getSalle().getType() != null) {
                String typeSalle = s.getSalle().getType().toString();
                statsParType.put(typeSalle, statsParType.getOrDefault(typeSalle, 0L) + 1L);
            }
        }

        LocalDate aujourdhui = LocalDate.now();
        LocalDate debutSemaine = aujourdhui.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate finSemaine = aujourdhui.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        
        long seancesAujourdhui = toutesLesSeances.stream()
                .filter(s -> s.getDate() != null && s.getDate().equals(aujourdhui)).count();
        
        long seancesCetteSemaine = toutesLesSeances.stream()
                .filter(s -> s.getDate() != null && !s.getDate().isBefore(debutSemaine) && !s.getDate().isAfter(finSemaine)).count();
                
        long seancesCeMois = toutesLesSeances.stream()
                .filter(s -> s.getDate() != null && s.getDate().getMonth() == aujourdhui.getMonth() && s.getDate().getYear() == aujourdhui.getYear()).count();

        double tauxJour = (totalSalles > 0) ? (seancesAujourdhui * 100.0) / (totalSalles * 4) : 0;
        double tauxSemaine = (totalSalles > 0) ? (seancesCetteSemaine * 100.0) / (totalSalles * 24) : 0;
        double tauxMois = (totalSalles > 0) ? (seancesCeMois * 100.0) / (totalSalles * 96) : 0;

        // 2. Volume horaire par Enseignant — uniquement les séances publiées (LIBRE)
        Map<String, Long> heuresParEnseignant = new HashMap<>();
        for (Seance s : toutesLesSeances) {
            if (s.getEnseignant() != null
                    && s.getTypePlanification() == TypePlanification.LIBRE) {
                String nomProf = "Pr. "
                        + (s.getEnseignant().getUser().getPrenom() != null ? s.getEnseignant().getUser().getPrenom() : "")
                        + " " + (s.getEnseignant().getUser().getNom() != null ? s.getEnseignant().getUser().getNom() : "Anonyme");
                heuresParEnseignant.put(nomProf, heuresParEnseignant.getOrDefault(nomProf, 0L) + 2L);
            }
        }

        // 3. Volume horaire par Groupe (CORRECTION ICI : getIntitule() au lieu de getNom())
        Map<String, Long> heuresParGroupe = new HashMap<>();
        for (Seance s : toutesLesSeances) {
            if (s.getGroupe() != null && s.getGroupe().getNom() != null) {
                String cleGroupe;
                if (s.getGroupe().getNiveau() != null) {
                    cleGroupe = s.getGroupe().getNom() + " (" + s.getGroupe().getNiveau().getIntitule() + ")";
                } else {
                    cleGroupe = s.getGroupe().getNom();
                }
                heuresParGroupe.put(cleGroupe, heuresParGroupe.getOrDefault(cleGroupe, 0L) + 2L);
            }
        }

        // 4. Volume horaire par Niveau — uniquement les séances publiées (LIBRE)
        Map<String, Long> heuresParNiveau = new HashMap<>();
        for (Seance s : toutesLesSeances) {
            if (s.getGroupe() != null && s.getGroupe().getNiveau() != null
                    && s.getTypePlanification() == TypePlanification.LIBRE) {
                String cle;
                if (s.getGroupe().getNiveau().getFiliere() != null) {
                    cle = s.getGroupe().getNiveau().getIntitule()
                        + " (" + s.getGroupe().getNiveau().getFiliere().getCode() + ")";
                } else {
                    cle = s.getGroupe().getNiveau().getIntitule();
                }
                heuresParNiveau.put(cle, heuresParNiveau.getOrDefault(cle, 0L) + 2L);
            }
        }

        // Injection dans le modèle UI
        model.addAttribute("totalSalles", totalSalles);
        model.addAttribute("reservationsAttente", reservationsAttente);
        model.addAttribute("totalHeures", totalHeures);
        model.addAttribute("tauxOccupation", Math.round(occupationGlobale));
        model.addAttribute("statsParType", statsParType);
        
        model.addAttribute("tauxJour", Math.round(tauxJour));
        model.addAttribute("tauxSemaine", Math.round(tauxSemaine));
        model.addAttribute("tauxMois", Math.round(tauxMois));
        model.addAttribute("heuresParEnseignant", heuresParEnseignant);
        model.addAttribute("heuresParGroupe", heuresParGroupe);
        model.addAttribute("heuresParNiveau", heuresParNiveau);

        model.addAttribute("retards", 0); 
        String responsableName = "Responsable";
        if (principal != null) {
            try {
                responsableName = principal.getName();
            } catch (Exception ignored) {}
        }
        model.addAttribute("ResponsableName", responsableName);

        return "responsable_pedagogique/dashboard";
    }

    /**
     * Exporte la matrice d'occupation des salles au format CSV.
     */
    @GetMapping("/export/salles/csv")
    public void exportSallesCsv(jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"matrice_occupation_fst.csv\"");

        List<Seance> toutesLesSeances = seanceRepository.findAll();
        java.io.PrintWriter writer = response.getWriter();
        writer.write('\ufeff'); 
        writer.println("ID Séance;Date;Heure Début;Heure Fin;Salle;Type Salle;Enseignant;Groupe;Niveau");

        for (Seance s : toutesLesSeances) {
            String date = (s.getDate() != null) ? s.getDate().toString() : "";
            String hDebut = (s.getHeureDebut() != null) ? s.getHeureDebut().toString() : "";
            String hFin = (s.getHeureFin() != null) ? s.getHeureFin().toString() : "";
            String nomSalle = (s.getSalle() != null) ? s.getSalle().getNom() : "N/A";
            String typeSalle = (s.getSalle() != null && s.getSalle().getType() != null) ? s.getSalle().getType().toString() : "N/A";
            String enseignant = (s.getEnseignant() != null) ? s.getEnseignant().getUser().getNom() : "N/A";
            String groupe = (s.getGroupe() != null) ? s.getGroupe().getNom() : "N/A";
            // CORRECTION ICI : getIntitule() au lieu de getNom()
            String niveau = (s.getGroupe() != null && s.getGroupe().getNiveau() != null) ? s.getGroupe().getNiveau().getIntitule() : "N/A";

            writer.println(s.getId() + ";" + date + ";" + hDebut + ";" + hFin + ";" + nomSalle + ";" + typeSalle + ";" + enseignant + ";" + groupe + ";" + niveau);
        }
        writer.flush();
        writer.close();
    }

    /**
     * Exporte le bilan des heures enseignées par intervenant au format Excel (séparateur tabulation).
     */
    @GetMapping("/export/heures/excel")
    public void exportHeuresExcel(jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        response.setContentType("application/vnd.ms-excel; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"bilan_heures_enseignees.xls\"");

        List<Seance> toutesLesSeances = seanceRepository.findAll();
        
        Map<String, Long> heuresParEnseignant = new HashMap<>();
        for (Seance s : toutesLesSeances) {
            if (s.getEnseignant() != null) {
                String nomProf = "Pr. " + (s.getEnseignant().getUser().getPrenom() != null ? s.getEnseignant().getUser().getPrenom() : "") 
                               + " " + (s.getEnseignant().getUser().getNom() != null ? s.getEnseignant().getUser().getNom() : "");
                heuresParEnseignant.put(nomProf, heuresParEnseignant.getOrDefault(nomProf, 0L) + 2L);
            }
        }

        java.io.PrintWriter writer = response.getWriter();
        writer.write('\ufeff');
        writer.println("Enseignant / Intervenant\tVolume Horaire Assuré (H)");

        for (Map.Entry<String, Long> entry : heuresParEnseignant.entrySet()) {
            writer.println(entry.getKey() + "\t" + entry.getValue() + " h");
        }
        writer.flush();
        writer.close();
    }

    /**
     * Prépare la vue d'impression PDF pour l'état des disponibilités.
     */
    @GetMapping("/export/disponibilite/pdf")
    public String exportDisponibilitePdf(Model model, Principal principal) {
        dashboard(model, principal); 
        return "responsable_pedagogique/export_pdf_print";
    }
}