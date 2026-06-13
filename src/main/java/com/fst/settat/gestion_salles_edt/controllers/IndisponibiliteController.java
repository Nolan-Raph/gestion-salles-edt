package com.fst.settat.gestion_salles_edt.controllers;

import com.fst.settat.gestion_salles_edt.entities.Indisponibilite;
import com.fst.settat.gestion_salles_edt.repositories.IndisponibiliteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/indisponibilites")
public class IndisponibiliteController {

    @Autowired
    private IndisponibiliteRepository indisponibiliteRepository;

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Indisponibilite createIndisponibilite(@RequestBody Indisponibilite indisponibilite) {
        return indisponibiliteRepository.save(indisponibilite);
    }

    @GetMapping("/salle/{salleId}")
    public List<Indisponibilite> getBySalle(@PathVariable Long salleId) {
        return indisponibiliteRepository.findBySalleId(salleId);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<?> deleteIndisponibilite(@PathVariable Long id) {
        indisponibiliteRepository.deleteById(id);
        return ResponseEntity.ok().build();
    }
}