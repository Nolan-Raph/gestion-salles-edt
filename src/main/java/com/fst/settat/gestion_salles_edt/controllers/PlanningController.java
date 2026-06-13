package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.services.ConflitService;
import com.fst.settat.gestion_salles_edt.services.EmailService;
import com.fst.settat.gestion_salles_edt.services.PlanningPdfExporter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/responsable_pedagogique/planning")
public class PlanningController {

    @Autowired private SeanceRepository     seanceRepository;
    @Autowired private SalleRepository      salleRepository;
    @Autowired private EnseignantRepository enseignantRepository;
    @Autowired private MatiereRepository    matiereRepository;
    @Autowired private GroupeRepository     groupeRepository;
    @Autowired private NiveauRepository     niveauRepository;
    @Autowired private FiliereRepository    filiereRepository;
    @Autowired private UserRepository       userRepository;
    @Autowired private EmailService         emailService;
    @Autowired private ConflitService       conflitService;

    // ── Helper : filière du responsable connecté ──────────────────────────────
    private Filiere getFiliereDuResponsable(Principal principal) {
        if (principal == null) return null;
        User user = userRepository.findByUsername(principal.getName()).orElse(null);
        if (user == null) return null;
        return filiereRepository.findAll().stream()
                .filter(f -> f.getResponsableFiliere() != null
                        && f.getResponsableFiliere().getUser() != null
                        && f.getResponsableFiliere().getUser().getId().equals(user.getId()))
                .findFirst().orElse(null);
    }

    @ModelAttribute("enseignants")
    public List<Enseignant> populateEnseignants() { return enseignantRepository.findAll(); }

    @ModelAttribute("salles")
    public List<Salle> populateSalles()           { return salleRepository.findAll(); }

    // ── GET principal ─────────────────────────────────────────────────────────
    @GetMapping
    public String afficherPlanning(
            @RequestParam(value = "filiereId",    required = false) Long filiereId,
            @RequestParam(value = "niveauId",     required = false) Long niveauId,
            @RequestParam(value = "groupeId",     required = false) Long groupeId,
            @RequestParam(value = "enseignantId", required = false) Long enseignantId,
            @RequestParam(value = "salleId",      required = false) Long salleId,
            Model model, Principal principal) {

        Filiere filiereResponsable = getFiliereDuResponsable(principal);
        model.addAttribute("filieres", filiereRepository.findAll());

        Long filiereEffective = (filiereId != null && filiereId > 0) ? filiereId
                : (filiereResponsable != null ? filiereResponsable.getId() : null);

        List<Niveau> niveauxDisponibles = filiereEffective != null
                ? niveauRepository.findByFiliereId(filiereEffective)
                : niveauRepository.findAll();
        model.addAttribute("niveauxDisponibles", niveauxDisponibles);

        List<Groupe> groupesDisponibles = (niveauId != null && niveauId > 0)
                ? groupeRepository.findByNiveauId(niveauId)
                : (filiereEffective != null
                    ? groupeRepository.findAll().stream()
                        .filter(g -> g.getNiveau() != null
                                && g.getNiveau().getFiliere() != null
                                && g.getNiveau().getFiliere().getId().equals(filiereEffective))
                        .collect(Collectors.toList())
                    : groupeRepository.findAll());
        model.addAttribute("groupesDisponibles", groupesDisponibles);

        List<Matiere> matieres = filiereResponsable != null
                ? matiereRepository.findByNiveauFiliereId(filiereResponsable.getId())
                : matiereRepository.findAll();
        if (niveauId != null && niveauId > 0) {
            matieres = matieres.stream()
                    .filter(m -> m.getNiveau() != null && m.getNiveau().getId().equals(niveauId))
                    .collect(Collectors.toList());
        }
        model.addAttribute("matieres", matieres);

        List<Seance> seances = seanceRepository.findAll().stream()
                .filter(s -> s.getTypePlanification() == TypePlanification.LIBRE)
                .filter(s -> s.getGroupe() != null
                        && s.getGroupe().getNiveau() != null
                        && s.getGroupe().getNiveau().getFiliere() != null)
                .filter(s -> filiereResponsable == null
                        || s.getGroupe().getNiveau().getFiliere().getId()
                               .equals(filiereResponsable.getId()))
                .collect(Collectors.toList());
        model.addAttribute("seances", seances);

        model.addAttribute("filiereIdSelectionne",    filiereId    != null ? filiereId    : 0L);
        model.addAttribute("niveauIdSelectionne",     niveauId     != null ? niveauId     : 0L);
        model.addAttribute("groupeIdSelectionne",     groupeId     != null ? groupeId     : 0L);
        model.addAttribute("enseignantIdSelectionne", enseignantId != null ? enseignantId : 0L);
        model.addAttribute("salleIdSelectionne",      salleId      != null ? salleId      : 0L);

        if (!model.containsAttribute("nouvelleSeance")) {
            Seance s = new Seance();
            s.setTypePlanification(TypePlanification.LIBRE);
            model.addAttribute("nouvelleSeance", s);
        }

        return "responsable_pedagogique/emploi-du-temps";
    }

