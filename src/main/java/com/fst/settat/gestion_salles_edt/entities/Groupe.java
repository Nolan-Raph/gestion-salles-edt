package com.fst.settat.gestion_salles_edt.entities;





import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "groupe")
@Getter 
@Setter 
@NoArgsConstructor 
@AllArgsConstructor
public class Groupe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom; // ex: "Groupe 1", "Groupe 2", "Section Entière"

    private int effectifReduit; // ex: 45 (ou égal à l'effectif global si "Section Entière")

    @ManyToOne 
    @JoinColumn(name = "niveau_id", nullable = false)
    private Niveau niveau; 


}