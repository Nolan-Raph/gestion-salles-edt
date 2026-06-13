package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.services.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.stream.Collectors;
import java.time.LocalTime;
import java.time.LocalDate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * API REST pour la gestion opérationnelle des séances de cours.
 * Mis à jour pour supporter la nouvelle arborescence Filière -> Niveau -> Groupe.
 */

@RestController
@RequestMapping("/api/seances")
@CrossOrigin(origins = "*") 
public class SeanceController { 
    
    @Autowired private SeanceRepository seanceRepository;
    @Autowired private IndisponibiliteRepository indisponibiliteRepository;
    @Autowired private MatiereRepository matiereRepository; 
    @Autowired private SalleRepository salleRepository;
    @Autowired private GroupeRepository groupeRepository;
    @Autowired private EnseignantRepository enseignantRepository;
    @Autowired private EmailService emailService;

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public ResponseEntity<?> createSeance(@RequestBody Seance seance, @RequestParam(value = "forcer", defaultValue = "false") boolean forcer) {
        
        Matiere matiere = matiereRepository.findById(seance.getMatiere().getId())
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Salle salle = salleRepository.findById(seance.getSalle().getId())
                .orElseThrow(() -> new RuntimeException("Salle non trouvée"));
        Groupe groupe = groupeRepository.findById(seance.getGroupe().getId())
                .orElseThrow(() -> new RuntimeException("Groupe non trouvé"));
        Enseignant enseignant = enseignantRepository.findById(seance.getEnseignant().getId())
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));

        LocalDateTime debutSeance = LocalDateTime.of(seance.getDate(), seance.getHeureDebut());
        LocalDateTime finSeance = LocalDateTime.of(seance.getDate(), seance.getHeureFin());

        boolean estUneModification = (seance.getId() != null);

        // --- 1. VÉRIFICATION DES INDISPONIBILITÉS / MAINTENANCE ---
        List<Indisponibilite> indispos = indisponibiliteRepository.findConflitsIndisponibilite(
            salle.getId(), debutSeance, finSeance
        );
        if (!indispos.isEmpty()) {
            Indisponibilite activeIndispo = indispos.get(0);
            return ResponseEntity.badRequest().body("❌ Impossible de planifier : La salle '" + salle.getNom() + "' est en maintenance. Motif : " + activeIndispo.getMotif());
        }
        
        // --- 2. VÉRIFICATION DES QUOTAS HORAIRES ---
        if (!estUneModification) {
            long nbSeances = seanceRepository.countByMatiereId(matiere.getId());
            if ((nbSeances + 1) * 2 > matiere.getVolumeHoraire()) {
                return ResponseEntity.badRequest().body("❌ Quota de volume horaire atteint pour la matière : " + matiere.getNom());
            }
        }

        // --- 3. BLOCAGE STRICT : CAPACITÉ DE LA SALLE ---
        if (groupe.getEffectifReduit() > salle.getCapacite()) {
            return ResponseEntity.badRequest().body("❌ Erreur de Capacité : La salle '" + salle.getNom() + "' est trop petite (" + salle.getCapacite() + " places) pour accueillir l'effectif du groupe '" + groupe.getNom() + "' (" + groupe.getEffectifReduit() + " étudiants).");
        }

        // --- 4. DÉTECTION DES CONFLITS D'EDT ---
        
        // A. Occupation de la Salle
        List<Seance> conflitsSalle = seanceRepository.findConflitsSalle(
            seance.getDate(), seance.getHeureDebut(), seance.getHeureFin(), salle.getId()
        );
        if (!conflitsSalle.isEmpty()) {
            boolean reelConflit = !estUneModification || conflitsSalle.stream().anyMatch(c -> !c.getId().equals(seance.getId()));
            if (reelConflit) {
                return ResponseEntity.badRequest().body("❌ Conflit de Salle : La salle '" + salle.getNom() + "' est déjà réservée sur ce créneau horaire !");
            }
        }

        // B. Occupation de l'Enseignant
        List<Seance> conflitsEnseignant = seanceRepository.findConflitsEnseignant(
            seance.getDate(), seance.getHeureDebut(), seance.getHeureFin(), enseignant.getId()
        );
        if (!conflitsEnseignant.isEmpty()) {
            boolean reelConflit = !estUneModification || conflitsEnseignant.stream().anyMatch(c -> !c.getId().equals(seance.getId()));
            if (reelConflit) {
                return ResponseEntity.badRequest().body("❌ Conflit d'Enseignant : Pr. " + enseignant.getUser().getNom() + " a déjà un autre cours programmé à cette heure !");
            }
        }

        // C. Occupation du Groupe (Adaptée à la nouvelle arborescence Filière -> Niveau -> Groupe)
        List<Seance> conflitsNiveauGlobal = seanceRepository.findAll().stream()
                .filter(s -> s.getDate().equals(seance.getDate()) &&
                        !(s.getHeureDebut().isAfter(seance.getHeureFin()) || s.getHeureFin().isBefore(seance.getHeureDebut())))
                .collect(Collectors.toList());

        for (Seance s : conflitsNiveauGlobal) {
            if (estUneModification && s.getId().equals(seance.getId())) {
                continue;
            }
            
            if (s.getGroupe().getId().equals(groupe.getId())) {
                return ResponseEntity.badRequest().body("❌ Conflit de Groupe : Le groupe '" + groupe.getNom() + "' suit déjà un autre enseignement sur ce créneau !");
            }
            
            // On vérifie que le conflit structurel a lieu dans le même Niveau et la même Filière
            if (s.getGroupe().getNiveau() != null && groupe.getNiveau() != null &&
                s.getGroupe().getNiveau().getId().equals(groupe.getNiveau().getId())) {
                
                if (groupe.getNom().equalsIgnoreCase("Section Entière")) {
                    return ResponseEntity.badRequest().body("❌ Conflit Structurel : Impossible de planifier la 'Section Entière' car le sous-groupe '" + s.getGroupe().getNom() + "' a déjà un cours de " + s.getMatiere().getNom() + ".");
                }
                if (s.getGroupe().getNom().equalsIgnoreCase("Section Entière")) {
                    return ResponseEntity.badRequest().body("❌ Conflit Structurel : Le '" + groupe.getNom() + "' ne peut pas être planifié car la 'Section Entière' de ce niveau est déjà mobilisée en cours magistral.");
                }
            }
        }

        // --- 5. AVERTISSEMENT : SOUS-UTILISATION DE LA SALLE ---
        if (salle.getCapacite() > (2 * groupe.getEffectifReduit()) && !forcer) {
            Map<String, Object> warningResponse = new HashMap<>();
            warningResponse.put("isWarning", true);
            warningResponse.put("message", "⚠️ Attention - Sous-utilisation détectée : La salle '" + salle.getNom() + "' est trop grande (" + salle.getCapacite() + " places) pour l'effectif réduit de ce groupe (" + groupe.getEffectifReduit() + " étudiants). Voulez-vous tout de même confirmer ?");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(warningResponse);
        }

        // --- 6. ENREGISTREMENT ---
        seance.setMatiere(matiere);
        seance.setSalle(salle);
        seance.setGroupe(groupe);
        seance.setEnseignant(enseignant);

        Seance savedSeance = seanceRepository.save(seance);

        // --- 7. NOTIFICATIONS E-MAILS ---
        String sujet = estUneModification ? "⚠️ [EDT FST Settat] Modification de votre séance" : "📅 [EDT FST Settat] Nouvelle séance planifiée";
        String messageIntro = estUneModification ? "Bonjour,\n\nUne séance à laquelle vous participez a été modifiée par le Responsable Pédagogique. Voici les détails mis à jour :\n\n" 
                                                 : "Bonjour,\n\nUne nouvelle séance vient d'être planifiée dans votre emploi du temps :\n\n";
        
        String corpsMail = messageIntro + emailService.genererDetailsSeance(savedSeance) + "\nCordialement,\nService de Planification - FST Settat.";

        if (savedSeance.getEnseignant() != null && savedSeance.getEnseignant().getUser().getUsername() != null) {
            emailService.envoyerNotificationIndividuelle(savedSeance.getEnseignant().getUser().getUsername(), sujet, corpsMail);
        }

        if (savedSeance.getGroupe() != null) {
            emailService.notifierEtudiantsPourSeance(savedSeance, sujet, corpsMail);
        }

        return ResponseEntity.ok(savedSeance);
    }

    @GetMapping
    public List<Seance> getAllSeances() { return seanceRepository.findAll(); }

    /**
     * REST API pour alimenter FullCalendar de manière transparente avec l'arborescence complète.
     */
    @GetMapping("/events")
    public List<Map<String, Object>> getEventsForCalendar() {
        List<Seance> seances = seanceRepository.findAll();
        List<Map<String, Object>> events = new ArrayList<>();

        for (Seance s : seances) {
            if (s.getDate() != null && s.getHeureDebut() != null && s.getHeureFin() != null) {
                Map<String, Object> event = new HashMap<>();
                event.put("id", s.getId());
                
                String title = s.getMatiere().getNom() + " [" + s.getGroupe().getNom() + "] - " + s.getSalle().getNom();
                event.put("title", title);
                event.put("start", s.getDate().toString() + "T" + s.getHeureDebut());
                event.put("end", s.getDate().toString() + "T" + s.getHeureFin());
                
                // extendedProps — IDs pour filtres + noms pour affichage calendrier
                Map<String, Object> props = new HashMap<>();
                props.put("type",        s.getType());
                props.put("matiereId",   s.getMatiere()    != null ? s.getMatiere().getId()    : null);
                props.put("matiereNom",  s.getMatiere()    != null ? s.getMatiere().getNom()   : "");
                props.put("enseignantId",s.getEnseignant() != null ? s.getEnseignant().getId() : null);
                props.put("salleId",     s.getSalle()      != null ? s.getSalle().getId()      : null);
                props.put("salleNom",    s.getSalle()      != null ? s.getSalle().getNom()     : "");
                props.put("groupeId",    s.getGroupe()     != null ? s.getGroupe().getId()     : null);
                props.put("groupeNom",   s.getGroupe()     != null ? s.getGroupe().getNom()    : "");

                // Nom enseignant
                if (s.getEnseignant() != null && s.getEnseignant().getUser() != null) {
                    props.put("enseignantNom", "Pr. " + s.getEnseignant().getUser().getNom()
                            + " " + (s.getEnseignant().getUser().getPrenom() != null
                                     ? s.getEnseignant().getUser().getPrenom() : ""));
                } else {
                    props.put("enseignantNom", "");
                }

                // Niveau et filière
                if (s.getGroupe() != null && s.getGroupe().getNiveau() != null) {
                    props.put("niveauId",  s.getGroupe().getNiveau().getId());
                    props.put("niveauNom", s.getGroupe().getNiveau().getIntitule());
                    if (s.getGroupe().getNiveau().getFiliere() != null) {
                        props.put("filiereId",  s.getGroupe().getNiveau().getFiliere().getId());
                        props.put("filiereNom", s.getGroupe().getNiveau().getFiliere().getNom());
                    }
                }

                event.put("extendedProps", props);

                if ("TP".equals(s.getType())) {
                    event.put("backgroundColor", "#27ae60"); 
                    event.put("borderColor", "#218c4e");
                } else if ("TD".equals(s.getType())) {
                    event.put("backgroundColor", "#e67e22"); 
                    event.put("borderColor", "#d35400");
                } else {
                    event.put("backgroundColor", "#2980b9"); 
                    event.put("borderColor", "#2c3e50");
                }
                events.add(event);
            }
        }
        return events;
    }

    /**
     * PATCH /api/seances/{id}/move
     * Déplace ou redimensionne une séance via drag-and-drop FullCalendar.
     * Vérifie les conflits avant d'enregistrer.
     */
    @PatchMapping("/{id}/move")
    @PreAuthorize("hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public ResponseEntity<?> moveSeance(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            Seance seance = seanceRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Séance introuvable."));

            LocalDate   newDate  = LocalDate.parse(body.get("date"));
            LocalTime   newDebut = LocalTime.parse(body.get("heureDebut"));
            LocalTime   newFin   = LocalTime.parse(body.get("heureFin"));

            // Validation chronologique
            if (!newFin.isAfter(newDebut)) {
                return ResponseEntity.badRequest()
                        .body("L'heure de fin doit être après l'heure de début.");
            }

            // Vérification conflit salle (en excluant la séance elle-même)
            List<Seance> conflitsSalle = seanceRepository.findConflitsSalle(
                    newDate, newDebut, newFin, seance.getSalle().getId());
            boolean reelConflitSalle = conflitsSalle.stream()
                    .anyMatch(c -> !c.getId().equals(id));
            if (reelConflitSalle) {
                return ResponseEntity.badRequest()
                        .body("🛑 Conflit de salle : " + seance.getSalle().getNom()
                                + " est déjà occupée sur ce créneau.");
            }

            // Vérification conflit enseignant
            List<Seance> conflitsEns = seanceRepository.findConflitsEnseignant(
                    newDate, newDebut, newFin, seance.getEnseignant().getId());
            boolean reelConflitEns = conflitsEns.stream()
                    .anyMatch(c -> !c.getId().equals(id));
            if (reelConflitEns) {
                String profNom = seance.getEnseignant().getUser() != null
                        ? "Pr. " + seance.getEnseignant().getUser().getNom() : "L'enseignant";
                return ResponseEntity.badRequest()
                        .body("🛑 Conflit enseignant : " + profNom
                                + " est déjà planifié sur ce créneau.");
            }

            // Mise à jour
            seance.setDate(newDate);
            seance.setHeureDebut(newDebut);
            seance.setHeureFin(newFin);
            seanceRepository.save(seance);

            // Notification email
            String sujet = "🔄 [EDT FST Settat] Modification de votre séance";
            String corps = "Bonjour,Une séance a été déplacée :"
                    + emailService.genererDetailsSeance(seance)
                    + "Cordialement,Service de Planification - FST Settat.";
            if (seance.getEnseignant().getUser().getUsername() != null) {
                emailService.envoyerNotificationIndividuelle(
                        seance.getEnseignant().getUser().getUsername(), sujet, corps);
            }

            return ResponseEntity.ok(Map.of("message", "Séance déplacée avec succès."));

        } catch (Exception e) {
            return ResponseEntity.status(500).body("Erreur : " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public ResponseEntity<?> deleteSeance(@PathVariable Long id) {
        Seance seanceAnnulee = seanceRepository.findById(id).orElse(null);
        if (seanceAnnulee == null) {
            return ResponseEntity.notFound().build();
        }
        
        String sujet = "❌ [EDT FST Settat] Annulation de séance";
        String corpsMail = "Bonjour,\n\nWe vous informons que la séance suivante a été ANNULÉE par le Responsable Pédagogique :\n\n"
                         + emailService.genererDetailsSeance(seanceAnnulee) 
                         + "\nVeuillez ne pas vous déplacer.\n\nCordialement,\nService de Planification - FST Settat.";

        if (seanceAnnulee.getEnseignant() != null && seanceAnnulee.getEnseignant().getUser().getUsername() != null) {
            emailService.envoyerNotificationIndividuelle(seanceAnnulee.getEnseignant().getUser().getUsername(), sujet, corpsMail);
        }
        
        if (seanceAnnulee.getGroupe() != null) {
            emailService.notifierEtudiantsPourSeance(seanceAnnulee, sujet, corpsMail);
        }

        seanceRepository.deleteById(id);
        return ResponseEntity.ok().body("{\"message\":\"Séance supprimée avec succès.\"}");
    }

    @GetMapping("/groupe/{id}")
    public List<Seance> getByGroupe(@PathVariable Long id) { return seanceRepository.findByGroupeId(id); }

    @GetMapping("/enseignant/{id}")
    public List<Seance> getByEnseignant(@PathVariable Long id) { return seanceRepository.findByEnseignantId(id); }

    @GetMapping("/salle/{id}")
    public List<Seance> getBySalle(@PathVariable Long id) { return seanceRepository.findBySalleId(id); } 
}