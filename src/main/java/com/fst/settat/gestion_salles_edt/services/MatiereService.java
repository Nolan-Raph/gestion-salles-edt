package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.Matiere;
import com.fst.settat.gestion_salles_edt.repositories.MatiereRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class MatiereService {

    @Autowired
    private MatiereRepository matiereRepository;

    public List<Matiere> getAllMatieres() {
        return matiereRepository.findAll();
    }

    public void saveMatiere(Matiere matiere) {
        matiereRepository.save(matiere);
    }

    public void deleteMatiere(Long id) {
        matiereRepository.deleteById(id);
    }

    public Matiere getMatiereById(Long id) {
        return matiereRepository.findById(id).orElse(null);
    }

    // Mise à jour : méthode qui utilise le chemin correct
    public List<Matiere> getMatieresByFiliereId(Long filiereId) {
        return matiereRepository.findByNiveauFiliereId(filiereId);
    }

    // Ajout utile : méthode pour récupérer les matières par niveau
    public List<Matiere> getMatieresByNiveauId(Long niveauId) {
        return matiereRepository.findByNiveauId(niveauId);
    } 

    // Dans MatiereService.java
public Matiere findById(Long id) {
    return matiereRepository.findById(id)
        .orElseThrow(() -> new IllegalArgumentException("Matière introuvable avec l'id : " + id));
}
}