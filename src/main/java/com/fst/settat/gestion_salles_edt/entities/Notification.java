package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Entité représentant une notification système.
 * Permet de stocker les alertes destinées aux enseignants et responsables pédagogiques.
 */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false)
    private LocalDateTime dateCreation;

    @Column(nullable = false)
    private boolean lue = false;

    // Identifiant unique (ex: email ou username) de l'utilisateur qui doit recevoir la notification
    @Column(nullable = false)
    private String destinataireUsername;

    // Constructeur par défaut requis par JPA
    public Notification() {
    }

    // Constructeur pratique pour instancier rapidement une notification
    public Notification(String message, String destinataireUsername) {
        this.message = message;
        this.destinataireUsername = destinataireUsername;
        this.dateCreation = LocalDateTime.now();
        this.lue = false;
    }

    // --- GETTERS ET SETTERS ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    public boolean isLue() {
        return lue;
    }

    public void setLue(boolean lue) {
        this.lue = lue;
    }

    public String getDestinataireUsername() {
        return destinataireUsername;
    }

    public void setDestinataireUsername(String destinataireUsername) {
        this.destinataireUsername = destinataireUsername;
    }
}