package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Seance;
import com.fst.settat.gestion_salles_edt.repositories.SeanceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * P1 FIX — Déplacé depuis le package services vers controllers.
 * Export iCalendar (.ics) RFC 5545 pour groupes et enseignants.
 */
@RestController
@RequestMapping("/public/export/ical")
public class ICalExportController {

    @Autowired
    private SeanceRepository seanceRepository;

    @GetMapping("/groupe/{groupeId}")
    public void exportCalendarPourGroupe(@PathVariable Long groupeId,
                                          HttpServletResponse response) throws IOException {
        List<Seance> seances = seanceRepository.findAll().stream()
                .filter(s -> s.getGroupe() != null && s.getGroupe().getId().equals(groupeId))
                .collect(Collectors.toList());
        genererFichierIcs(response, seances, "EDT_Groupe_" + groupeId);
    }

    @GetMapping("/enseignant/{enseignantId}")
    public void exportCalendarPourEnseignant(@PathVariable Long enseignantId,
                                              HttpServletResponse response) throws IOException {
        List<Seance> seances = seanceRepository.findAll().stream()
                .filter(s -> s.getEnseignant() != null
                        && s.getEnseignant().getId().equals(enseignantId))
                .collect(Collectors.toList());
        genererFichierIcs(response, seances, "EDT_Pr_" + enseignantId);
    }

    private void genererFichierIcs(HttpServletResponse response,
                                    List<Seance> seances,
                                    String filename) throws IOException {
        response.setContentType("text/calendar; charset=UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + filename + ".ics\"");

        PrintWriter writer = response.getWriter();
        writer.println("BEGIN:VCALENDAR");
        writer.println("VERSION:2.0");
        writer.println("PRODID:-//FST Settat//Gestion Emploi du Temps v1.0//FR");
        writer.println("CALSCALE:GREGORIAN");
        writer.println("METHOD:PUBLISH");

        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("yyyyMMdd");
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HHmmss");

        for (Seance s : seances) {
            if (s.getDate() != null && s.getHeureDebut() != null && s.getHeureFin() != null) {
                String type    = s.getType() != null ? s.getType() : "Cours";
                String matiere = s.getMatiere() != null ? s.getMatiere().getNom() : "Module";
                String salle   = s.getSalle()   != null ? s.getSalle().getNom()   : "Non spécifiée";
                String prof    = (s.getEnseignant() != null)
                        ? "Pr. " + s.getEnseignant().getUser().getNom() : "N/A";
                String groupe  = s.getGroupe() != null ? s.getGroupe().getNom() : "N/A";

                writer.println("BEGIN:VEVENT");
                writer.println("UID:seance-" + s.getId() + "@fstsettat.ma");
                writer.println("SUMMARY:" + type + " : " + matiere);
                writer.println("DTSTART:" + s.getDate().format(dateFmt)
                        + "T" + s.getHeureDebut().format(timeFmt));
                writer.println("DTEND:" + s.getDate().format(dateFmt)
                        + "T" + s.getHeureFin().format(timeFmt));
                writer.println("LOCATION:" + salle);
                writer.println("DESCRIPTION:Enseignant: " + prof + " \\nGroupe: " + groupe);
                writer.println("END:VEVENT");
            }
        }

        writer.println("END:VCALENDAR");
        writer.flush();
        writer.close();
    }
}
