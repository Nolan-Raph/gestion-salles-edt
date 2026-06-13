package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Salle;
import com.fst.settat.gestion_salles_edt.repositories.SalleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/responsable_pedagogique/salles")
@PreAuthorize("hasAuthority('ROLE_RESPONSABLE_PEDAGOGIQUE')")
public class SalleViewController {

    @Autowired
    private SalleRepository salleRepository;

    @GetMapping
    public String listeSalles(Model model) {
        model.addAttribute("salles", salleRepository.findAll());
        return "responsable_pedagogique/salles-list";
    }

    @PostMapping("/save")
    public String saveSalle(@ModelAttribute("salle") Salle salle,
                            RedirectAttributes ra) {
        boolean isModif = salle.getId() != null;
        String nomSalle = salle.getNom() != null ? salle.getNom() : "salle";
        salleRepository.save(salle);

        if (isModif) {
            ra.addFlashAttribute("toastMsg",  "✏️ Salle « " + nomSalle + " » modifiée avec succès.");
            ra.addFlashAttribute("toastType", "success");
        } else {
            ra.addFlashAttribute("toastMsg",  "✅ Nouvelle salle « " + nomSalle + " » créée avec succès.");
            ra.addFlashAttribute("toastType", "success");
        }
        return "redirect:/responsable_pedagogique/salles";
    }

    @GetMapping("/delete/{id}")
    public String deleteSalle(@PathVariable("id") Long id,
                              RedirectAttributes ra) {
        salleRepository.findById(id).ifPresentOrElse(
            s -> {
                String nom = s.getNom();
                salleRepository.deleteById(id);
                ra.addFlashAttribute("toastMsg",  "🗑️ Salle « " + nom + " » supprimée.");
                ra.addFlashAttribute("toastType", "warning");
            },
            () -> ra.addFlashAttribute("toastMsg", "Salle introuvable.")
        );
        return "redirect:/responsable_pedagogique/salles";
    }
}