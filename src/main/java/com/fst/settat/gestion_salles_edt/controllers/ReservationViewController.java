package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Reservation;
import com.fst.settat.gestion_salles_edt.entities.ResponsablePedagogique;
import com.fst.settat.gestion_salles_edt.repositories.ReservationRepository;
import com.fst.settat.gestion_salles_edt.repositories.ResponsablePedagogiqueRepository;
import com.fst.settat.gestion_salles_edt.services.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Contrôleur gérant l'affichage de la gestion des réservations pour les responsables.
 * Chaque responsable ne voit que les réservations concernant sa propre filière.
 */
@Controller
@RequestMapping("/responsable_pedagogique/reservations")
public class ReservationViewController {

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ResponsablePedagogiqueRepository responsablePedagogiqueRepository;

    @GetMapping
    public String listeReservations(Model model, Principal principal) {

        // 1. Marquage des notifications du responsable comme lues dès l'entrée sur la page
        if (principal != null && principal.getName() != null) {
            try {
                notificationService.marquerCommeLues(principal.getName());
            } catch (Exception e) {
                System.err.println("Erreur mise à jour statut notifications responsable : " + e.getMessage());
            }
        }

        // 2. Identifier la filière du responsable connecté
        Long filiereId = getFiliereIdDuResponsable(principal);

        // 3. Chargement des réservations — filtrées par filière si identifiable
        List<Reservation> toutesReservations = reservationRepository.findAll();
        List<Reservation> reservationsFiltrees;

        if (filiereId != null) {
            reservationsFiltrees = toutesReservations.stream()
                    .filter(r -> r.getGroupe() != null
                            && r.getGroupe().getNiveau() != null
                            && r.getGroupe().getNiveau().getFiliere() != null
                            && r.getGroupe().getNiveau().getFiliere().getId().equals(filiereId))
                    .collect(Collectors.toList());
        } else {
            // Si le responsable n'a pas de filière assignée, on affiche tout (fallback)
            reservationsFiltrees = toutesReservations;
        }

        model.addAttribute("lesReservations", reservationsFiltrees);

        // 4. Chargement sécurisé des notifications pour la cloche dans la navbar
        if (principal != null && principal.getName() != null) {
            try {
                model.addAttribute("notifs", notificationService.getNotificationsNonLues(principal.getName()));
            } catch (Exception e) {
                System.err.println("Erreur lors de la récupération des notifs : " + e.getMessage());
                model.addAttribute("notifs", new ArrayList<>());
            }
        } else {
            model.addAttribute("notifs", new ArrayList<>());
        }

        return "responsable_pedagogique/reservations-list";
    }

    /**
     * Retrouve l'ID de la filière associée au responsable pédagogique connecté.
     * Retourne null si le responsable n'a pas de filière assignée ou si non identifiable.
     */
    private Long getFiliereIdDuResponsable(Principal principal) {
        if (principal == null || principal.getName() == null) return null;

        try {
            return responsablePedagogiqueRepository.findByUserUsername(principal.getName())
                    .map(ResponsablePedagogique::getFiliere)
                    .map(f -> f.getId())
                    .orElse(null);
        } catch (Exception e) {
            System.err.println("Erreur identification filière responsable : " + e.getMessage());
            return null;
        }
    }
}