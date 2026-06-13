package com.fst.settat.gestion_salles_edt.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Entité représentant une séance de cours, TD ou TP planifiée dans l'application.
 * Elle est rattachée à un Groupe spécifique (le plus bas niveau de la nouvelle arborescence).
 */
@Entity
@Table(name = "seances")
@Getter
@Setter
@NoArgsConstructor 
@AllArgsConstructor
public class Seance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private String type; // Cours, TD ou TP

    // La date devient facultative si c'est un cours permanent (géré par jourSemaine)
    private LocalDate date; // Ex: 2026-05-18
    
    // Stocke le jour sous forme d'énumération standard Java (MONDAY, TUESDAY...)
    @Enumerated(EnumType.STRING)
    @Column(name = "jour_semaine")
    private DayOfWeek jourSemaine; 

    // Distingue le type de planification (Permanent vs Libre/Ponctuel)
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type_planification")
    private TypePlanification typePlanification = TypePlanification.LIBRE; 

    @NotNull
    @Column(name = "heure_debut")
    private LocalTime heureDebut; // Ex: 08:30
    
    @NotNull
    @Column(name = "heure_fin")
    private LocalTime heureFin;   // Ex: 10:30

    @ManyToOne
    @NotNull
    @JoinColumn(name = "matiere_id")
    private Matiere matiere;

    @ManyToOne
    @NotNull
    @JoinColumn(name = "enseignant_id")
    private Enseignant enseignant;

    @ManyToOne
    @NotNull
    @JoinColumn(name = "salle_id")
    private Salle salle;

    // Rattaché à l'arborescence fine (Groupe) qui remonte vers Niveau puis Filière
    @ManyToOne
    @JoinColumn(name = "groupe_id", nullable = false)
    private Groupe groupe;

    /**
     * Méthode de validation exécutée avant chaque persistance ou mise à jour en BDD.
     * Assure la cohérence chronologique et structurelle selon le mode de planification choisi.
     */
    @PrePersist
    @PreUpdate
    public void validerDonneesEtChronologie() {
        // 1. Validation de la chronologie des heures
        if (heureDebut != null && heureFin != null) {
            if (!heureFin.isAfter(heureDebut)) {
                throw new IllegalArgumentException("Erreur de cohérence temporelle : L'heure de fin doit impérativement être après l'heure de début !");
            }
        }
        
        // 2. Cohérence selon le mode de planification
        if (typePlanification == TypePlanification.LIBRE && date == null) {
            throw new IllegalArgumentException("Une séance de type LIBRE doit obligatoirement avoir une date précise.");
        }
        
        if (typePlanification == TypePlanification.PERMANENT && jourSemaine == null) {
            throw new IllegalArgumentException("Une séance de type PERMANENT doit obligatoirement être associée à un jour de la semaine.");
        }
        
        // Si c'est permanent et qu'une date est fournie, on s'assure que le jour de la semaine correspond à la date
        if (typePlanification == TypePlanification.PERMANENT && date != null) {
            this.jourSemaine = date.getDayOfWeek();
        }
    }
}