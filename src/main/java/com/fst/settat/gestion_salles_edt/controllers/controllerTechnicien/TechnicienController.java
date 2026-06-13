package com.fst.settat.gestion_salles_edt.controllers.controllerTechnicien;

import com.fst.settat.gestion_salles_edt.entities.Indisponibilite;
import com.fst.settat.gestion_salles_edt.repositories.SalleRepository;
import com.fst.settat.gestion_salles_edt.repositories.IndisponibiliteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Contrôleur Web dédié à l'Espace de l'Agent Technique et de la Maintenance.
 * Permet de verrouiller préventivement l'accès aux salles en cas d'incidents techniques.
 */
@Controller
@RequestMapping("/technicien")
@PreAuthorize("hasAnyAuthority('ROLE_TECHNICIEN', 'ROLE_ADMIN')")
public class TechnicienController {

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private IndisponibiliteRepository indisponibiliteRepository;

    /**
     * Affiche le tableau de bord technique avec l'état de réservation des salles et le journal des pannes.
     */
    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        // 1. Alimentation de la liste déroulante des salles pour le formulaire de signalement
        model.addAttribute("salles", salleRepository.findAll());
        
        // 2. Extraction du registre complet des pannes, classé chronologiquement du plus récent au plus ancien
        model.addAttribute("indisponibilites", indisponibiliteRepository.findAllByOrderByDateDebutDesc());
        
        return "technicien/dashboard";
    }

    /**
     * Traite et enregistre une déclaration de panne/maintenance pour bloquer une salle.
     */
    @PostMapping("/indisponibilite/declarer")
    public String declarerIndisponibilite(@RequestParam Long salleId,
                                          @RequestParam String dateDebut,
                                          @RequestParam String dateFin,
                                          @RequestParam String motif) {
        
        LocalDateTime debut = LocalDateTime.parse(dateDebut);
        LocalDateTime fin = LocalDateTime.parse(dateFin);

        // Validation logique des dates pour empêcher les anomalies de saisie
        if (fin.isBefore(debut)) {
            return "redirect:/technicien/dashboard?error=chronology";
        }

        Indisponibilite indispo = new Indisponibilite();
        
        indispo.setSalle(salleRepository.findById(salleId)
                .orElseThrow(() -> new IllegalArgumentException("Erreur : La salle spécifiée n'existe pas en BDD. ID : " + salleId)));
        
        indispo.setDateDebut(debut);
        indispo.setDateFin(fin);
        indispo.setMotif(motif);

        // Sauvegarde persistante : Cela déclenchera le blocage au niveau de l'API de planification
        indisponibiliteRepository.save(indispo);

        return "redirect:/technicien/dashboard?success";
    }

    /**
     * Clôture un incident et rétablit la disponibilité de la salle en supprimant sa plage d'indisponibilité.
     */
    @PostMapping("/indisponibilite/supprimer/{id}")
    public String deleteIndisponibilite(@PathVariable Long id) {
        
        indisponibiliteRepository.deleteById(id);
        
        return "redirect:/technicien/dashboard?deleted";
    }
}