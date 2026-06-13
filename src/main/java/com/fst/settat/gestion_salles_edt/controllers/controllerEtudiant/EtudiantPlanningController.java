package com.fst.settat.gestion_salles_edt.controllers.controllerEtudiant;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.SeanceRepository;
import com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant.EtudiantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/etudiant/planning")
@PreAuthorize("hasAuthority('ROLE_ETUDIANT')")
public class EtudiantPlanningController {

    @Autowired private SeanceRepository seanceRepository;
    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private com.fst.settat.gestion_salles_edt.repositories.MatiereRepository matiereRepository; 

    @GetMapping
    public String afficherPortailEtudiant(Model model, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }

        String username = principal.getName();
        Optional<Etudiant> optEtudiant = etudiantRepository.findByEtudiantUsername(username);

        if (optEtudiant.isEmpty()) {
            model.addAttribute("error", "Erreur : Profil étudiant introuvable.");
            model.addAttribute("groupeId", null);
            model.addAttribute("niveauId", null);
            return "etudiant/planning";
        }

        Etudiant etudiant = optEtudiant.get();
        Groupe groupe = etudiant.getGroupe();
        Niveau niveau = etudiant.getNiveau();
        
        // Transmission de l'arborescence complète (Filière et Niveau d'appartenance) à la vue
        if (niveau != null) {
            model.addAttribute("niveauIntitule", niveau.getIntitule());
            model.addAttribute("niveauId", niveau.getId());
            if (niveau.getFiliere() != null) {
                model.addAttribute("filiereNom", niveau.getFiliere().getNom());
            }
        }

        if (groupe == null) {
            model.addAttribute("error", "Vous n'êtes inscrit dans aucun groupe ou sous-groupe de TD/TP.");
            model.addAttribute("groupeId", null);
        } else {
            model.addAttribute("groupeNom", groupe.getNom());
            model.addAttribute("groupeId", groupe.getId());
        }

        // Injection des matières du niveau pour le tableau PDF
        if (niveau != null) {
            try {
                model.addAttribute("matieres",
                    matiereRepository.findAll().stream()
                        .filter(m -> m.getNiveau() != null && m.getNiveau().getId().equals(niveau.getId()))
                        .collect(java.util.stream.Collectors.toList()));
            } catch (Exception ignored) {
                model.addAttribute("matieres", java.util.List.of());
            }
        } else {
            model.addAttribute("matieres", java.util.List.of());
        }

        return "etudiant/planning";
    }

    /**
     * API REST FullCalendar pour l'étudiant.
     * Renvoie toutes les séances officielles publiées (TypePlanification.LIBRE).
     * Fusionne dynamiquement ses séances de sous-groupe et les cours en Section Entière du niveau.
     */
    @GetMapping("/api/seances")
@ResponseBody
public List<Map<String, Object>> getSeancesParGroupeAndNiveau(
        @RequestParam("groupeId") Long groupeId,
        @RequestParam("niveauId") Long niveauId) {
    
    List<Seance> seances = seanceRepository.findSeancesPourConsultationEtudiant(groupeId, niveauId, TypePlanification.LIBRE);

    return seances.stream().map(seance -> {
        String typeCours = (seance.getType() != null) ? seance.getType().toString().toUpperCase() : "COURS";
        
        String backgroundColor = "#0d6efd"; // Bleu
        String textColor = "#ffffff";

        if (typeCours.equals("TP")) {
            backgroundColor = "#198754"; // Vert
        } else if (typeCours.equals("TD")) {
            backgroundColor = "#ffc107"; // Jaune
            textColor = "#000000";
        }

        // Accès au nom via .getUser()
        String nomProf = (seance.getEnseignant() != null && seance.getEnseignant().getUser() != null) 
                         ? seance.getEnseignant().getUser().getNom() 
                         : "N/A";

        // Utilisation de HashMap pour éviter les contraintes de Map.of
        Map<String, Object> map = new java.util.HashMap<>();
        String matiereNom  = seance.getMatiere() != null ? seance.getMatiere().getNom() : "N/A";
        String matiereCode = seance.getMatiere() != null && seance.getMatiere().getCode() != null
                             ? seance.getMatiere().getCode() : "";

        // Construction du titre enrichi : matière + public cible + prof
        String publicCible;
        if (seance.getGroupe() != null && seance.getGroupe().getNom().toLowerCase().contains("section")) {
            // CM → afficher le nom du niveau
            publicCible = seance.getGroupe().getNiveau() != null
                    ? seance.getGroupe().getNiveau().getIntitule() : "";
        } else {
            publicCible = seance.getGroupe() != null ? seance.getGroupe().getNom() : "";
        }
        String salleName = seance.getSalle() != null ? seance.getSalle().getNom() : "N/A";

        map.put("id", seance.getId());
        map.put("title", matiereNom
                + (publicCible.isEmpty() ? "" : "\n" + publicCible)
                + " (" + typeCours + ")"
                + "\n📍 " + salleName
                + "\nProf: " + nomProf);
        map.put("start", seance.getDate().toString() + "T" + seance.getHeureDebut().toString());
        map.put("end", seance.getDate().toString() + "T" + seance.getHeureFin().toString());
        map.put("description", "Salle: " + salleName);
        map.put("backgroundColor", backgroundColor);
        map.put("textColor", textColor);
        // extendedProps pour tableau PDF
        Map<String, Object> extProps = new java.util.HashMap<>();
        extProps.put("matiereNom",  matiereNom);
        extProps.put("matiereCode", matiereCode);
        extProps.put("salleNom",    salleName);
        extProps.put("type",        typeCours);
        map.put("extendedProps", extProps);
        
        return map;
    }).collect(Collectors.toList());
} 
}