package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.repositories.repositoryNotification.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service gérant la logique métier des notifications.
 * Version améliorée : filtrage par filière pour les responsables pédagogiques.
 */
@Service
public class NotificationService {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private FiliereRepository      filiereRepository;
    @Autowired private ReservationRepository  reservationRepository;

    /**
     * Enregistre une notification pour un destinataire précis.
     */
    public void notifier(String destinataireUsername, String message) {
        Notification notification = new Notification(message, destinataireUsername);
        notificationRepository.save(notification);
    }

    /**
     * Enregistre une notification liée à une réservation, en ciblant uniquement
     * le responsable pédagogique de la filière concernée par la réservation.
     *
     * Logique :
     *  - La réservation contient un groupe → niveau → filière
     *  - La filière a un responsableFiliere
     *  - Seul ce responsable reçoit la notification
     */
    public void notifierResponsableFiliere(Long reservationId, String message) {
        try {
            Reservation reservation = reservationRepository.findById(reservationId).orElse(null);
            if (reservation == null) return;

            String responsableUsername = null;

            if (reservation.getGroupe() != null
                    && reservation.getGroupe().getNiveau() != null
                    && reservation.getGroupe().getNiveau().getFiliere() != null) {

                Filiere filiere = reservation.getGroupe().getNiveau().getFiliere();

                if (filiere.getResponsableFiliere() != null
                        && filiere.getResponsableFiliere().getUser() != null) {
                    responsableUsername = filiere.getResponsableFiliere().getUser().getUsername();
                }
            }

            if (responsableUsername == null) {
                // Fallback : notifier tous les responsables si filière non identifiable
                notifierTousLesResponsables(message);
                return;
            }

            notifier(responsableUsername, message);

        } catch (Exception e) {
            // Ne pas bloquer le flux principal
        }
    }

    /**
     * Notifie TOUS les responsables pédagogiques (cas généraux, maintenance, etc.)
     */
    public void notifierTousLesResponsables(String message) {
        filiereRepository.findAll().stream()
                .filter(f -> f.getResponsableFiliere() != null
                        && f.getResponsableFiliere().getUser() != null)
                .map(f -> f.getResponsableFiliere().getUser().getUsername())
                .distinct()
                .forEach(username -> notifier(username, message));
    }

    /**
     * Récupère toutes les notifications non lues d'un utilisateur.
     */
    public List<Notification> getNotificationsNonLues(String username) {
        return notificationRepository
                .findByDestinataireUsernameAndLueFalseOrderByDateCreationDesc(username);
    }

    /**
     * Marque une notification unique comme lue.
     */
    public void marquerCommeLue(Long notificationId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            n.setLue(true);
            notificationRepository.save(n);
        });
    }

    /**
     * Marque toutes les notifications d'un utilisateur comme lues.
     */
    public void marquerCommeLues(String username) {
        if (username != null && !username.trim().isEmpty()) {
            notificationRepository.markAllAsLueByUsername(username);
        }
    }
}