package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Enseignant;
import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.fst.settat.gestion_salles_edt.entities.Reservation;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.services.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping
public class EnseignantController {

    @Autowired private EnseignantRepository enseignantRepository;
    @Autowired private SeanceRepository     seanceRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private SalleRepository      salleRepository;
    @Autowired private MatiereRepository    matiereRepository;
    @Autowired private GroupeRepository     groupeRepository;
    @Autowired private NotificationService  notificationService;

    @GetMapping("/api/enseignants")
    @ResponseBody
    public List<Enseignant> getAll() {
        return enseignantRepository.findAll();
    }

    @GetMapping("/enseignant/mon-planning")
    public String afficherMonPlanning(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        String username = userDetails.getUsername();
        List<Seance> mesSeances = seanceRepository.findByEnseignantUsername(username);

        model.addAttribute("seances", mesSeances);
        model.addAttribute("enseignantConnecte", username);

        enseignantRepository.findByUserUsername(username).ifPresent(enseignant -> {
            model.addAttribute("enseignantId", enseignant.getId());
            // Nom complet pour l'en-tête PDF
            String nom = "Pr. ";
            if (enseignant.getUser() != null) {
                nom += (enseignant.getUser().getNom() != null ? enseignant.getUser().getNom() : "")
                     + " " + (enseignant.getUser().getPrenom() != null ? enseignant.getUser().getPrenom() : "");
            }
            model.addAttribute("enseignantNom", nom.trim());
        });

        chargerNotifications(username, model);
        return "enseignant/mon-planning";
    }

    @GetMapping("/enseignant/reservations")
    public String afficherFormulaireReservation(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        String username = userDetails.getUsername();

        if (username != null) {
            try { notificationService.marquerCommeLues(username); } catch (Exception e) {}
        }

        model.addAttribute("nouvelleReservation", new Reservation());
        model.addAttribute("reservations", reservationRepository.findByEnseignantUsername(username));
        model.addAttribute("salles", salleRepository.findAll());
        model.addAttribute("matieres", matiereRepository.findAll());
        // groupes avec niveaux chargés — liste plate pour le Select2
        model.addAttribute("groupes", groupeRepository.findAll());
        model.addAttribute("enseignantConnecte", username);

        chargerNotifications(username, model);
        return "enseignant/demande-reservation";
    }

    @PostMapping("/enseignant/reservations/save")
    public String enregistrerReservation(
            @ModelAttribute("nouvelleReservation") Reservation reservation,
            @AuthenticationPrincipal UserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        try {
            String username = userDetails.getUsername();
            Enseignant enseignant = enseignantRepository.findByUserUsername(username)
                    .orElseThrow(() -> new RuntimeException("Profil enseignant non trouvé pour cet utilisateur."));

            reservation.setEnseignant(enseignant);
            reservation.setStatut("EN_ATTENTE");
            reservationRepository.save(reservation);
            redirectAttributes.addFlashAttribute("success", "Votre demande a bien été envoyée.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Échec : " + e.getMessage());
        }

        return "redirect:/enseignant/reservations";
    }

    private void chargerNotifications(String username, Model model) {
        model.addAttribute("notifs", username != null
                ? notificationService.getNotificationsNonLues(username) : new ArrayList<>());
    }
}