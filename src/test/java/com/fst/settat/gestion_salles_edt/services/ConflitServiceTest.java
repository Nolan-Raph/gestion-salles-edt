package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires pour ConflitService — FST Settat
 * Vérifie le moteur de détection de conflits de planification.
 *
 * Couverture :
 *  - Conflit de salle (LIBRE)         → bloquant
 *  - Pas de conflit de salle          → OK
 *  - Conflit enseignant inter-filières → bloquant
 *  - Conflit groupe                    → bloquant
 *  - Indisponibilité salle             → bloquant
 *  - Pas d'indisponibilité             → OK
 *  - Conflit salle PERMANENT           → bloquant
 *  - Sous-utilisation salle            → avertissement non bloquant
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ConflitService — Tests unitaires")
class ConflitServiceTest {

    // ── Mocks injectés automatiquement par Mockito ─────────────────────
    @Mock private SeanceRepository          seanceRepository;
    @Mock private IndisponibiliteRepository indisponibiliteRepository;
    @Mock private GroupeRepository          groupeRepository;
    @Mock private SalleRepository           salleRepository;

    // ── Classe testée (les mocks sont injectés dedans) ──────────────────
    @InjectMocks
    private ConflitService conflitService;

    // ── Données de test partagées ───────────────────────────────────────
    private static final LocalDate DATE_TEST    = LocalDate.of(2026, 6, 15);
    private static final LocalTime DEBUT_08H    = LocalTime.of(8, 0);
    private static final LocalTime FIN_10H      = LocalTime.of(10, 0);
    private static final LocalTime DEBUT_09H    = LocalTime.of(9, 0);  // chevauchement
    private static final LocalTime DEBUT_11H    = LocalTime.of(11, 0); // pas de chevauchement
    private static final LocalTime FIN_13H      = LocalTime.of(13, 0);

    private Salle       salleA;
    private Enseignant  profDiouf;
    private Groupe      groupeG1;
    private Niveau      niveauLSTGI;
    private Filiere     filiereGI;
    private User        userDiouf;

