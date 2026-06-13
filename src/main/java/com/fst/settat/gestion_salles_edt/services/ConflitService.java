package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Service centralisé de détection des conflits de planification.
 * Gère tous les types de conflits :
 *  - Conflit de salle (inter-filières)
 *  - Conflit enseignant (inter-filières)
 *  - Conflit groupe / niveau
 *  - Indisponibilité salle (déclarée par technicien)
 *  - Sous-utilisation salle (avertissement non bloquant)
 *
 * Chaque méthode retourne un Optional<String> :
 *  - empty()  → pas de conflit
 *  - "message" → conflit détecté, message à afficher
 */
@Service
public class ConflitService {

    @Autowired private SeanceRepository          seanceRepository;
    @Autowired private IndisponibiliteRepository indisponibiliteRepository;
    @Autowired private GroupeRepository          groupeRepository;
    @Autowired private SalleRepository           salleRepository;

    // ─────────────────────────────────────────────────────────────────────────
    // CONFLITS EDT LIBRE (date précise)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Vérifie si la salle est déjà occupée à cette date/heure (inter-filières).
     * BLOQUANT.
     */
    public Optional<String> conflitSalle(LocalDate date, LocalTime debut, LocalTime fin,
                                          Long salleId, Long seanceIdExclure) {
        List<Seance> conflits = seanceRepository.findConflitsSalle(date, debut, fin, salleId);
        conflits = filtrerExclus(conflits, seanceIdExclure);
        if (conflits.isEmpty()) return Optional.empty();

        Seance c = conflits.get(0);
        String qui = nomGroupe(c);
        String filiere = nomFiliere(c);
        return Optional.of("🛑 Conflit de salle : cette salle est déjà occupée de "
                + c.getHeureDebut() + " à " + c.getHeureFin()
                + " par " + qui
                + (filiere != null ? " (filière " + filiere + ")" : "") + ".");
    }

    /**
     * Vérifie si l'enseignant est déjà planifié à cette date/heure (inter-filières).
     * BLOQUANT.
     */
    public Optional<String> conflitEnseignant(LocalDate date, LocalTime debut, LocalTime fin,
                                               Long enseignantId, Long seanceIdExclure) {
        List<Seance> conflits = seanceRepository.findConflitsEnseignant(date, debut, fin, enseignantId);
        conflits = filtrerExclus(conflits, seanceIdExclure);
        if (conflits.isEmpty()) return Optional.empty();

        Seance c = conflits.get(0);
        String qui = nomGroupe(c);
        String filiere = nomFiliere(c);
        String profNom = c.getEnseignant() != null && c.getEnseignant().getUser() != null
                ? "Pr. " + c.getEnseignant().getUser().getNom()
                : "Cet enseignant";
        return Optional.of("🛑 Conflit enseignant : " + profNom + " est déjà occupé de "
                + c.getHeureDebut() + " à " + c.getHeureFin()
                + " avec " + qui
                + (filiere != null ? " (filière " + filiere + ")" : "") + ".");
    }

    /**
     * Vérifie si le groupe a déjà une séance à cette date/heure.
     * BLOQUANT.
     */
    public Optional<String> conflitGroupe(LocalDate date, LocalTime debut, LocalTime fin,
                                           Long groupeId, Long seanceIdExclure) {
        List<Seance> conflits = seanceRepository.findConflitsGroupe(date, debut, fin, groupeId);
        conflits = filtrerExclus(conflits, seanceIdExclure);
        if (conflits.isEmpty()) return Optional.empty();

        Seance c = conflits.get(0);
        String matiere = c.getMatiere() != null ? c.getMatiere().getNom() : "un autre cours";
        return Optional.of("🛑 Conflit de groupe : ce groupe a déjà « " + matiere + " » de "
                + c.getHeureDebut() + " à " + c.getHeureFin() + ".");
    }

    /**
     * Vérifie si la salle est déclarée indisponible par le technicien sur ce créneau.
     * BLOQUANT.
     */
    public Optional<String> conflitIndisponibilite(LocalDate date, LocalTime debut, LocalTime fin,
                                                    Long salleId) {
        LocalDateTime debutDT = LocalDateTime.of(date, debut);
        LocalDateTime finDT   = LocalDateTime.of(date, fin);

        List<Indisponibilite> indispos = indisponibiliteRepository.findBySalleId(salleId);
        for (Indisponibilite i : indispos) {
            if (i.getDateDebut() == null || i.getDateFin() == null) continue;
            // Chevauchement : debut < i.fin ET fin > i.debut
            if (debutDT.isBefore(i.getDateFin()) && finDT.isAfter(i.getDateDebut())) {
                String motif = i.getMotif() != null ? i.getMotif() : "maintenance";
                return Optional.of("🚫 Salle indisponible : cette salle est en « "
                        + motif + " » du "
                        + i.getDateDebut().toLocalDate() + " au "
                        + i.getDateFin().toLocalDate() + ".");
            }
        }
        return Optional.empty();
    }

