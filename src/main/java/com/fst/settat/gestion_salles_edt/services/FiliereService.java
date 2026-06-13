package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.Filiere;
import com.fst.settat.gestion_salles_edt.repositories.FiliereRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * Service Filière simplifié — la notion de responsabilité annuelle
 * (table Responsabilite) est supprimée. Le responsable est désormais
 * stocké directement dans filiere.responsableFiliere.
 */
@Service
public class FiliereService {

    @Autowired
    private FiliereRepository filiereRepository;

    public List<Filiere> getAllFilieres() {
        return filiereRepository.findAll();
    }

    public void saveFiliere(Filiere filiere) {
        filiereRepository.save(filiere);
    }

    public void deleteFiliere(Long id) {
        filiereRepository.deleteById(id);
    }
}