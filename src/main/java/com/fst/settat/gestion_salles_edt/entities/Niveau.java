package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "niveaux")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class Niveau {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String intitule; // ex: "1ère Année", "2e Année", "Semestre 5 & 6"

    //private int effectifGlobal; // L'effectif total de cette promotion (ex: 150 étudiants)

    @ManyToOne
    @JoinColumn(name = "filiere_id", nullable = false)
    private Filiere filiere;

    @OneToMany(mappedBy = "niveau", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnore 
    private List<Groupe> groupes; // Sous-groupes associés à ce niveau (G1, G2, Section Entière)

    @OneToMany(mappedBy = "niveau", fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Matiere> matieres;
}    