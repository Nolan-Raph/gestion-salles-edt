package com.fst.settat.gestion_salles_edt.controllers.controllerEDT;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.services.ConflitService;
import com.fst.settat.gestion_salles_edt.services.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/responsable_pedagogique/edt-permanent")
public class EmploiDuTempsPermanentController {

    @Autowired private SeanceRepository          seanceRepository;
    @Autowired private FiliereRepository         filiereRepository;
    @Autowired private NiveauRepository          niveauRepository;
    @Autowired private GroupeRepository          groupeRepository;
    @Autowired private EnseignantRepository      enseignantRepository;
    @Autowired private SalleRepository           salleRepository;
    @Autowired private MatiereRepository         matiereRepository;
    @Autowired private IndisponibiliteRepository indisponibiliteRepository;
    @Autowired private UserRepository            userRepository;
    @Autowired private EmailService              emailService;
    @Autowired private ConflitService            conflitService;

    // ── Helpers ───────────────────────────────────────────────────────────────
    private Filiere getFiliereDuResponsable(Principal principal) {
        if (principal == null) return null;
        return userRepository.findByUsername(principal.getName())
                .map(user -> filiereRepository.findAll().stream()
                        .filter(f -> f.getResponsableFiliere() != null
                                && f.getResponsableFiliere().getUser() != null
                                && f.getResponsableFiliere().getUser().getId().equals(user.getId()))
                        .findFirst().orElse(null))
                .orElse(null);
    }

    private Groupe getOuCreerSectionEntiere(Niveau niveau) {
        return groupeRepository.findByNiveauId(niveau.getId()).stream()
                .filter(g -> g.getNom().equalsIgnoreCase("Section Entière"))
                .findFirst()
                .orElseGet(() -> {
                    Groupe se = new Groupe();
                    se.setNom("Section Entière");
                    se.setNiveau(niveau);
                    return groupeRepository.save(se);
                });
    }

    // ── ModelAttributes ───────────────────────────────────────────────────────
    @ModelAttribute("salles")
    public List<Salle> populateSalles() { return salleRepository.findAll(); }

    @ModelAttribute("jours")
    public DayOfWeek[] populateJours() {
        return new DayOfWeek[]{
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY
        };
    }

    // ── GET principal ─────────────────────────────────────────────────────────
    @GetMapping
    public String afficherGestionEDT(
            @RequestParam(value = "niveauId", required = false) Long     niveauId,
            @RequestParam(value = "semestre", required = false) String   semestre,
            @RequestParam(value = "jour",     required = false) DayOfWeek jour,
            Model model, Principal principal) {

        Filiere filiere = getFiliereDuResponsable(principal);
        model.addAttribute("filiereResponsable", filiere);

        if (filiere == null) {
            model.addAttribute("seances", List.of());
            model.addAttribute("erreurFiliere", "Aucune filière ne vous est assignée.");
            if (!model.containsAttribute("nouvelleSeancePermanent")) {
                Seance s = new Seance(); s.setTypePlanification(TypePlanification.PERMANENT);
                model.addAttribute("nouvelleSeancePermanent", s);
            }
            return "responsable_pedagogique/edt-permanent";
        }

        List<Niveau> niveaux = niveauRepository.findByFiliereId(filiere.getId());
        model.addAttribute("niveauxDisponibles", niveaux);

        Niveau niveauSelectionne = (niveauId != null && niveauId > 0)
                ? niveaux.stream().filter(n -> n.getId().equals(niveauId)).findFirst().orElse(null)
                : null;
        model.addAttribute("niveauSelectionne",  niveauSelectionne);
        model.addAttribute("niveauIdSelectionne", niveauId);

        List<String> semestres = matiereRepository.findByNiveauFiliereId(filiere.getId()).stream()
                .map(Matiere::getSemestre).filter(s -> s != null && !s.isBlank())
                .distinct().sorted().collect(Collectors.toList());
        model.addAttribute("semestres",          semestres);
        model.addAttribute("semestreSelectionne", semestre);

        List<Matiere> matieres = matiereRepository.findByNiveauFiliereId(filiere.getId());
        if (semestre != null && !semestre.isBlank())
            matieres = matieres.stream().filter(m -> semestre.equalsIgnoreCase(m.getSemestre()))
                    .collect(Collectors.toList());
        if (niveauId != null && niveauId > 0)
            matieres = matieres.stream()
                    .filter(m -> m.getNiveau() != null && m.getNiveau().getId().equals(niveauId))
                    .collect(Collectors.toList());
        model.addAttribute("matieres", matieres);

        // Enseignants : tous les enseignants qui ont au moins une matière dans cette filière
        List<Enseignant> enseignants = matiereRepository.findByNiveauFiliereId(filiere.getId())
                .stream().map(Matiere::getEnseignantResponsable)
                .filter(java.util.Objects::nonNull).distinct()
                .collect(Collectors.toList());
        // Fallback : tous les enseignants si aucune matière affectée
        if (enseignants.isEmpty()) enseignants = enseignantRepository.findAll();
        model.addAttribute("enseignants", enseignants);

        List<Seance> seancesPermanentes = seanceRepository.findAll().stream()
                .filter(s -> s.getTypePlanification() == TypePlanification.PERMANENT
                        && s.getGroupe() != null && s.getGroupe().getNiveau() != null
                        && s.getGroupe().getNiveau().getFiliere() != null
                        && s.getGroupe().getNiveau().getFiliere().getId().equals(filiere.getId()))
                .collect(Collectors.toList());

        if (niveauId != null && niveauId > 0)
            seancesPermanentes = seancesPermanentes.stream()
                    .filter(s -> s.getGroupe().getNiveau().getId().equals(niveauId))
                    .collect(Collectors.toList());

        if (jour != null)
            seancesPermanentes = seancesPermanentes.stream()
                    .filter(s -> s.getJourSemaine() == jour).collect(Collectors.toList());

        model.addAttribute("seances", seancesPermanentes);

        if (!model.containsAttribute("nouvelleSeancePermanent")) {
            Seance s = new Seance(); s.setTypePlanification(TypePlanification.PERMANENT);
            model.addAttribute("nouvelleSeancePermanent", s);
        }

        return "responsable_pedagogique/edt-permanent";
    }

