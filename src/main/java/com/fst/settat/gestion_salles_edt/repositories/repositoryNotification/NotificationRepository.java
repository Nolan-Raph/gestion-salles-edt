package com.fst.settat.gestion_salles_edt.repositories.repositoryNotification;

import com.fst.settat.gestion_salles_edt.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * Repository pour l'entité Notification.
 * Gère les accès et manipulations des données de notification en BDD.
 */

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * Recherche toutes les notifications non lues d'un utilisateur spécifique,
     * triées de la plus récente à la plus ancienne.
     *
     * @param username Le nom d'utilisateur (ou email) du destinataire
     * @return Liste des notifications non lues
     */
    List<Notification> findByDestinataireUsernameAndLueFalseOrderByDateCreationDesc(String username);

    /**
     * Marque toutes les notifications non lues d'un utilisateur comme lues.
     * Utilisé pour mettre à jour la cloche de notifications après consultation.
     *
     * @param username Le nom d'utilisateur (ou email) du destinataire
     */
    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.lue = true WHERE n.destinataireUsername = :username AND n.lue = false")
    void markAllAsLueByUsername(@Param("username") String username);
}