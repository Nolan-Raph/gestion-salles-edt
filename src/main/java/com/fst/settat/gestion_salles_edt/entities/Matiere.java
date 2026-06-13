package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "matieres")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Matiere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String nom;

    private int volumeHoraire;

    private String semestre;

    @OneToMany(mappedBy = "matiere")
    @JsonIgnore
    private List<Seance> seances;

    @ManyToOne
    @JoinColumn(name = "niveau_id")
    private Niveau niveau;

    /**
     * P2 — Enseignant responsable du cours magistral de cette matière.
     * Mis à jour automatiquement lors de chaque affectation admin (AdminController).
     * Source de vérité RAPIDE (évite de repasser par Affectation à chaque requête).
     * La table affectation reste la source historique.
     */
    @ManyToOne
    @JoinColumn(name = "enseignant_responsable_id")
    private Enseignant enseignantResponsable;
}