    // ── API groupes par niveau ─────────────────────────────────────────────────
    @GetMapping("/api/groupes-par-niveau")
    @ResponseBody
    public List<Groupe> getGroupesParNiveau(@RequestParam Long niveauId) {
        return groupeRepository.findByNiveauId(niveauId).stream()
                .filter(g -> !g.getNom().equalsIgnoreCase("Section Entière"))
                .collect(Collectors.toList());
    }

    // ── POST save séance permanente ────────────────────────────────────────────
    @PostMapping("/save")
    public String saveSeancePermanent(
            @ModelAttribute("nouvelleSeancePermanent") Seance seance,
            @RequestParam("groupeIdForm")        Long  groupeId,
            @RequestParam("enseignantId")         Long  enseignantId,
            @RequestParam("filiereIdSelectionne") Long  filiereId,
            @RequestParam("niveauIdSelectionne")  Long  niveauId,
            RedirectAttributes ra) {

        String redirectBase = "redirect:/responsable_pedagogique/edt-permanent?niveauId=" + niveauId;

        try {
            Niveau niveau = niveauRepository.findById(niveauId)
                    .orElseThrow(() -> new IllegalArgumentException("Niveau introuvable."));

            String typeSeance = seance.getType();
            Groupe g;
            if ("COURS".equals(typeSeance)) {
                g = getOuCreerSectionEntiere(niveau);
            } else {
                if (groupeId == null || groupeId == 0) {
                    ra.addFlashAttribute("error", "Veuillez sélectionner un groupe pour " + typeSeance + ".");
                    return redirectBase;
                }
                g = groupeRepository.findById(groupeId)
                        .orElseThrow(() -> new IllegalArgumentException("Groupe introuvable."));
            }

            if (enseignantId == null || enseignantId == 0) {
                ra.addFlashAttribute("error", "Aucun enseignant sélectionné.");
                return redirectBase;
            }

            // enseignantId peut être l'id de l'Enseignant ou l'id du User — on gère les deux
            Enseignant profTarget = enseignantRepository.findById(enseignantId)
                    .orElseGet(() -> enseignantRepository.findByUserId(enseignantId)
                    .orElseThrow(() -> new IllegalArgumentException("Enseignant introuvable.")));

            Salle salleTarget = salleRepository.findById(seance.getSalle().getId()).orElse(null);

            // Anti-collision
            List<Seance> chevauchements = seanceRepository.findOverlappingPermanentSeances(
                    seance.getJourSemaine(), seance.getHeureDebut(), seance.getHeureFin());

            for (Seance s : chevauchements) {
                if (seance.getId() != null && s.getId().equals(seance.getId())) continue;

                if (s.getGroupe() != null && s.getGroupe().getId().equals(g.getId())) {
                    ra.addFlashAttribute("error",
                        "🛑 Conflit Groupe : " + g.getNom() + " suit déjà « "
                        + s.getMatiere().getNom() + " » sur ce créneau !");
                    return redirectBase;
                }

                if (s.getGroupe() != null && s.getGroupe().getNiveau() != null
                        && g.getNiveau() != null
                        && s.getGroupe().getNiveau().getId().equals(g.getNiveau().getId())
                        && g.getNiveau().getFiliere() != null
                        && s.getGroupe().getNiveau().getFiliere() != null
                        && s.getGroupe().getNiveau().getFiliere().getId()
                                .equals(g.getNiveau().getFiliere().getId())) {

                    if (g.getNom().equalsIgnoreCase("Section Entière")) {
                        ra.addFlashAttribute("error",
                            "🛑 Conflit Structurel : Section Entière impossible — « "
                            + s.getGroupe().getNom() + " » est déjà mobilisé.");
                        return redirectBase;
                    }
                    if (s.getGroupe().getNom().equalsIgnoreCase("Section Entière")) {
                        ra.addFlashAttribute("error",
                            "🛑 Conflit Structurel : « " + g.getNom()
                            + " » bloqué — la Section Entière est en cours magistral.");
                        return redirectBase;
                    }
                }

                if (salleTarget != null && s.getSalle() != null
                        && s.getSalle().getId().equals(salleTarget.getId())) {
                    ra.addFlashAttribute("error",
                        "🛑 Conflit Salle : « " + salleTarget.getNom() + " » déjà occupée.");
                    return redirectBase;
                }

                if (s.getEnseignant() != null
                        && s.getEnseignant().getId().equals(profTarget.getId())) {
                    String info = (s.getGroupe() != null && s.getGroupe().getNiveau() != null
                            && s.getGroupe().getNiveau().getFiliere() != null)
                            ? " dans la filière " + s.getGroupe().getNiveau().getFiliere().getNom()
                            : "";
                    ra.addFlashAttribute("error",
                        "🛑 Conflit Enseignant : Pr. " + profTarget.getUser().getNom()
                        + " est déjà affecté" + info + ".");
                    return redirectBase;
                }
            }

            seance.setGroupe(g);
            seance.setTypePlanification(TypePlanification.PERMANENT);
            seance.setEnseignant(profTarget);
            seance.setSalle(salleTarget);
            seance.setMatiere(matiereRepository.findById(seance.getMatiere().getId()).orElse(null));
            seanceRepository.save(seance);

            ra.addFlashAttribute("success",
                "✅ Séance permanente (" + typeSeance + ") ajoutée — " + g.getNom() + ".");

        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return redirectBase;
    }

    // ── Déploiement massif par niveau ──────────────────────────────────────────
    @PostMapping("/publier/niveau/{niveauId}")
    public String publierEmploiDuTempsParNiveau(
            @PathVariable Long niveauId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateSemaine,
            @RequestParam Long filiereIdSelectionne,
            @RequestParam Long niveauIdSelectionne,
            RedirectAttributes ra) {

        String redirectBase = "redirect:/responsable_pedagogique/edt-permanent?niveauId=" + niveauId;

        try {
            Niveau niveau = niveauRepository.findById(niveauId)
                    .orElseThrow(() -> new IllegalArgumentException("Niveau introuvable."));

            List<Seance> seancesPermanentes = seanceRepository.findAll().stream()
                    .filter(s -> s.getTypePlanification() == TypePlanification.PERMANENT
                            && s.getGroupe() != null && s.getGroupe().getNiveau() != null
                            && s.getGroupe().getNiveau().getId().equals(niveauId))
                    .collect(Collectors.toList());

            if (seancesPermanentes.isEmpty()) {
                ra.addFlashAttribute("error", "La grille permanente de ce niveau est vide !");
                return redirectBase;
            }

            LocalDate lundiBase = dateSemaine.with(DayOfWeek.MONDAY);
            int ignores = 0, injectes = 0;

            for (Seance matrice : seancesPermanentes) {
                LocalDate dateSeance = lundiBase.plusDays(
                        matrice.getJourSemaine().getValue() - DayOfWeek.MONDAY.getValue());

                if (seanceRepository.existsByGroupeIdAndDateAndHeureDebutAndTypePlanification(
                        matrice.getGroupe().getId(), dateSeance,
                        matrice.getHeureDebut(), TypePlanification.LIBRE)) {
                    ignores++; continue;
                }

                if (matrice.getSalle() != null) {
                    LocalDateTime debut = LocalDateTime.of(dateSeance, matrice.getHeureDebut());
                    LocalDateTime fin   = LocalDateTime.of(dateSeance, matrice.getHeureFin());
                    if (!indisponibiliteRepository.findConflitsIndisponibilite(
                            matrice.getSalle().getId(), debut, fin).isEmpty()) {
                        ignores++; continue;
                    }
                }

                Seance reelle = new Seance();
                reelle.setDate(dateSeance);
                reelle.setHeureDebut(matrice.getHeureDebut());
                reelle.setHeureFin(matrice.getHeureFin());
                reelle.setJourSemaine(matrice.getJourSemaine());
                reelle.setMatiere(matrice.getMatiere());
                reelle.setEnseignant(matrice.getEnseignant());
                reelle.setSalle(matrice.getSalle());
                reelle.setGroupe(matrice.getGroupe());
                reelle.setType(matrice.getType());
                reelle.setTypePlanification(TypePlanification.LIBRE);
                seanceRepository.save(reelle);
                injectes++;
            }

            if (injectes > 0) {
                String sujet = "📅 EDT semaine du " + lundiBase + " — " + niveau.getIntitule();
                String corps = "Bonjour,\n\nL'emploi du temps de la semaine du " + lundiBase
                        + " est disponible.\n\nCordialement,\nFST Settat.";
                groupeRepository.findByNiveauId(niveauId).forEach(
                        gr -> emailService.notifierEtudiantsDuGroupe(gr.getId(), sujet, corps));
                seancesPermanentes.stream().map(Seance::getEnseignant).distinct()
                        .filter(p -> p != null && p.getUser().getUsername() != null
                                && p.getUser().getUsername().contains("@"))
                        .forEach(p -> emailService.envoyerNotificationIndividuelle(
                                p.getUser().getUsername(), sujet, corps));
                ra.addFlashAttribute("success",
                    "🚀 " + injectes + " cours déployés (" + ignores + " ignorés).");
            } else {
                ra.addFlashAttribute("success", "ℹ️ Aucun nouveau cours à injecter.");
            }

        } catch (Exception e) {
            ra.addFlashAttribute("error", "Échec : " + e.getMessage());
        }
        return redirectBase;
    }

    // ── API : vérification conflits permanents (AJAX) ─────────────────────────
    @PostMapping("/api/verifier-conflits")
    @ResponseBody
    public Map<String, Object> verifierConflitsPermanents(
            @RequestParam(required = false) String jour,
            @RequestParam(required = false) String heureDebut,
            @RequestParam(required = false) String heureFin,
            @RequestParam(required = false) Long salleId,
            @RequestParam(required = false) Long enseignantId,
            @RequestParam(required = false) Long groupeId,
            @RequestParam(required = false) Long seanceId) {

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("message", "");

        try {
            if (jour == null || heureDebut == null || heureFin == null) return result;

            DayOfWeek jourDW = DayOfWeek.valueOf(jour.toUpperCase());
            java.time.LocalTime ldb  = java.time.LocalTime.parse(heureDebut);
            java.time.LocalTime lfin = java.time.LocalTime.parse(heureFin);

            if (salleId != null) {
                Optional<String> cs = conflitService.conflitSallePermanent(jourDW, ldb, lfin, salleId, seanceId);
                if (cs.isPresent()) { result.put("ok", false); result.put("message", cs.get()); return result; }
            }
            if (enseignantId != null) {
                Optional<String> ce = conflitService.conflitEnseignantPermanent(jourDW, ldb, lfin, enseignantId, seanceId);
                if (ce.isPresent()) { result.put("ok", false); result.put("message", ce.get()); return result; }
            }
            if (groupeId != null && groupeId > 0) {
                Optional<String> cg = conflitService.conflitGroupePermanent(jourDW, ldb, lfin, groupeId, seanceId);
                if (cg.isPresent()) { result.put("ok", false); result.put("message", cg.get()); return result; }
            }
        } catch (Exception e) {
            // Parsing error → on laisse passer
        }
        return result;
    }

    // ── POST update (modification d'une séance permanente existante) ───────────
    @PostMapping("/update/{id}")
    public String updateSeancePermanent(
            @PathVariable Long id,
            @ModelAttribute("nouvelleSeancePermanent") Seance seance,
            @RequestParam("groupeIdForm")        Long  groupeId,
            @RequestParam("enseignantId")         Long  enseignantId,
            @RequestParam("filiereIdSelectionne") Long  filiereId,
            @RequestParam("niveauIdSelectionne")  Long  niveauId,
            RedirectAttributes ra) {

        seance.setId(id);
        // Déléguer au même save avec l'id renseigné
        return saveSeancePermanent(seance, groupeId, enseignantId, filiereId, niveauId, ra);
    }

    // ── DELETE ────────────────────────────────────────────────────────────────
    @GetMapping("/delete/{id}")
    public String deleteSeancePermanent(@PathVariable Long id,
                                        @RequestParam Long niveauId,
                                        RedirectAttributes ra) {
        seanceRepository.deleteById(id);
        ra.addFlashAttribute("success", "Séance retirée de la grille permanente.");
        return "redirect:/responsable_pedagogique/edt-permanent?niveauId=" + niveauId;
    }
}