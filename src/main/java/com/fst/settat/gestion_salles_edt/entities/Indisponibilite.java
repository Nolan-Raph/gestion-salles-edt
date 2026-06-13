package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "indisponibilites")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class Indisponibilite {
    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String motif; // Ex: "Travaux", "Examen"
    private LocalDateTime dateDebut;
    private LocalDateTime dateFin;

    @ManyToOne
    @JoinColumn(name = "salle_id")
    private Salle salle;
}