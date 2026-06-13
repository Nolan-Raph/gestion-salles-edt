package com.fst.settat.gestion_salles_edt.controllers.controllerAdmin;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Contrôleur dédié aux opérations CRUD sur Filière, Niveau, Matière.
 * Séparé de AdminController pour ne pas l'alourdir.
 */
@Controller
@RequestMapping("/admin/parametrage")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class ParametrageController {

    @Autowired private FiliereRepository  filiereRepository;
    @Autowired private NiveauRepository   niveauRepository;
    @Autowired private MatiereRepository  matiereRepository;

    // ─────────────────────────────────────────────────────────────────
    // FILIÈRE
    // ─────────────────────────────────────────────────────────────────

    /** Modifier une filière */
    @PostMapping("/filiere/update/{id}")
    public String updateFiliere(@PathVariable Long id,
                                @RequestParam String nom,
                                @RequestParam String code,
                                //@RequestParam(required = false) String cycle,
                                RedirectAttributes ra) {
        Filiere f = filiereRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Filière introuvable"));
        f.setNom(nom.trim());
        f.setCode(code.trim());
        //if (cycle != null) f.setCycle(cycle.trim());
        filiereRepository.save(f);
        ra.addFlashAttribute("success", "Filière « " + f.getNom() + " » modifiée.");
        return "redirect:/admin/academique/filiere/" + id;
    }

    /** Supprimer une filière */
    @PostMapping("/filiere/delete/{id}")
    public String deleteFiliere(@PathVariable Long id, RedirectAttributes ra) {
        Filiere f = filiereRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Filière introuvable"));
        String nom = f.getNom();
        filiereRepository.deleteById(id);
        ra.addFlashAttribute("success", "Filière « " + nom + " » supprimée.");
        return "redirect:/admin/academique/vue-ensemble";
    }

    // ─────────────────────────────────────────────────────────────────
    // NIVEAU
    // ─────────────────────────────────────────────────────────────────

    /** Modifier un niveau */
    @PostMapping("/niveau/update/{id}")
    public String updateNiveau(@PathVariable Long id,
                               @RequestParam String intitule,
                               @RequestParam Long filiereId,
                               RedirectAttributes ra) {
        Niveau n = niveauRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Niveau introuvable"));
        n.setIntitule(intitule.trim());
        niveauRepository.save(n);
        ra.addFlashAttribute("success", "Niveau « " + n.getIntitule() + " » modifié.");
        return "redirect:/admin/academique/filiere/" + filiereId;
    }

    /** Supprimer un niveau */
    @PostMapping("/niveau/delete/{id}")
    public String deleteNiveau(@PathVariable Long id,
                               @RequestParam Long filiereId,
                               RedirectAttributes ra) {
        Niveau n = niveauRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Niveau introuvable"));
        String intitule = n.getIntitule();
        niveauRepository.deleteById(id);
        ra.addFlashAttribute("success", "Niveau « " + intitule + " » supprimé.");
        return "redirect:/admin/academique/filiere/" + filiereId;
    }

    // ─────────────────────────────────────────────────────────────────
    // MATIÈRE
    // ─────────────────────────────────────────────────────────────────

    /** Modifier une matière */
    @PostMapping("/matiere/update/{id}")
    public String updateMatiere(@PathVariable Long id,
                                @RequestParam String nom,
                                @RequestParam String code,
                                @RequestParam String semestre,
                                @RequestParam(required = false, defaultValue = "0") int volumeHoraire,
                                @RequestParam Long filiereId,
                                RedirectAttributes ra) {
        Matiere m = matiereRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Matière introuvable"));
        m.setNom(nom.trim());
        m.setCode(code.trim());
        m.setSemestre(semestre.trim());
        m.setVolumeHoraire(volumeHoraire);
        matiereRepository.save(m);
        ra.addFlashAttribute("success", "Matière « " + m.getNom() + " » modifiée.");
        return "redirect:/admin/academique/filiere/" + filiereId;
    }

    /** Supprimer une matière */
    @PostMapping("/matiere/delete/{id}")
    public String deleteMatiere(@PathVariable Long id,
                                @RequestParam Long filiereId,
                                RedirectAttributes ra) {
        Matiere m = matiereRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Matière introuvable"));
        String nomM = m.getNom();
        matiereRepository.deleteById(id);
        ra.addFlashAttribute("success", "Matière « " + nomM + " » supprimée.");
        return "redirect:/admin/academique/filiere/" + filiereId;
    }
}