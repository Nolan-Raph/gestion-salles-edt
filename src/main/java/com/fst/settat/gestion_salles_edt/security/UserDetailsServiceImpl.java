package com.fst.settat.gestion_salles_edt.security;

import com.fst.settat.gestion_salles_edt.entities.User;
import com.fst.settat.gestion_salles_edt.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import java.util.stream.Collectors;

/**
 * Service faisant le pont entre la table des utilisateurs en BDD MySQL et le moteur Spring Security.
 * Implémente l'interface native UserDetailsService.
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // 1. Recherche de l'utilisateur par son email unique (username) dans la base globale
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable avec l'adresse email : " + username));

        // 2. Mapping et conversion de l'objet Entité User vers l'instance UserDetails exigée par le Framework
        // Les rôles de type Enum sont traduits dynamiquement en instances de SimpleGrantedAuthority.
        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                user.getRoles().stream()
                    .map(role -> new SimpleGrantedAuthority(role.name())) // Exemple : convertit ROLE_ADMIN en autorité
                    .collect(Collectors.toList())
        );
    }
}