package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests d'intégration pour SeanceController — FST Settat.
 *
 * Contrairement à ConflitServiceTest (qui isole ConflitService avec des mocks),
 * ces tests démarrent le contexte Spring complet (@SpringBootTest) avec une
 * base H2 en mémoire (profil "test") et envoient de vraies requêtes HTTP
 * simulées via MockMvc, traversant toute la chaîne :
 * Controller -> Repository (JPA) -> base de données -> réponse HTTP/JSON.
 *
 * Couverture :
 *  - Création d'une séance valide -> 200 OK + persistance réelle en base
 *  - Création sans authentification -> 403 Forbidden (Spring Security)
 *  - Création en conflit de salle -> 400 Bad Request
 *  - Lecture publique /api/seances/events -> 200 OK sans authentification
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // chaque test s'exécute dans une transaction annulée à la fin (DB propre)
@DisplayName("SeanceController — Tests d'intégration")
class SeanceControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private FiliereRepository filiereRepository;
    @Autowired private NiveauRepository niveauRepository;
    @Autowired private GroupeRepository groupeRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private MatiereRepository matiereRepository;
    @Autowired private EnseignantRepository enseignantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private SeanceRepository seanceRepository;

    private Salle salle;
    private Groupe groupe;
    private Matiere matiere;
    private Enseignant enseignant;

    @BeforeEach
    void setUp() {
        // ── Arborescence académique minimale : Filière -> Niveau -> Groupe ──
        Filiere filiere = new Filiere();
        filiere.setNom("Genie Informatique");
        filiere.setCode("GI");
        filiere = filiereRepository.save(filiere);

        Niveau niveau = new Niveau();
        niveau.setIntitule("LST-GI");
        niveau.setFiliere(filiere);
        niveau = niveauRepository.save(niveau);

        groupe = new Groupe();
        groupe.setNom("G1");
        groupe.setNiveau(niveau);
        groupe.setEffectifReduit(20); // capacite salle (30) <= 2 x 20 -> pas d'avertissement
        groupe = groupeRepository.save(groupe);

        // ── Salle ────────────────────────────────────────────────────────
        salle = new Salle();
        salle.setNom("Amphi Test");
        salle.setCapacite(30);
        salle.setType("Amphi");
        salle = salleRepository.save(salle);

        // ── Matière (volume horaire suffisant pour passer le controle de quota) ──
        matiere = new Matiere();
        matiere.setCode("ALG1");
        matiere.setNom("Algorithmique");
        matiere.setVolumeHoraire(20);
        matiere.setNiveau(niveau);
        matiere = matiereRepository.save(matiere);

        // ── Enseignant (User + profil Enseignant) ───────────────────────
        User userProf = new User();
        userProf.setUsername("prof.test@fst.com");
        userProf.setPassword("motdepassehache"); // jamais utilise pour l'authentification ici
        userProf.setNom("Test");
        userProf.setPrenom("Professeur");
        userProf.setRoles(Set.of(Role.ROLE_ENSEIGNANT));
        userProf = userRepository.save(userProf);

        enseignant = new Enseignant();
        enseignant.setUser(userProf);
        enseignant.setSpecialite("Informatique");
        enseignant = enseignantRepository.save(enseignant);
    }

    /** Construit le corps JSON d'une demande de création de séance. */
    private String jsonSeance(String date, String heureDebut, String heureFin) {
        return """
            {
              "type": "Cours",
              "date": "%s",
              "heureDebut": "%s",
              "heureFin": "%s",
              "matiere": { "id": %d },
              "salle": { "id": %d },
              "groupe": { "id": %d },
              "enseignant": { "id": %d }
            }
            """.formatted(date, heureDebut, heureFin,
                matiere.getId(), salle.getId(), groupe.getId(), enseignant.getId());
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 1 — Création réussie et persistance réelle en base
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("POST /api/seances (authentifié, ROLE_RESPONSABLE_PEDAGOGIQUE) -> 200 + persistance")
    void creerSeance_succes_etPersistance() throws Exception {
        assertEquals(0, seanceRepository.count(), "Aucune séance ne doit exister avant le test");

        mockMvc.perform(post("/api/seances")
                        .with(user("respo@fst.com").roles("RESPONSABLE_PEDAGOGIQUE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonSeance("2026-06-15", "09:00:00", "11:00:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.salle.nom").value("Amphi Test"));

        assertEquals(1, seanceRepository.count(),
                "La séance doit être réellement persistée en base H2");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 2 — Accès refusé sans authentification
    // ══════════════════════════════════════════════════════════════════
   @Test
@DisplayName("POST /api/seances (non authentifié) -> redirection vers /login")
void creerSeance_sansAuthentification_refuse() throws Exception {
    mockMvc.perform(post("/api/seances")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonSeance("2026-06-15", "09:00:00", "11:00:00")))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrlPattern("**/login"));

    assertEquals(0, seanceRepository.count(),
            "Aucune séance ne doit être créée sans authentification");
}
    // ══════════════════════════════════════════════════════════════════
    // TEST 3 — Conflit de salle détecté de bout en bout (HTTP 400)
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("POST /api/seances en conflit de salle -> 400 Bad Request")
    void creerSeance_conflitSalle_retourne400() throws Exception {
        // Première séance : 08h-10h, acceptée
        mockMvc.perform(post("/api/seances")
                        .with(user("respo@fst.com").roles("RESPONSABLE_PEDAGOGIQUE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonSeance("2026-06-15", "08:00:00", "10:00:00")))
                .andExpect(status().isOk());

        // Deuxième séance : 09h-11h, même salle -> chevauchement avec la première
        mockMvc.perform(post("/api/seances")
                        .with(user("respo@fst.com").roles("RESPONSABLE_PEDAGOGIQUE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonSeance("2026-06-15", "09:00:00", "11:00:00")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Conflit de Salle")));

        assertEquals(1, seanceRepository.count(),
                "Seule la première séance (sans conflit) doit être persistée");
    }

    // ══════════════════════════════════════════════════════════════════
    // TEST 4 — Lecture publique du flux FullCalendar (sans authentification)
    // ══════════════════════════════════════════════════════════════════
    @Test
    @DisplayName("GET /api/seances/events (non authentifié) -> 200 OK")
    void getEvents_accesPublic_ok() throws Exception {
        mockMvc.perform(get("/api/seances/events"))
                .andExpect(status().isOk());
    }
}