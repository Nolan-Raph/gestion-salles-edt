package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.Etudiant;
import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant.EtudiantRepository;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * ─────────────────────────────────────────────────────────────────────────
 * SERVICE : EmailService (Système de Notification FST Settat)
 * ─────────────────────────────────────────────────────────────────────────
 * Rôle : Gère l'intégralité des flux de communication mail de la plateforme.
 * Exploite l'asynchronisme (@Async) pour garantir une expérience utilisateur
 * fluide sans blocage des threads principaux lors des échanges SMTP.
 */
@Service
public class EmailService {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Autowired
    private EtudiantRepository etudiantRepository;

    @Value("${spring.mail.username}")
    private String emailExpediteur;

    // ─────────────────────────────────────────────────────────────────────────
    // NOTIFICATIONS INDIVIDUELLES
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Envoie un e-mail de notification individuel (ex: à un Enseignant).
     */
    @Async
    public void envoyerNotificationIndividuelle(String destinataire, String sujet, String contenu) {
        if (mailSender == null) {
            System.out.println("⚠️ JavaMailSender non configuré. Notification annulée pour : " + destinataire);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(emailExpediteur);
            message.setTo(destinataire);
            message.setSubject(sujet);
            message.setText(contenu);
            
            mailSender.send(message);
            System.out.println("📧 [GMAIL] Email distribué avec succès à : " + destinataire);
        } catch (Exception e) {
            System.err.println("❌ [GMAIL] Échec de l'envoi de l'email à " + destinataire + " : " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // NOTIFICATIONS GROUPÉES / SÉANCES ACADÉMIQUES
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Envoie un e-mail à tous les étudiants concernés par une séance spécifique.
     * Intègre le routage intelligent Section Entière vs Sous-Groupes.
     */
    @Async
    public void notifierEtudiantsPourSeance(Seance seance, String sujet, String contenu) {
        if (mailSender == null) {
            System.out.println("⚠️ JavaMailSender non configuré. Notification de groupe annulée.");
            return;
        }

        List<Etudiant> etudiants;

        // Routage intelligent : Si Section Entière, on cible tout le Niveau via la jointure Groupe -> Niveau
        if (seance.getGroupe() != null && seance.getGroupe().getNom().equalsIgnoreCase("Section Entière")) {
            
            /* 🔥 CORRECTION DE L'ERREUR ICI : Utilisation de la nouvelle méthode définie dans le Repository */
            etudiants = etudiantRepository.findByGroupeNiveauId(seance.getGroupe().getNiveau().getId());
            System.out.println("📋 Notification globale : Cours en Section Entière. Ciblage de tout le niveau.");
            
        } else {
            // Sinon, on restreint uniquement aux membres du sous-groupe de TP/TD concerné
            etudiants = etudiantRepository.findByGroupeId(seance.getGroupe().getId());
        }

        if (etudiants.isEmpty()) {
            System.out.println("📋 Aucun étudiant éligible trouvé pour cette séance. Annulation de l'envoi.");
            return;
        }

        System.out.println("📧 [GMAIL] Début de la file d'envoi pour " + etudiants.size() + " étudiant(s)...");

        // Expédition atomique pour isoler les adresses en échec sans bloquer la file globale
        for (Etudiant etudiant : etudiants) {
            String emailEtudiant = etudiant.getUser().getUsername();
            if (emailEtudiant != null && emailEtudiant.contains("@")) {
                try {
                    SimpleMailMessage message = new SimpleMailMessage();
                    message.setFrom(emailExpediteur);
                    message.setTo(emailEtudiant);
                    message.setSubject(sujet);
                    message.setText(contenu);

                    mailSender.send(message);
                    System.out.println("📧 [GMAIL] Notification transmise avec succès à l'étudiant : " + emailEtudiant);
                } catch (Exception e) {
                    System.err.println("❌ [GMAIL] Impossible de notifier l'étudiant " + emailEtudiant + " : " + e.getMessage());
                }
            }
        }
    }

    /**
     * Conserve la compatibilité directe pour les processus de l'EDT Permanent.
     */
    @Async
    public void notifierEtudiantsDuGroupe(Long groupeId, String sujet, String contenu) {
        List<Etudiant> etudiants = etudiantRepository.findByGroupeId(groupeId);
        for (Etudiant etudiant : etudiants) {
            String emailEtudiant = etudiant.getUser().getUsername();
            if (emailEtudiant != null && emailEtudiant.contains("@")) {
                try {
                    SimpleMailMessage message = new SimpleMailMessage();
                    message.setFrom(emailExpediteur);
                    message.setTo(emailEtudiant);
                    message.setSubject(sujet);
                    message.setText(contenu);
                    mailSender.send(message);
                } catch (Exception ignored) {}
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PIÈCES JOINTES & EXPORTS DOCUMENTAIRES
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Nouvelle fonctionnalité : Transmet l'emploi du temps au format PDF en pièce jointe.
     * Reçoit le flux binaire (byte[]) généré directement en mémoire.
     */
    @Async
    public void envoyerMailAvecPdf(String destinataire, String sujet, String contenu, byte[] pdfBytes, String nomFichierPdf) {
        if (mailSender == null) {
            System.out.println("⚠️ JavaMailSender non configuré. Envoi de l'EDT PDF annulé pour : " + destinataire);
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(emailExpediteur);
            helper.setTo(destinataire);
            helper.setSubject(sujet);
            helper.setText(contenu);
            
            helper.addAttachment(nomFichierPdf, new ByteArrayResource(pdfBytes));
            
            mailSender.send(message);
            System.out.println("📧 [GMAIL PIÈCE JOINTE] Emploi du temps PDF envoyé avec succès à : " + destinataire);
        } catch (Exception e) {
            System.err.println("❌ [GMAIL PIÈCE JOINTE] Échec de l'envoi du document PDF à " + destinataire + " : " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // UTILITAIRES DE TEXTE
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Formate textuellement les caractéristiques complètes d'une séance pour le corps du mail.
     */
    public String genererDetailsSeance(Seance s) {
        String affichageDate = "";
        if (s.getJourSemaine() != null) {
            switch (s.getJourSemaine()) {
                case MONDAY -> affichageDate = "Chaque Lundi";
                case TUESDAY -> affichageDate = "Chaque Mardi";
                case WEDNESDAY -> affichageDate = "Chaque Mercredi";
                case THURSDAY -> affichageDate = "Chaque Jeudi";
                case FRIDAY -> affichageDate = "Chaque Vendredi";
                case SATURDAY -> affichageDate = "Chaque Samedi";
                case SUNDAY -> affichageDate = "Chaque Dimanche";
            }
        } else {
            affichageDate = s.getDate() != null ? s.getDate().toString() : "N/A";
        }

        return "- Matière : " + (s.getMatiere() != null ? s.getMatiere().getNom() : "N/A") + "\n" +
               "- Type : " + s.getType() + "\n" +
               "- Enseignant : Pr. " + (s.getEnseignant() != null ? (s.getEnseignant().getUser().getPrenom() + " " + s.getEnseignant().getUser().getNom()) : "N/A") + "\n" +
               "- Groupe concerné : " + (s.getGroupe() != null ? s.getGroupe().getNom() : "N/A") + "\n" +
               "- Salle : " + (s.getSalle() != null ? s.getSalle().getNom() : "N/A") + "\n" +
               "- Périodicité / Date : " + affichageDate + "\n" +
               "- Horaire : " + s.getHeureDebut() + " à " + s.getHeureFin() + "\n";
    }
}