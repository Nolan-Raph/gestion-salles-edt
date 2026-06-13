package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;

@Entity 
@Table(name = "salles")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class Salle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) 
    private Long id;

    @Column(nullable = false)
    private String nom;

    private int capacite;
    private String equipements;
    private String batiment;
    private String type; // Cours, TD, TP, Amphi
}