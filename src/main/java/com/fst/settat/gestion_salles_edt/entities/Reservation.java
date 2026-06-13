package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Entité représentant une demande ponctuelle ou officielle de réservation de salle par un enseignant.
 * Liée à un groupe d'étudiants qui porte l'arborescence complète (Groupe -> Niveau -> Filière).
 */
@Entity
@Table(name = "reservations")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate dateReservation; 

    @Column(nullable = false)
    private LocalTime heureDebut;

    @Column(nullable = false)
    private LocalTime heureFin;

    @Column(columnDefinition = "TEXT")
    private String motif; 

    @Column(nullable = false)
    private String statut = "EN_ATTENTE"; 

    @Column(columnDefinition = "TEXT")
    private String motifRefus;

    @ManyToOne
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @ManyToOne
    @JoinColumn(name = "salle_id", nullable = false)
    private Salle salle;

    @ManyToOne
    @JoinColumn(name = "matiere_id", nullable = false)
    private Matiere matiere;

    @ManyToOne
    @JoinColumn(name = "groupe_id", nullable = false)
    private Groupe groupe;
}