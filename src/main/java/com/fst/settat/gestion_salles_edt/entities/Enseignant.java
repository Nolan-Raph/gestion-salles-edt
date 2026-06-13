package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "enseignant")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Enseignant {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "user_id", referencedColumnName = "id", unique = true)
    private User user;

    private String specialite;
}