    // ── APIs cascades ─────────────────────────────────────────────────────────
    @GetMapping("/api/niveaux-par-filiere")
    @ResponseBody
    public List<Niveau> getNiveauxParFiliere(@RequestParam Long filiereId) {
        return niveauRepository.findByFiliereId(filiereId);
    }

    @GetMapping("/api/groupes-par-niveau")
    @ResponseBody
    public List<Groupe> getGroupesParNiveau(@RequestParam Long niveauId) {
        return groupeRepository.findByNiveauId(niveauId);
    }

    @GetMapping("/api/matieres-par-niveau")
    @ResponseBody
    public List<Map<String, Object>> getMatieresParNiveau(@RequestParam Long niveauId) {
        return matiereRepository.findAll().stream()
                .filter(m -> m.getNiveau() != null && m.getNiveau().getId().equals(niveauId))
                .map(m -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id",       m.getId());
                    map.put("nom",      m.getNom());
                    map.put("semestre", m.getSemestre());
                    Enseignant ens = m.getEnseignantResponsable();
                    if (ens != null) {
                        map.put("enseignantId",  ens.getId());
                        map.put("enseignantNom", "Pr. " + ens.getUser().getNom()
                                + " " + ens.getUser().getPrenom());
                    } else {
                        map.put("enseignantId",  null);
                        map.put("enseignantNom", null);
                    }
                    return map;
                }).collect(Collectors.toList());
    }

    // ── API : vérification conflits côté client (AJAX avant soumission) ───────
    /**
     * Appelé en AJAX depuis le formulaire pour afficher les conflits
     * AVANT que l'utilisateur valide. Retourne un JSON avec le résultat.
     */
    @PostMapping("/api/verifier-conflits")
    @ResponseBody
    public Map<String, Object> verifierConflits(
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String heureDebut,
            @RequestParam(required = false) String heureFin,
            @RequestParam(required = false) Long salleId,
            @RequestParam(required = false) Long enseignantId,
            @RequestParam(required = false) Long groupeId,
            @RequestParam(required = false) Long seanceId) {

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("message", "");
        result.put("avertissement", "");

        try {
            if (date == null || heureDebut == null || heureFin == null) {
                return result;
            }

            LocalDate ld   = java.time.LocalDate.parse(date);
            LocalTime ldb  = java.time.LocalTime.parse(heureDebut);
            LocalTime lfin = java.time.LocalTime.parse(heureFin);

            Seance tmp = new Seance();
            tmp.setId(seanceId);
            tmp.setDate(ld);
            tmp.setHeureDebut(ldb);
            tmp.setHeureFin(lfin);
            tmp.setTypePlanification(TypePlanification.LIBRE);

            if (salleId != null) {
                Salle s = new Salle(); s.setId(salleId); tmp.setSalle(s);
            }
            if (enseignantId != null) {
                Enseignant e = new Enseignant(); e.setId(enseignantId); tmp.setEnseignant(e);
            }
            if (groupeId != null && groupeId > 0) {
                Groupe g = new Groupe(); g.setId(groupeId); tmp.setGroupe(g);
            }

            Optional<String> conflit = conflitService.verifierTousConflitsLibre(tmp);
            if (conflit.isPresent()) {
                result.put("ok", false);
                result.put("message", conflit.get());
                return result;
            }

            // Vérification sous-utilisation (avertissement seulement)
            if (salleId != null && groupeId != null && groupeId > 0) {
                Optional<String> avert = conflitService.avertissementSousUtilisation(salleId, groupeId);
                avert.ifPresent(a -> result.put("avertissement", a));
            }

        } catch (Exception e) {
            result.put("ok", true); // On laisse passer si erreur de parsing
        }

        return result;
    }

    // ── POST save ─────────────────────────────────────────────────────────────
    @PostMapping("/save")
    public String saveSeance(@ModelAttribute("nouvelleSeance") Seance seance,
                             RedirectAttributes ra) {
        try {
            if (seance.getSalle() == null || seance.getSalle().getId() == null
                    || seance.getEnseignant() == null || seance.getEnseignant().getId() == null) {
                ra.addFlashAttribute("error", "Sélection incomplète (salle ou enseignant manquant).");
                return "redirect:/responsable_pedagogique/planning";
            }

            // ── FIX FK constraint : groupe null → chercher ou créer "Section Entière" ──
            if (seance.getGroupe() == null
                    || seance.getGroupe().getId() == null
                    || seance.getGroupe().getId() == 0) {

                // Pour un CM, on cherche le groupe "Section Entière" du niveau
                // Mais le niveau vient de la matière
                if (seance.getMatiere() != null && seance.getMatiere().getId() != null) {
                    Matiere mat = matiereRepository.findById(seance.getMatiere().getId()).orElse(null);
                    if (mat != null && mat.getNiveau() != null) {
                        Long niveauId = mat.getNiveau().getId();
                        Groupe sectionEntiere = groupeRepository.findByNiveauId(niveauId).stream()
                                .filter(g -> g.getNom().toLowerCase().contains("section entière")
                                          || g.getNom().toLowerCase().contains("section entiere"))
                                .findFirst()
                                .orElseGet(() -> {
                                    // Crée le groupe "Section Entière" s'il n'existe pas
                                    Groupe nouveau = new Groupe();
                                    nouveau.setNom("Section Entière");
                                    nouveau.setNiveau(mat.getNiveau());
                                    return groupeRepository.save(nouveau);
                                });
                        seance.setGroupe(sectionEntiere);
                    } else {
                        ra.addFlashAttribute("error", "Impossible de déterminer le niveau de la matière.");
                        return "redirect:/responsable_pedagogique/planning";
                    }
                } else {
                    ra.addFlashAttribute("error", "Veuillez sélectionner une matière.");
                    return "redirect:/responsable_pedagogique/planning";
                }
            }

            Salle salle         = salleRepository.findById(seance.getSalle().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Salle introuvable."));
            Enseignant enseignant = enseignantRepository.findById(seance.getEnseignant().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Enseignant introuvable."));
            Groupe groupe       = groupeRepository.findById(seance.getGroupe().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Groupe introuvable."));

            seance.setSalle(salle);
            seance.setEnseignant(enseignant);
            seance.setGroupe(groupe);
            seance.setTypePlanification(TypePlanification.LIBRE);

            if (seance.getMatiere() != null && seance.getMatiere().getId() != null) {
                seance.setMatiere(matiereRepository.findById(seance.getMatiere().getId())
                        .orElse(seance.getMatiere()));
            }

            // ── Vérification des conflits via ConflitService ──────────────────
            Optional<String> conflit = conflitService.verifierTousConflitsLibre(seance);
            if (conflit.isPresent()) {
                ra.addFlashAttribute("error", conflit.get());
                return "redirect:/responsable_pedagogique/planning";
            }

            boolean isModif = seance.getId() != null;
            String ancienDetails = isModif
                    ? seanceRepository.findById(seance.getId())
                        .map(emailService::genererDetailsSeance).orElse("")
                    : "";

            seanceRepository.save(seance);
            ra.addFlashAttribute("success", isModif ? "Séance modifiée avec succès." : "Séance planifiée avec succès.");

            // Notifications email
            String sujet = isModif ? "🚨 Modification EDT" : "📅 Nouvelle séance planifiée";
            String mail  = "Bonjour,\n\n"
                    + (isModif ? "❌ Anciens détails :\n" + ancienDetails + "\n\n" : "")
                    + "✅ Détails :\n" + emailService.genererDetailsSeance(seance)
                    + "\nCordialement,\nFST Settat.";

            if (enseignant.getUser() != null && enseignant.getUser().getUsername() != null
                    && enseignant.getUser().getUsername().contains("@")) {
                emailService.envoyerNotificationIndividuelle(
                        enseignant.getUser().getUsername(), sujet, mail);
            }
            emailService.notifierEtudiantsDuGroupe(groupe.getId(), sujet, mail);

        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/responsable_pedagogique/planning";
    }

    // ── DELETE ────────────────────────────────────────────────────────────────
    @GetMapping("/delete/{id}")
    public String deleteSeance(@PathVariable Long id, RedirectAttributes ra) {
        try {
            seanceRepository.findById(id).ifPresent(s -> {
                String sujet = "❌ Annulation séance";
                String mail  = "Séance annulée :\n\n" + emailService.genererDetailsSeance(s);
                if (s.getEnseignant() != null && s.getEnseignant().getUser() != null)
                    emailService.envoyerNotificationIndividuelle(
                            s.getEnseignant().getUser().getUsername(), sujet, mail);
                if (s.getGroupe() != null)
                    emailService.notifierEtudiantsDuGroupe(s.getGroupe().getId(), sujet, mail);
            });
            seanceRepository.deleteById(id);
            ra.addFlashAttribute("success", "Séance supprimée.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur lors de la suppression.");
        }
        return "redirect:/responsable_pedagogique/planning";
    }

    // ── Export PDF ────────────────────────────────────────────────────────────
    @GetMapping("/export/pdf")
    public void exportToPDF(HttpServletResponse response, Principal principal) throws IOException {
        Filiere f = getFiliereDuResponsable(principal);
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=planning_fst_settat.pdf");
        List<Seance> list = seanceRepository.findAll().stream()
                .filter(s -> s.getTypePlanification() == TypePlanification.LIBRE)
                .filter(s -> s.getGroupe() != null
                        && s.getGroupe().getNiveau() != null
                        && s.getGroupe().getNiveau().getFiliere() != null)
                .filter(s -> f == null
                        || s.getGroupe().getNiveau().getFiliere().getId().equals(f.getId()))
                .collect(Collectors.toList());
        new PlanningPdfExporter(list).export(response, false, f != null ? f.getNom() : "Global");
    }
}