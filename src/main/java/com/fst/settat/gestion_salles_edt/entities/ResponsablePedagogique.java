package com.fst.settat.gestion_salles_edt.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.*;
import lombok.*;


@Entity
@Table(name = "responsables_pedagogiques")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class ResponsablePedagogique { 
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JsonIgnore
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @OneToOne(mappedBy = "responsableFiliere")
    @JsonIgnore
    private Filiere filiere;
    
    // Coordonnées téléphoniques du responsable
    private String telephone;

    
}