package com.fst.settat.gestion_salles_edt.controllers.controllerAdmin;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant.EtudiantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Génère un export CSV ou HTML-imprimable de la liste des étudiants
 * pour une filière + niveau donnés.
 *
 * Route : GET /admin/export/etudiants?filiereId=X&niveauId=Y&format=csv|html
 */
@Controller
@RequestMapping("/admin/export")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class ExportController {

    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private FiliereRepository  filiereRepository;
    @Autowired private NiveauRepository   niveauRepository;

    /**
     * Export CSV — téléchargeable directement, ouvrable dans Excel.
     * GET /admin/export/etudiants?niveauId=X&filiereId=Y&format=csv
     */
    @GetMapping("/etudiants")
    public ResponseEntity<byte[]> exportEtudiants(
            @RequestParam Long niveauId,
            @RequestParam Long filiereId,
            @RequestParam(defaultValue = "csv") String format) throws IOException {

        Niveau  niveau  = niveauRepository.findById(niveauId)
                .orElseThrow(() -> new IllegalArgumentException("Niveau introuvable"));
        Filiere filiere = filiereRepository.findById(filiereId)
                .orElseThrow(() -> new IllegalArgumentException("Filière introuvable"));

        List<Etudiant> etudiants = etudiantRepository.findByNiveauId(niveauId);

        if ("html".equalsIgnoreCase(format)) {
            return exportHtml(etudiants, filiere, niveau);
        }
        return exportCsv(etudiants, filiere, niveau);
    }

    // ── CSV ──────────────────────────────────────────────────────────
    private ResponseEntity<byte[]> exportCsv(List<Etudiant> etudiants,
                                              Filiere filiere, Niveau niveau) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // BOM UTF-8 pour Excel
        sb.append("N°;Nom;Prénom;Email;Groupe\n");

        int i = 1;
        for (Etudiant e : etudiants) {
            User u = e.getUser();
            String nom    = u != null ? u.getNom()    : "";
            String prenom = u != null ? u.getPrenom() : "";
            String email  = u != null ? u.getUsername() : "";
            String groupe = (e.getGroupe() != null) ? e.getGroupe().getNom() : "—";
            sb.append(i++).append(';')
              .append(nom).append(';')
              .append(prenom).append(';')
              .append(email).append(';')
              .append(groupe).append('\n');
        }

        String filename = "etudiants_" + filiere.getCode() + "_" + niveau.getIntitule()
                          .replaceAll("\\s+", "_") + ".csv";

        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(filename).build());
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    // ── HTML imprimable (→ PDF via Ctrl+P du navigateur) ─────────────
    private ResponseEntity<byte[]> exportHtml(List<Etudiant> etudiants,
                                               Filiere filiere, Niveau niveau) {
        StringBuilder sb = new StringBuilder();
        sb.append("""
            <!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8">
            <title>Liste étudiants</title>
            <style>
                body { font-family: Arial, sans-serif; padding: 20px; }
                h2 { color: #0d1117; }
                .meta { color: #555; font-size: 14px; margin-bottom: 20px; }
                table { width: 100%; border-collapse: collapse; }
                th { background: #0d1117; color: #fff; padding: 8px 12px; text-align: left; font-size: 13px; }
                td { padding: 7px 12px; border-bottom: 1px solid #dee2e6; font-size: 13px; }
                tr:nth-child(even) td { background: #f6f8fa; }
                @media print { button { display: none; } }
            </style>
            </head><body>
            <button onclick="window.print()" style="margin-bottom:16px; padding:8px 16px; background:#1a56db;
                color:#fff; border:none; border-radius:6px; cursor:pointer; font-size:13px;">
                🖨️ Imprimer / Enregistrer en PDF
            </button>
            """);

        sb.append("<h2>Liste des étudiants — ")
          .append(filiere.getNom()).append("</h2>");
        sb.append("<div class=\"meta\">Niveau : <strong>").append(niveau.getIntitule())
          .append("</strong> &nbsp;|&nbsp; Total : <strong>").append(etudiants.size())
          .append(" étudiant(s)</strong></div>");

        sb.append("""
            <table>
            <thead><tr><th>#</th><th>Nom</th><th>Prénom</th><th>Email</th><th>Groupe</th></tr></thead>
            <tbody>
            """);

        int i = 1;
        for (Etudiant e : etudiants) {
            User u = e.getUser();
            sb.append("<tr><td>").append(i++).append("</td>")
              .append("<td>").append(u != null ? u.getNom()    : "").append("</td>")
              .append("<td>").append(u != null ? u.getPrenom() : "").append("</td>")
              .append("<td>").append(u != null ? u.getUsername() : "").append("</td>")
              .append("<td>").append(e.getGroupe() != null ? e.getGroupe().getNom() : "—").append("</td>")
              .append("</tr>\n");
        }
        sb.append("</tbody></table></body></html>");

        String filename = "etudiants_" + filiere.getCode() + "_"
                          + niveau.getIntitule().replaceAll("\\s+", "_") + ".html";
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/html; charset=UTF-8"));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(filename).build());
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }
}