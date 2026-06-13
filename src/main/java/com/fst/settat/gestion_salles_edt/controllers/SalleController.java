package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Salle;
import com.fst.settat.gestion_salles_edt.repositories.SalleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/salles")
public class SalleController {

    @Autowired
    private SalleRepository salleRepository;

    @GetMapping
    public List<Salle> getAllSalles() {
        return salleRepository.findAll();
    }
}