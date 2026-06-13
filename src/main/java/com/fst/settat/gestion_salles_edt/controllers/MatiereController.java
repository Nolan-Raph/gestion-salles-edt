package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Matiere;
import com.fst.settat.gestion_salles_edt.repositories.MatiereRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/matieres")
public class MatiereController {

    @Autowired
    private MatiereRepository matiereRepository;

    @PostMapping
    public Matiere create(@RequestBody Matiere matiere) {
        return matiereRepository.save(matiere);
    }

    @GetMapping
    public List<Matiere> getAll() {
        return matiereRepository.findAll();
    }
}