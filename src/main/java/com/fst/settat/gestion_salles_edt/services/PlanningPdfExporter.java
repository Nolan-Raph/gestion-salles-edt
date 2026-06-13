package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import jakarta.servlet.http.HttpServletResponse;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;

/**
 * Moteur d'exportation documentaire basé sur la bibliothèque OpenPDF.
 * Adapté pour différencier les structures d'Emplois du Temps pour Étudiants (par Groupe)
 * et pour Enseignants (par intervenant).
 */
public class PlanningPdfExporter {
    
    private List<Seance> listSeances;

    public PlanningPdfExporter(List<Seance> listSeances) {
        // Tri automatique par jour de la semaine puis par heure de début
        if (listSeances != null) {
            listSeances.sort(Comparator
                .comparing((Seance s) -> s.getJourSemaine() != null ? s.getJourSemaine().getValue() : 7)
                .thenComparing(Seance::getHeureDebut));
        }
        this.listSeances = listSeances;
    }

    /**
     * Génère le PDF dans le flux de réponse HTTP (Pour les téléchargements directs depuis le navigateur)
     */
    public void export(HttpServletResponse response, boolean isVueEnseignant, String entiteNom) throws IOException {
        Document document = new Document(PageSize.A4.rotate());
        PdfWriter.getInstance(document, response.getOutputStream());
        genererContenuDocument(document, isVueEnseignant, entiteNom);
    }

    /**
     * Génère le PDF sous forme de tableau d'octets en mémoire.
     * Crucial pour qu'EmailService puisse joindre le PDF directement dans l'e-mail de notification Gmail !
     */
    public byte[] exportToBytes(boolean isVueEnseignant, String entiteNom) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate());
        PdfWriter.getInstance(document, baos);
        
        genererContenuDocument(document, isVueEnseignant, entiteNom);
        
        return baos.toByteArray();
    }

    /**
     * Regroupe l'intelligence de mise en page commune du PDF.
     */
    private void genererContenuDocument(Document document, boolean isVueEnseignant, String entiteNom) {
        document.open();

        // --- STYLISATION DU TITRE ---
        Font fontTitle = FontFactory.getFont(FontFactory.HELVETICA_BOLD);
        fontTitle.setSize(16);
        fontTitle.setColor(java.awt.Color.DARK_GRAY);
        
        String sousTitre = isVueEnseignant ? "EMPLOI DU TEMPS INDIVIDUEL - Pr. " + entiteNom : "EMPLOI DU TEMPS GLOBAL - GROUPE : " + entiteNom;
        
        Paragraph title = new Paragraph("FACULTÉ DES SCIENCES ET TECHNIQUES - SETTAT\n" + sousTitre + "\n", fontTitle);
        title.setAlignment(Paragraph.ALIGN_CENTER);
        title.setSpacingAfter(15);
        document.add(title);

        // --- STRUCTURATION DU TABLEAU ---
        // 5 Colonnes : Jour, Heure, Matière, Salle, + (Enseignant OU Groupe selon la cible)
        PdfPTable table = new PdfPTable(5);
        table.setWidthPercentage(100f);
        table.setSpacingBefore(10);

        writeTableHeader(table, isVueEnseignant);
        writeTableData(table, isVueEnseignant);

        document.add(table);
        document.close();
    }

    /**
     * Adapte dynamiquement l'en-tête du tableau selon la cible.
     */
    private void writeTableHeader(PdfPTable table, boolean isVueEnseignant) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(new java.awt.Color(41, 128, 185)); // Bleu FST dynamique
        cell.setPadding(8);

        Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD);
        font.setColor(java.awt.Color.WHITE);
        font.setSize(11);

        // Si c'est une vue prof, on affiche la colonne "Groupe ciblé"
        // Si c'est une vue étudiant, on affiche la colonne "Enseignant"
        String colonneVariable = isVueEnseignant ? "Groupe / Classe" : "Enseignant";
        String[] headers = {"Jour", "Créneau Horaire", "Matière / Module", colonneVariable, "Salle"};

        for (String header : headers) {
            cell.setPhrase(new Phrase(header, font));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }
    }

    /**
     * Remplit les cellules avec les données métiers correspondantes.
     */
    private void writeTableData(PdfPTable table, boolean isVueEnseignant) {
        Font fontData = FontFactory.getFont(FontFactory.HELVETICA);
        fontData.setSize(10);

        PdfPCell cell = new PdfPCell();
        cell.setPadding(6);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        for (Seance seance : listSeances) {
            // 1. Traduction visuelle du DayOfWeek
            String jourFr = "N/A";
            if (seance.getJourSemaine() != null) {
                switch (seance.getJourSemaine()) {
                    case MONDAY -> jourFr = "Lundi";
                    case TUESDAY -> jourFr = "Mardi";
                    case WEDNESDAY -> jourFr = "Mercredi";
                    case THURSDAY -> jourFr = "Jeudi";
                    case FRIDAY -> jourFr = "Vendredi";
                    case SATURDAY -> jourFr = "Samedi";
                    case SUNDAY -> jourFr = "Dimanche";
                }
            } else if (seance.getDate() != null) {
                jourFr = seance.getDate().toString();
            }

            cell.setPhrase(new Phrase(jourFr, fontData)); table.addCell(cell);
            cell.setPhrase(new Phrase(seance.getHeureDebut() + " - " + seance.getHeureFin(), fontData)); table.addCell(cell);
            cell.setPhrase(new Phrase(seance.getMatiere() != null ? seance.getMatiere().getNom() : "N/A", fontData)); table.addCell(cell);
            
            // 2. Remplissage de la colonne variable
           if (isVueEnseignant) {
                cell.setPhrase(new Phrase(seance.getGroupe() != null ? seance.getGroupe().getNom() : "N/A", fontData));
            } else {
                if (seance.getEnseignant() != null && seance.getEnseignant().getUser() != null) {
                    // Accès via le User associé
                    String nomComplet = seance.getEnseignant().getUser().getNom() + " " + seance.getEnseignant().getUser().getPrenom();
                    cell.setPhrase(new Phrase("Pr. " + nomComplet, fontData));
                } else {
                    cell.setPhrase(new Phrase("N/A", fontData));
                }
            }
            table.addCell(cell);

            cell.setPhrase(new Phrase(seance.getSalle() != null ? seance.getSalle().getNom() : "N/A", fontData)); table.addCell(cell);
        }
    }
}