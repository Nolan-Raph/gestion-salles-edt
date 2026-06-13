package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.Niveau;
import com.fst.settat.gestion_salles_edt.entities.Filiere;
import com.fst.settat.gestion_salles_edt.repositories.NiveauRepository; // Import crucial
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class NiveauService {

    @Autowired
    private NiveauRepository niveauRepository; // Spring va maintenant l'injecter correctement

    public List<Niveau> getAllNiveaux() {
        return niveauRepository.findAll();
    }

    public List<Niveau> findByFiliereId(Long filiereId) {
        return niveauRepository.findByFiliereId(filiereId);
    }

    public void saveNiveau(Niveau niveau, Filiere filiere) {
        niveau.setFiliere(filiere);
        niveauRepository.save(niveau);
    }

    public void deleteNiveau(Long id) {
        niveauRepository.deleteById(id);
    }

    public Niveau getNiveauById(Long id) {
        return niveauRepository.findById(id).orElse(null);
    } 
}