package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "filieres")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class Filiere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String nom; 

    @Column(nullable = false)
    private String code; 

    private String cycle; 

    // Relation unique vers le responsable pédagogique
    @OneToOne
    @JsonIgnore
    @JoinColumn(name = "responsable_pedagogique_id")
   private ResponsablePedagogique responsableFiliere;

    @OneToMany(mappedBy = "filiere", cascade = CascadeType.ALL)
    @JsonIgnore
    private List<Niveau> niveaux;

    // J'ai supprimé ici la ligne 'private User responsablePedagogique;' 
    // pour éviter le conflit que nous avons identifié.
  
}