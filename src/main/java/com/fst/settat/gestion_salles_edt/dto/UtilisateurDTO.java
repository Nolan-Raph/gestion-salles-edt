package com.fst.settat.gestion_salles_edt.dto;

import com.fst.settat.gestion_salles_edt.entities.User;
import java.util.List;
import java.util.stream.Collectors;

public class UtilisateurDTO {
    public Long id;
    public String nom;
    public String prenom;
    public String username;
    public List<String> roles;

    public UtilisateurDTO(User u) {
        this.id = u.getId();
        this.nom = u.getNom();
        this.prenom = u.getPrenom();
        this.username = u.getUsername();
        this.roles = u.getRoles().stream().map(r -> r.name()).collect(Collectors.toList());
    }
}