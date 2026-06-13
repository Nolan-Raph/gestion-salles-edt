package com.fst.settat.gestion_salles_edt.controllers.controllerAdmin;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Vue académique admin — version simplifiée sans Affectation / AnneeAcademique.
 * L'enseignant responsable d'une matière est lu directement via Matiere.enseignantResponsable.
 */
@Controller
@RequestMapping("/admin/academique")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AcademiqueViewController {

    @Autowired private FiliereRepository  filiereRepository;
    @Autowired private NiveauRepository   niveauRepository;
    @Autowired private MatiereRepository  matiereRepository;

    // ─────────────────────────────────────────────────────────────────
    // Vue d'ensemble
    // ─────────────────────────────────────────────────────────────────
    @GetMapping("/vue-ensemble")
    public String vueEnsemble(Model model) {
        List<Filiere> filieres = filiereRepository.findAll();
        List<Map<String, Object>> filieresData = new ArrayList<>();

        for (Filiere filiere : filieres) {
            Map<String, Object> data = new HashMap<>();
            data.put("filiere", filiere);

            // Responsable lu depuis filiere.responsableFiliere
            ResponsablePedagogique rp = filiere.getResponsableFiliere();
            data.put("responsable", rp != null ? rp.getUser() : null);

            List<Niveau> niveaux = niveauRepository.findByFiliereId(filiere.getId());
            data.put("niveaux", niveaux);

            // Stats : matières + profs directement depuis matieres.enseignant_responsable_id
            List<Matiere> matieres = matiereRepository.findByNiveauFiliereId(filiere.getId());
            long nbMatieres = matieres.size();
            long nbProfs    = matieres.stream()
                    .map(Matiere::getEnseignantResponsable)
                    .filter(Objects::nonNull)
                    .distinct().count();

            data.put("nbMatieres", nbMatieres);
            data.put("nbProfs",    nbProfs);
            filieresData.add(data);
        }

        model.addAttribute("filieresData", filieresData);
        return "admin/academique/vue-ensemble";
    }

    // ─────────────────────────────────────────────────────────────────
    // Détail d'une filière
    // ─────────────────────────────────────────────────────────────────
    @GetMapping("/filiere/{filiereId}")
    public String detailFiliere(@PathVariable Long filiereId, Model model) {
        Filiere filiere = filiereRepository.findById(filiereId)
                .orElseThrow(() -> new IllegalArgumentException("Filière introuvable"));

        model.addAttribute("filiere", filiere);

        ResponsablePedagogique rp = filiere.getResponsableFiliere();
        model.addAttribute("responsablePedagogique", rp);
        model.addAttribute("responsable", rp != null ? rp.getUser() : null);

        List<Niveau> niveaux = niveauRepository.findByFiliereId(filiereId);
        List<Map<String, Object>> niveauxData = new ArrayList<>();

        for (Niveau niveau : niveaux) {
            Map<String, Object> nData = new HashMap<>();
            nData.put("niveau", niveau);

            List<Matiere> matieres = matiereRepository.findByNiveauId(niveau.getId());
            List<Map<String, Object>> matieresData = new ArrayList<>();

            for (Matiere matiere : matieres) {
                Map<String, Object> mData = new HashMap<>();
                mData.put("matiere",    matiere);
                // Enseignant lu directement depuis Matiere.enseignantResponsable
                mData.put("enseignant", matiere.getEnseignantResponsable() != null
                        ? matiere.getEnseignantResponsable().getUser() : null);
                matieresData.add(mData);
            }

            nData.put("matieres", matieresData);

            // Profs uniques sur ce niveau
            List<Enseignant> profsNiveau = matieres.stream()
                    .map(Matiere::getEnseignantResponsable)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            nData.put("profs", profsNiveau);

            niveauxData.add(nData);
        }

        model.addAttribute("niveauxData", niveauxData);
        return "admin/academique/detail-filiere";
    }

    // ─────────────────────────────────────────────────────────────────
    // Retirer le responsable pédagogique d'une filière
    // ─────────────────────────────────────────────────────────────────
    @PostMapping("/responsabilite/retirer/{filiereId}")
    public String retirerResponsable(@PathVariable Long filiereId, RedirectAttributes ra) {
        try {
            Filiere filiere = filiereRepository.findById(filiereId)
                    .orElseThrow(() -> new IllegalArgumentException("Filière introuvable"));
            filiere.setResponsableFiliere(null);
            filiereRepository.save(filiere);
            ra.addFlashAttribute("success", "Responsable retiré de la filière.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/admin/academique/filiere/" + filiereId;
    }
}