    @BeforeEach
    void setUp() {
        // Filière
        filiereGI = new Filiere();
        filiereGI.setId(1L);
        filiereGI.setNom("Génie Informatique");
        filiereGI.setCode("GI");

        // Niveau
        niveauLSTGI = new Niveau();
        niveauLSTGI.setId(10L);
        niveauLSTGI.setIntitule("LST-GI");
        niveauLSTGI.setFiliere(filiereGI);

        // Groupe
        groupeG1 = new Groupe();
        groupeG1.setId(100L);
        groupeG1.setNom("G1");
        groupeG1.setNiveau(niveauLSTGI);
        groupeG1.setEffectifReduit(20);

        // Salle
        salleA = new Salle();
        salleA.setId(5L);
        salleA.setNom("Amphi 1");
        salleA.setCapacite(200);

        // Enseignant
        userDiouf = new User();
        userDiouf.setId(50L);
        userDiouf.setNom("Diouf");
        userDiouf.setPrenom("Assane");

        profDiouf = new Enseignant();
        profDiouf.setId(20L);
        profDiouf.setUser(userDiouf);
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 1 — Conflit de salle : la salle est déjà occupée
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T1 — Conflit salle : salle déjà occupée → message bloquant")
    void conflitSalle_salleDejaOccupee_retourneMessage() {
        // Arrange : une séance existante dans la même salle, même créneau
        Seance seanceExistante = construireSeance(1L, salleA, profDiouf, groupeG1,
                DATE_TEST, DEBUT_08H, FIN_10H);

        when(seanceRepository.findConflitsSalle(DATE_TEST, DEBUT_09H, FIN_13H, salleA.getId()))
                .thenReturn(List.of(seanceExistante));

        // Act
        Optional<String> resultat = conflitService.conflitSalle(
                DATE_TEST, DEBUT_09H, FIN_13H, salleA.getId(), null);

        // Assert
        assertTrue(resultat.isPresent(), "Un conflit doit être détecté");
        assertTrue(resultat.get().contains("🛑"), "Le message doit indiquer un blocage");
        assertTrue(resultat.get().toLowerCase().contains("salle"),
                "Le message doit mentionner la salle");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 2 — Pas de conflit de salle : créneau libre
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T2 — Pas de conflit salle : créneau libre → Optional vide")
    void conflitSalle_creaneauLibre_retourneEmpty() {
        // Arrange : aucune séance existante sur ce créneau
        when(seanceRepository.findConflitsSalle(DATE_TEST, DEBUT_11H, FIN_13H, salleA.getId()))
                .thenReturn(List.of());

        // Act
        Optional<String> resultat = conflitService.conflitSalle(
                DATE_TEST, DEBUT_11H, FIN_13H, salleA.getId(), null);

        // Assert
        assertTrue(resultat.isEmpty(), "Aucun conflit ne doit être détecté sur un créneau libre");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 3 — Conflit enseignant : prof déjà planifié dans autre filière
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T3 — Conflit enseignant inter-filières → message avec nom du prof")
    void conflitEnseignant_profDejaOccupe_retourneMessageAvecNom() {
        // Arrange : séance dans une autre filière avec le même prof
        Filiere autreFiliere = new Filiere();
        autreFiliere.setId(2L);
        autreFiliere.setNom("Maths Info");

        Niveau autreNiveau = new Niveau();
        autreNiveau.setId(20L);
        autreNiveau.setFiliere(autreFiliere);

        Groupe autreGroupe = new Groupe();
        autreGroupe.setId(200L);
        autreGroupe.setNom("Section Entière");
        autreGroupe.setNiveau(autreNiveau);

        Seance seanceAutreFiliere = construireSeance(2L, salleA, profDiouf, autreGroupe,
                DATE_TEST, DEBUT_08H, FIN_10H);

        when(seanceRepository.findConflitsEnseignant(DATE_TEST, DEBUT_09H, FIN_13H, profDiouf.getId()))
                .thenReturn(List.of(seanceAutreFiliere));

        // Act
        Optional<String> resultat = conflitService.conflitEnseignant(
                DATE_TEST, DEBUT_09H, FIN_13H, profDiouf.getId(), null);

        // Assert
        assertTrue(resultat.isPresent(), "Un conflit enseignant doit être détecté");
        assertTrue(resultat.get().contains("Diouf"),
                "Le message doit contenir le nom de l'enseignant");
        assertTrue(resultat.get().contains("Maths Info"),
                "Le message doit identifier la filière occupante");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 4 — Conflit groupe : le groupe a déjà cours
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T4 — Conflit groupe : groupe déjà en cours → message bloquant")
    void conflitGroupe_groupeDejaEnCours_retourneMessage() {
        // Arrange
        Matiere matiere = new Matiere();
        matiere.setNom("Algorithmique");

        Seance seanceExistante = construireSeance(3L, salleA, profDiouf, groupeG1,
                DATE_TEST, DEBUT_08H, FIN_10H);
        seanceExistante.setMatiere(matiere);

        when(seanceRepository.findConflitsGroupe(DATE_TEST, DEBUT_09H, FIN_13H, groupeG1.getId()))
                .thenReturn(List.of(seanceExistante));

        // Act
        Optional<String> resultat = conflitService.conflitGroupe(
                DATE_TEST, DEBUT_09H, FIN_13H, groupeG1.getId(), null);

        // Assert
        assertTrue(resultat.isPresent(), "Un conflit de groupe doit être détecté");
        assertTrue(resultat.get().contains("Algorithmique"),
                "Le message doit mentionner la matière en conflit");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 5 — Indisponibilité salle : salle en maintenance
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T5 — Salle indisponible (maintenance) → message bloquant avec motif")
    void conflitIndisponibilite_salleEnMaintenance_retourneMessage() {
        // Arrange : salle déclarée en maintenance par le technicien
        Indisponibilite indispo = new Indisponibilite();
        indispo.setId(1L);
        indispo.setSalle(salleA);
        indispo.setMotif("Rénovation vidéoprojecteur");
        indispo.setDateDebut(java.time.LocalDateTime.of(2026, 6, 14, 0, 0));
        indispo.setDateFin(java.time.LocalDateTime.of(2026, 6, 20, 23, 59));

        when(indisponibiliteRepository.findBySalleId(salleA.getId()))
                .thenReturn(List.of(indispo));

        // Act
        Optional<String> resultat = conflitService.conflitIndisponibilite(
                DATE_TEST, DEBUT_08H, FIN_10H, salleA.getId());

        // Assert
        assertTrue(resultat.isPresent(), "L'indisponibilité doit être détectée");
        assertTrue(resultat.get().contains("Rénovation vidéoprojecteur"),
                "Le message doit indiquer le motif de l'indisponibilité");
        assertTrue(resultat.get().contains("🚫"),
                "Le message doit afficher l'icône de blocage");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 6 — Pas d'indisponibilité : salle disponible
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T6 — Salle disponible (pas de maintenance) → Optional vide")
    void conflitIndisponibilite_salleDisponible_retourneEmpty() {
        // Arrange : aucune indisponibilité déclarée
        when(indisponibiliteRepository.findBySalleId(salleA.getId()))
                .thenReturn(List.of());

        // Act
        Optional<String> resultat = conflitService.conflitIndisponibilite(
                DATE_TEST, DEBUT_08H, FIN_10H, salleA.getId());

        // Assert
        assertTrue(resultat.isEmpty(), "Aucune indisponibilité ne doit être signalée");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 7 — Conflit salle EDT PERMANENT (par jour de semaine)
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T7 — Conflit salle permanent (grille hebdo) → bloquant")
    void conflitSallePermanent_memeJourMemeHeure_retourneMessage() {
        // Arrange : séance permanente lundi 08h-10h dans la même salle
        Seance seancePermanente = construireSeance(10L, salleA, profDiouf, groupeG1,
                null, DEBUT_08H, FIN_10H);
        seancePermanente.setJourSemaine(DayOfWeek.MONDAY);
        seancePermanente.setTypePlanification(TypePlanification.PERMANENT);

        when(seanceRepository.findOverlappingPermanentSeances(DayOfWeek.MONDAY, DEBUT_09H, FIN_13H))
                .thenReturn(List.of(seancePermanente));

        // Act
        Optional<String> resultat = conflitService.conflitSallePermanent(
                DayOfWeek.MONDAY, DEBUT_09H, FIN_13H, salleA.getId(), null);

        // Assert
        assertTrue(resultat.isPresent(), "Un conflit permanent doit être détecté");
        assertTrue(resultat.get().toLowerCase().contains("lundi"),
                "Le message doit mentionner le jour concerné");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 8 — Sous-utilisation salle : avertissement non bloquant
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("T8 — Salle surdimensionnée (capacité > 2× effectif) → avertissement seul")
    void avertissementSousUtilisation_salleTopGrande_retourneAvertissement() {
        // Arrange : salle 200 places, groupe 20 étudiants → 200 > 2×20 = surdimensionné
        when(salleRepository.findById(salleA.getId())).thenReturn(Optional.of(salleA));
        when(groupeRepository.findById(groupeG1.getId())).thenReturn(Optional.of(groupeG1));
        // groupeG1.effectifReduit = 20, salleA.capacite = 200

        // Act
        Optional<String> resultat = conflitService.avertissementSousUtilisation(
                salleA.getId(), groupeG1.getId());

        // Assert
        assertTrue(resultat.isPresent(), "Un avertissement de sous-utilisation doit être émis");
        assertTrue(resultat.get().contains("⚠️"),
                "L'avertissement doit afficher l'icône ⚠️");
        assertTrue(resultat.get().contains("200"),
                "Le message doit mentionner la capacité de la salle");
        assertTrue(resultat.get().contains("20"),
                "Le message doit mentionner l'effectif du groupe");
        // IMPORTANT : c'est un avertissement, pas un blocage → le test vérifie
        // qu'il ne commence PAS par 🛑
        assertFalse(resultat.get().startsWith("🛑"),
                "Un avertissement ne doit PAS être traité comme un conflit bloquant");
    }

    // ══════════════════════════════════════════════════════════════════
    // Méthode utilitaire : construire une Seance de test proprement
    // ══════════════════════════════════════════════════════════════════
    private Seance construireSeance(Long id, Salle salle, Enseignant enseignant,
                                    Groupe groupe, LocalDate date,
                                    LocalTime debut, LocalTime fin) {
        Seance s = new Seance();
        s.setId(id);
        s.setSalle(salle);
        s.setEnseignant(enseignant);
        s.setGroupe(groupe);
        s.setDate(date);
        s.setHeureDebut(debut);
        s.setHeureFin(fin);
        s.setType("Cours");
        s.setTypePlanification(TypePlanification.LIBRE);
        return s;
    }
}