    /**
     * Vérifie si la salle est sous-utilisée (capacité > 2× effectif).
     * NON BLOQUANT — retourne un avertissement.
     * Utilise la capacité de la salle et la compare à l'effectif du groupe.
     * NOTE : si votre entité Groupe n'expose pas directement l'effectif,
     * cette méthode retourne empty() pour éviter les erreurs de compilation.
     */
    /**
     * Vérifie si la salle est sous-utilisée (capacité > 2× effectifReduit du groupe).
     * Utilise Groupe.effectifReduit (champ direct de l'entité).
     * NON BLOQUANT — retourne un avertissement.
     */
    public Optional<String> avertissementSousUtilisation(Long salleId, Long groupeId) {
        try {
            Salle salle = salleRepository.findById(salleId).orElse(null);
            if (salle == null) return Optional.empty();

            Groupe groupe = groupeRepository.findById(groupeId).orElse(null);
            if (groupe == null) return Optional.empty();

            int capacite = salle.getCapacite();
            int effectif = groupe.getEffectifReduit(); // champ direct dans Groupe.java

            if (effectif <= 0) return Optional.empty();

            if (capacite > 2 * effectif) {
                return Optional.of("⚠️ Avertissement : la salle «\u00a0" + salle.getNom()
                        + "\u00a0» (capacité " + capacite + ") est surdimensionnée pour ce groupe ("
                        + effectif + " étudiants). Souhaitez-vous quand même planifier ici ?");
            }
        } catch (Exception ignored) {}
        return Optional.empty();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CONFLITS EDT PERMANENT (jour de la semaine)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Vérifie les conflits salle pour l'EDT permanent (par jour de semaine).
     * BLOQUANT. Inter-filières.
     */
    public Optional<String> conflitSallePermanent(DayOfWeek jour, LocalTime debut, LocalTime fin,
                                                   Long salleId, Long seanceIdExclure) {
        List<Seance> toutes = seanceRepository.findOverlappingPermanentSeances(jour, debut, fin);
        List<Seance> conflits = toutes.stream()
                .filter(s -> s.getSalle() != null && s.getSalle().getId().equals(salleId))
                .filter(s -> seanceIdExclure == null || !s.getId().equals(seanceIdExclure))
                .toList();
        if (conflits.isEmpty()) return Optional.empty();

        Seance c = conflits.get(0);
        String qui = nomGroupe(c);
        String filiere = nomFiliere(c);
        return Optional.of("🛑 Conflit salle (grille permanente) : cette salle est déjà occupée le "
                + jourNom(jour) + " de " + debut + " à " + fin
                + " par " + qui
                + (filiere != null ? " (filière " + filiere + ")" : "") + ".");
    }

    /**
     * Vérifie les conflits enseignant pour l'EDT permanent.
     * BLOQUANT. Inter-filières.
     */
    public Optional<String> conflitEnseignantPermanent(DayOfWeek jour, LocalTime debut, LocalTime fin,
                                                        Long enseignantId, Long seanceIdExclure) {
        List<Seance> toutes = seanceRepository.findOverlappingPermanentSeances(jour, debut, fin);
        List<Seance> conflits = toutes.stream()
                .filter(s -> s.getEnseignant() != null && s.getEnseignant().getId().equals(enseignantId))
                .filter(s -> seanceIdExclure == null || !s.getId().equals(seanceIdExclure))
                .toList();
        if (conflits.isEmpty()) return Optional.empty();

        Seance c = conflits.get(0);
        String qui = nomGroupe(c);
        String filiere = nomFiliere(c);
        String profNom = c.getEnseignant().getUser() != null
                ? "Pr. " + c.getEnseignant().getUser().getNom()
                : "Cet enseignant";
        return Optional.of("🛑 Conflit enseignant (grille permanente) : " + profNom
                + " est déjà planifié le " + jourNom(jour) + " à ce créneau avec "
                + qui + (filiere != null ? " (filière " + filiere + ")" : "") + ".");
    }

    /**
     * Vérifie les conflits groupe pour l'EDT permanent.
     * BLOQUANT.
     */
    public Optional<String> conflitGroupePermanent(DayOfWeek jour, LocalTime debut, LocalTime fin,
                                                    Long groupeId, Long seanceIdExclure) {
        List<Seance> toutes = seanceRepository.findOverlappingPermanentSeances(jour, debut, fin);
        List<Seance> conflits = toutes.stream()
                .filter(s -> s.getGroupe() != null && s.getGroupe().getId().equals(groupeId))
                .filter(s -> seanceIdExclure == null || !s.getId().equals(seanceIdExclure))
                .toList();
        if (conflits.isEmpty()) return Optional.empty();

        Seance c = conflits.get(0);
        String matiere = c.getMatiere() != null ? c.getMatiere().getNom() : "un autre cours";
        return Optional.of("🛑 Conflit groupe (grille permanente) : ce groupe a déjà « "
                + matiere + " » le " + jourNom(jour) + " à ce créneau.");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Méthode utilitaire : vérification complète EDT LIBRE
    // Retourne le premier conflit bloquant trouvé, ou empty si tout est OK.
    // ─────────────────────────────────────────────────────────────────────────
    public Optional<String> verifierTousConflitsLibre(Seance seance) {
        Long excludeId = seance.getId();
        LocalDate date    = seance.getDate();
        LocalTime debut   = seance.getHeureDebut();
        LocalTime fin     = seance.getHeureFin();

        // 1. Indisponibilité (priorité absolue)
        if (seance.getSalle() != null) {
            Optional<String> ci = conflitIndisponibilite(date, debut, fin, seance.getSalle().getId());
            if (ci.isPresent()) return ci;
        }

        // 2. Conflit salle
        if (seance.getSalle() != null) {
            Optional<String> cs = conflitSalle(date, debut, fin, seance.getSalle().getId(), excludeId);
            if (cs.isPresent()) return cs;
        }

        // 3. Conflit enseignant
        if (seance.getEnseignant() != null) {
            Optional<String> ce = conflitEnseignant(date, debut, fin, seance.getEnseignant().getId(), excludeId);
            if (ce.isPresent()) return ce;
        }

        // 4. Conflit groupe
        if (seance.getGroupe() != null) {
            Optional<String> cg = conflitGroupe(date, debut, fin, seance.getGroupe().getId(), excludeId);
            if (cg.isPresent()) return cg;
        }

        return Optional.empty();
    }

    /**
     * Vérification complète EDT PERMANENT.
     */
    public Optional<String> verifierTousConflitsPermanent(Seance seance) {
        Long excludeId   = seance.getId();
        DayOfWeek jour   = seance.getJourSemaine();
        LocalTime debut  = seance.getHeureDebut();
        LocalTime fin    = seance.getHeureFin();

        if (seance.getSalle() != null) {
            Optional<String> cs = conflitSallePermanent(jour, debut, fin, seance.getSalle().getId(), excludeId);
            if (cs.isPresent()) return cs;
        }
        if (seance.getEnseignant() != null) {
            Optional<String> ce = conflitEnseignantPermanent(jour, debut, fin, seance.getEnseignant().getId(), excludeId);
            if (ce.isPresent()) return ce;
        }
        if (seance.getGroupe() != null) {
            Optional<String> cg = conflitGroupePermanent(jour, debut, fin, seance.getGroupe().getId(), excludeId);
            if (cg.isPresent()) return cg;
        }
        return Optional.empty();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers privés
    // ─────────────────────────────────────────────────────────────────────────

    private List<Seance> filtrerExclus(List<Seance> list, Long excludeId) {
        if (excludeId == null) return list;
        return list.stream().filter(s -> !s.getId().equals(excludeId)).toList();
    }

    private String nomGroupe(Seance s) {
        if (s.getGroupe() == null) return "un groupe";
        String g = s.getGroupe().getNom();
        if (s.getGroupe().getNiveau() != null) {
            g += " (" + s.getGroupe().getNiveau().getIntitule() + ")";
        }
        return g;
    }

    private String nomFiliere(Seance s) {
        try {
            return s.getGroupe().getNiveau().getFiliere().getNom();
        } catch (NullPointerException e) {
            return null;
        }
    }

    private String jourNom(DayOfWeek jour) {
        return switch (jour) {
            case MONDAY    -> "lundi";
            case TUESDAY   -> "mardi";
            case WEDNESDAY -> "mercredi";
            case THURSDAY  -> "jeudi";
            case FRIDAY    -> "vendredi";
            case SATURDAY  -> "samedi";
            case SUNDAY    -> "dimanche";
        };
    }
}