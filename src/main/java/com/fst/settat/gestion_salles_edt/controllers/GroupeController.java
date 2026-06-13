package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Groupe;
import com.fst.settat.gestion_salles_edt.repositories.GroupeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/groupes")
public class GroupeController {

    @Autowired
    private GroupeRepository groupeRepository;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public Groupe create(@RequestBody Groupe groupe) {
        return groupeRepository.save(groupe);
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_RESPONSABLE_PEDAGOGIQUE')")
    public List<Groupe> getAll() {
        return groupeRepository.findAll();
    }
}