package com.fst.settat.gestion_salles_edt.controllers.controllerAdmin;

import com.fst.settat.gestion_salles_edt.dto.UtilisateurDTO;
import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant.EtudiantRepository;
import com.fst.settat.gestion_salles_edt.services.FiliereService;
import com.fst.settat.gestion_salles_edt.services.MatiereService;
import com.fst.settat.gestion_salles_edt.services.NiveauService;
import com.fst.settat.gestion_salles_edt.services.RegistrationService;
import com.fst.settat.gestion_salles_edt.services.GestionAcademiqueService.UtilisateurFiltrage;
import com.fst.settat.gestion_salles_edt.services.GestionAcademiqueService.ResponsableFiliereService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminController {

    @Autowired private UserRepository           userRepository;
    @Autowired private EtudiantRepository       etudiantRepository;
    @Autowired private FiliereRepository        filiereRepository;
    @Autowired private NiveauRepository         niveauRepository;
    @Autowired private GroupeRepository         groupeRepository;
    @Autowired private MatiereRepository        matiereRepository;
    @Autowired private EnseignantRepository     enseignantRepository;
    @Autowired private FiliereService           filiereService;
    @Autowired private NiveauService            niveauService;
    @Autowired private MatiereService           matiereService;
    @Autowired private UtilisateurFiltrage      utilisateurFiltrage;
    @Autowired private RegistrationService      registrationService;
    @Autowired private ResponsableFiliereService responsableFiliereService;
    @Autowired private PasswordEncoder          passwordEncoder;

    // ─────────────────────────────────────────────────────────────────
    // DASHBOARD
    // ─────────────────────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(defaultValue = "comptes") String tab, Model model) {
        model.addAttribute("utilisateurs",      userRepository.findAll());
        model.addAttribute("nouvelUtilisateur", new User());
        model.addAttribute("filieres",          filiereService.getAllFilieres());
        model.addAttribute("niveaux",           niveauService.getAllNiveaux());
        model.addAttribute("matieres",          matiereService.getAllMatieres());

        List<User> enseignants  = userRepository.findByRolesContaining(Role.ROLE_ENSEIGNANT);
        List<User> responsables = userRepository.findByRolesContaining(Role.ROLE_RESPONSABLE_PEDAGOGIQUE);
        Set<User> responsablesPotentiels = new LinkedHashSet<>(responsables);
        responsablesPotentiels.addAll(enseignants);

        model.addAttribute("enseignants",  enseignants);
        model.addAttribute("responsables", responsablesPotentiels);
        model.addAttribute("activeTab",    tab);
        return "admin/dashboard";
    }

    // ─────────────────────────────────────────────────────────────────
    // API FILTRAGE UTILISATEURS
    // ─────────────────────────────────────────────────────────────────
    @GetMapping("/api/utilisateurs/filtrer")
    @ResponseBody
    public List<UtilisateurDTO> filtrerUtilisateurs(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String recherche,
            @RequestParam(required = false) Long   filiereId,
            @RequestParam(required = false) Long   niveauId) {

        List<User> utilisateurs;
        if (niveauId != null) {
            utilisateurs = etudiantRepository.findByNiveauId(niveauId).stream()
                    .map(Etudiant::getUser).collect(Collectors.toList());
        } else if (filiereId != null) {
            utilisateurs = etudiantRepository.findByNiveauFiliereId(filiereId).stream()
                    .map(Etudiant::getUser).collect(Collectors.toList());
        } else {
            utilisateurs = userRepository.findAll();
        }

        if (role != null && !role.equals("TOUS")) {
            Role roleEnum = Role.valueOf(role);
            utilisateurs = utilisateurs.stream()
                    .filter(u -> u.getRoles().contains(roleEnum))
                    .collect(Collectors.toList());
        }

        if (recherche != null && !recherche.isEmpty()) {
            String term = recherche.toLowerCase();
            utilisateurs = utilisateurs.stream()
                    .filter(u -> (u.getNom()    != null && u.getNom().toLowerCase().contains(term))
                              || (u.getPrenom() != null && u.getPrenom().toLowerCase().contains(term)))
                    .collect(Collectors.toList());
        }

        return utilisateurFiltrage.filtrer(utilisateurs);
    }

    // ─────────────────────────────────────────────────────────────────
    // AFFECTATION RESPONSABLE → FILIÈRE
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/affectation-responsables/save")
    public String saveResponsabilite(@RequestParam Long userId,
                                     @RequestParam Long filiereId,
                                     RedirectAttributes ra) {
        try {
            responsableFiliereService.setResponsablePedagogique(userId, filiereId, "0000000000");
            User    user    = userRepository.findById(userId).orElseThrow();
            Filiere filiere = filiereRepository.findById(filiereId).orElseThrow();
            ra.addFlashAttribute("success",
                "M./Mme " + user.getPrenom() + " " + user.getNom()
                + " est responsable de la filière « " + filiere.getNom() + " ».");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/admin/dashboard?tab=acad";
    }

    // ─────────────────────────────────────────────────────────────────
    // AFFECTATION ENSEIGNANT → MATIÈRE  (direct, sans Affectation ni AnneeAcademique)
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/academique/affectation/save")
    public String saveAffectation(@RequestParam Long matiereId,
                                  @RequestParam Long enseignantUserId,
                                  RedirectAttributes ra) {
        try {
            Matiere matiere = matiereService.findById(matiereId);

            Enseignant ens = enseignantRepository.findByUserId(enseignantUserId)
                    .orElseThrow(() -> new IllegalArgumentException(
                        "Aucun profil enseignant pour cet utilisateur."));

            matiere.setEnseignantResponsable(ens);
            matiereRepository.save(matiere);

            ra.addFlashAttribute("success",
                "✅ Pr. " + ens.getUser().getPrenom() + " " + ens.getUser().getNom()
                + " est maintenant responsable de « " + matiere.getNom() + " ».");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/admin/dashboard?tab=acad";
    }

    // RETIRER l'affectation d'un enseignant sur une matière
    @PostMapping("/academique/affectation/retirer")
    public String retirerAffectation(@RequestParam Long matiereId, RedirectAttributes ra) {
        try {
            Matiere matiere = matiereService.findById(matiereId);
            matiere.setEnseignantResponsable(null);
            matiereRepository.save(matiere);
            ra.addFlashAttribute("success",
                "Responsable retiré de la matière « " + matiere.getNom() + " ».");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/admin/dashboard?tab=acad";
    }

    // ─────────────────────────────────────────────────────────────────
    // FILIÈRES CRUD
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/filiere/save")
    public String saveFiliere(@ModelAttribute Filiere filiere, RedirectAttributes ra) {
        filiereService.saveFiliere(filiere);
        ra.addFlashAttribute("success", "Filière enregistrée.");
        return "redirect:/admin/dashboard?tab=config";
    }

    // ─────────────────────────────────────────────────────────────────
    // NIVEAUX CRUD
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/niveau/save")
    public String saveNiveau(@ModelAttribute Niveau niveau,
                             @RequestParam Long filiereId,
                             RedirectAttributes ra) {
        Filiere f = filiereRepository.findById(filiereId)
                .orElseThrow(() -> new IllegalArgumentException("Filière invalide"));
        niveauService.saveNiveau(niveau, f);
        ra.addFlashAttribute("success", "Niveau enregistré.");
        return "redirect:/admin/dashboard?tab=config";
    }

    // ─────────────────────────────────────────────────────────────────
    // MATIÈRES CRUD
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/matiere/save")
    public String saveMatiere(@ModelAttribute Matiere matiere,
                              @RequestParam Long niveauId,
                              @RequestParam String semestre,
                              RedirectAttributes ra) {
        Niveau niveau = niveauRepository.findById(niveauId)
                .orElseThrow(() -> new IllegalArgumentException("Niveau introuvable"));
        matiere.setNiveau(niveau);
        matiere.setSemestre(semestre);
        matiereService.saveMatiere(matiere);
        ra.addFlashAttribute("success", "Matière ajoutée.");
        return "redirect:/admin/dashboard?tab=config";
    }

    // ─────────────────────────────────────────────────────────────────
    // UTILISATEURS CRUD
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/utilisateurs/save")
    public String saveUtilisateur(
            @ModelAttribute("nouvelUtilisateur") User user,
            @RequestParam(value = "rolesSelectionnes", required = false) List<String> roles,
            @RequestParam(value = "niveauId",   required = false) Long niveauId,
            @RequestParam(value = "groupeId",   required = false) Long groupeId,
            @RequestParam(required = false) String codeFiliere,
            @RequestParam(value = "nomFiliere",  required = false) String nomFiliere,
            @RequestParam(value = "specialite",  required = false) String specialite,
            @RequestParam(value = "telephone",   required = false) String telephone,
            RedirectAttributes ra) {
        try {
            if (user.getId() == null && userRepository.findByUsername(user.getUsername()).isPresent()) {
                ra.addFlashAttribute("error", "Cet email est déjà utilisé.");
                return "redirect:/admin/dashboard";
            }

            String role = (roles != null && !roles.isEmpty()) ? roles.get(0) : "ROLE_USER";

            switch (role) {
                case "ROLE_ADMIN" -> {
                    User admin = new User();
                    admin.setUsername(user.getUsername());
                    admin.setPassword(passwordEncoder.encode(user.getPassword()));
                    admin.setNom(user.getNom()); admin.setPrenom(user.getPrenom());
                    admin.setRoles(Set.of(Role.ROLE_ADMIN));
                    userRepository.save(admin);
                }
                case "ROLE_ETUDIANT" -> {
                    if (niveauId == null) {
                        ra.addFlashAttribute("error", "Veuillez sélectionner un niveau.");
                        return "redirect:/admin/dashboard";
                    }
                    registrationService.registerEtudiant(
                        user.getUsername(), user.getPassword(),
                        user.getNom(), user.getPrenom(), niveauId, groupeId);
                }
                case "ROLE_ENSEIGNANT" ->
                    registrationService.registerEnseignant(
                        user.getUsername(), user.getPassword(),
                        user.getNom(), user.getPrenom(), specialite);
                case "ROLE_TECHNICIEN" ->
                    registrationService.registerTechnicien(
                        user.getUsername(), user.getPassword(),
                        user.getNom(), user.getPrenom(), telephone);
                case "ROLE_RESPONSABLE_PEDAGOGIQUE" -> {
                    if (nomFiliere != null && !nomFiliere.isBlank()) {
                        String nomTrim = nomFiliere.trim();
                        // Cherche la filière existante (insensible à la casse)
                        java.util.Optional<Filiere> filiereExistante = filiereRepository.findAll().stream()
                            .filter(f -> f.getNom().equalsIgnoreCase(nomTrim))
                            .findFirst();

                        if (filiereExistante.isPresent()) {
                            // ── Filière existante : crée l'utilisateur SANS filière
                            //    puis affecte directement à la filière trouvée
                            User created = registrationService.registerResponsableSansFiliere(
                                user.getUsername(), user.getPassword(),
                                user.getNom(), user.getPrenom(), telephone);
                            responsableFiliereService.setResponsablePedagogique(
                                created.getId(),
                                filiereExistante.get().getId(),
                                telephone != null ? telephone : "");
                        } else {
                            // ── Nouvelle filière : création normale
                            registrationService.registerResponsable(
                                user.getUsername(), user.getPassword(),
                                user.getNom(), user.getPrenom(),
                                telephone, nomTrim,
                                (codeFiliere != null && !codeFiliere.isBlank()) ? codeFiliere : nomTrim.substring(0, Math.min(3, nomTrim.length())).toUpperCase());
                        }
                    } else {
                        // Aucune filière fournie : crée juste le compte responsable
                        registrationService.registerResponsableSansFiliere(
                            user.getUsername(), user.getPassword(),
                            user.getNom(), user.getPrenom(), telephone);
                    }
                }
                default -> {}
            }

            ra.addFlashAttribute("success", "Utilisateur créé avec succès.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        // Retour sur l'onglet comptes après création d'un utilisateur
        return "redirect:/admin/dashboard?tab=comptes";

    }

    // ─────────────────────────────────────────────────────────────────
    // GÉNÉRATION DYNAMIQUE DE GROUPES
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/academique/generer-groupes-dynamique")
    public String genererGroupesDynamique(@RequestParam Long niveauId,
                                          @RequestParam int effectifMax,
                                          RedirectAttributes ra) {
        List<Etudiant> etudiants = etudiantRepository.findByNiveauId(niveauId).stream()
                .sorted(Comparator.comparing((Etudiant e) ->
                    e.getUser() != null ? e.getUser().getNom().toLowerCase() : "")
                .thenComparing(e ->
                    e.getUser() != null ? e.getUser().getPrenom().toLowerCase() : ""))
                .collect(Collectors.toList());

        Niveau niveau = niveauRepository.findById(niveauId).orElseThrow();

        for (int i = 0; i < etudiants.size(); i++) {
            int numGroupe = (i / effectifMax) + 1;
            String nomGroupe = "G" + numGroupe;
            Groupe g = groupeRepository.findByNomAndNiveauId(nomGroupe, niveauId)
                    .orElseGet(() -> {
                        Groupe newG = new Groupe();
                        newG.setNom(nomGroupe);
                        newG.setNiveau(niveau);
                        newG.setEffectifReduit(effectifMax);
                        return groupeRepository.save(newG);
                    });
            etudiants.get(i).setGroupe(g);
        }
        etudiantRepository.saveAll(etudiants);
        ra.addFlashAttribute("success",
            "Répartition effectuée (max " + effectifMax + " étudiants/groupe).");
        return "redirect:/admin/dashboard?tab=acad";
    }

    // ─────────────────────────────────────────────────────────────────
    // APIS UTILITAIRES
    // ─────────────────────────────────────────────────────────────────
    @GetMapping("/api/niveaux/{niveauId}/effectif")
    @ResponseBody
    public Long getEffectif(@PathVariable Long niveauId) {
        return etudiantRepository.countByNiveauId(niveauId);
    }

    @GetMapping("/api/niveaux-par-filiere")
    @ResponseBody
    public List<Niveau> getNiveauxParFiliere(@RequestParam Long filiereId) {
        return niveauService.findByFiliereId(filiereId);
    }

    @GetMapping("/api/groupes-par-niveau")
    @ResponseBody
    public List<Groupe> getGroupesParNiveau(@RequestParam Long niveauId) {
        return groupeRepository.findByNiveauId(niveauId);
    }

    @GetMapping("/utilisateurs/get/{id}")
    @ResponseBody
    public User getUser(@PathVariable Long id) {
        return userRepository.findById(id).orElseThrow();
    }

    @GetMapping("/utilisateurs/delete/{id}")
    public String deleteUtilisateur(@PathVariable Long id, RedirectAttributes ra) {
        userRepository.deleteById(id);
        ra.addFlashAttribute("success", "Utilisateur supprimé.");
        return "redirect:/admin/dashboard";
    }

    @GetMapping("/gestion-responsables")
    public String showAffectationPage(Model model) {
        List<User> autorises = userRepository.findAll().stream()
                .filter(u -> u.getRoles().stream().anyMatch(r ->
                    r.equals(Role.ROLE_ENSEIGNANT) || r.equals(Role.ROLE_RESPONSABLE_PEDAGOGIQUE)))
                .collect(Collectors.toList());
        model.addAttribute("responsables", autorises);
        model.addAttribute("filieres", filiereRepository.findAll());
        return "admin/affectation-responsables";
    }
}