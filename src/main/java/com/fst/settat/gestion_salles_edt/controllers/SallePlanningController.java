package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.repositories.SalleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/**
 * Contrôleur pour la vue planning d'occupation d'une salle.
 * Accessible à tous les rôles connectés (admin, responsable, enseignant,
 * étudiant, technicien).
 */
@Controller
@RequestMapping("/salles/planning")
public class SallePlanningController {

    @Autowired
    private SalleRepository salleRepository;

    /**
     * Affiche la page avec le select des salles.
     * Si salleId est passé en paramètre, présélectionne la salle.
     */
    @GetMapping
    public String afficherPlanningsSalles(
            @RequestParam(required = false) Long salleId,
            Model model) {
        model.addAttribute("salles", salleRepository.findAll());
        model.addAttribute("salleIdSelectionnee", salleId != null ? salleId : 0L);
        if (salleId != null) {
            salleRepository.findById(salleId).ifPresent(s ->
                model.addAttribute("salleSelectionnee", s));
        }
        return "commun/salle-planning";
    }
}