package com.fst.settat.gestion_salles_edt.services;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant.*;
import com.fst.settat.gestion_salles_edt.repositories.repositoryTechnicien.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class RegistrationService {

    @Autowired private UserRepository userRepository;
    @Autowired private EnseignantRepository enseignantRepository;
    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private TechnicienRepository technicienRepository;
    @Autowired private ResponsablePedagogiqueRepository responsablePedagogiqueRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private NiveauRepository niveauRepository;
    @Autowired private GroupeRepository groupeRepository;
    @Autowired private FiliereRepository filiereRepository;

    @Transactional
    public void registerEnseignant(String email, String password, String nom, String prenom, String specialite) {
        User user = new User();
        user.setUsername(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setRoles(Set.of(Role.ROLE_ENSEIGNANT));
        user = userRepository.save(user);

        Enseignant enseignant = new Enseignant();
        enseignant.setUser(user);
        enseignant.setSpecialite(specialite);
        enseignantRepository.save(enseignant);
    }



    @Transactional
    public void registerAdmin(String email, String password, String nom, String prenom) {
        User user = new User();
        user.setUsername(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setNom(nom);
        user.setPrenom(prenom);
        // On donne le rôle Admin
        user.setRoles(Set.of(Role.ROLE_ADMIN));
        
        // Sauvegarde directe
        userRepository.save(user);
    }


    @Transactional
    public void registerEtudiant(String email, String password, String nom, String prenom, Long niveauId, Long groupeId) {
        User user = new User();
        user.setUsername(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setRoles(Set.of(Role.ROLE_ETUDIANT));
        user = userRepository.save(user);

        Niveau niveau = niveauRepository.findById(niveauId)
                .orElseThrow(() -> new RuntimeException("Niveau non trouvé avec l'id : " + niveauId));

        Etudiant etudiant = new Etudiant();
        etudiant.setUser(user);
        etudiant.setNiveau(niveau);

        // ✅ CORRECTION BUG #2 : groupeId peut être null (pas de groupe obligatoire à la création)
        // Si un groupeId est fourni, on l'associe ; sinon on laisse null
        if (groupeId != null) {
            Groupe groupe = groupeRepository.findById(groupeId)
                    .orElseThrow(() -> new RuntimeException("Groupe non trouvé avec l'id : " + groupeId));
            etudiant.setGroupe(groupe);
        }
        // Si pas de groupeId, on associe le premier groupe du niveau s'il existe
        else {
            groupeRepository.findFirstByNiveauId(niveauId).ifPresent(etudiant::setGroupe);
        }

        etudiantRepository.save(etudiant);
    }

    @Transactional
    public void registerTechnicien(String email, String password, String nom, String prenom, String telephone) {
        User user = new User();
        user.setUsername(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setRoles(Set.of(Role.ROLE_TECHNICIEN));
        user = userRepository.save(user);

        Technicien technicien = new Technicien();
        technicien.setUser(user);
        technicien.setTelephone(telephone);
        technicienRepository.save(technicien);
    }

    // ✅ CORRECTION BUG #3 : Le User était créé vide (sans username, password, nom, prénom)
    @Transactional
    public void registerResponsable(String email, String password, String nom, String prenom,
                                    String telephone, String nomFiliere, String codeFiliere) {
        if (nomFiliere == null || nomFiliere.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom de la filière est obligatoire.");
        }

        // 1. Création correcte du User avec toutes ses données
        User user = new User();
        user.setUsername(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setNom(nom);
        user.setPrenom(prenom);
        user.setRoles(Set.of(Role.ROLE_RESPONSABLE_PEDAGOGIQUE));
        user = userRepository.save(user);

        // 2. Gestion de la filière (recherche ou création)
        final String nomFiliereNormalise = nomFiliere.trim();

             Filiere filiere = filiereRepository
                     .findByNomIgnoreCase(nomFiliereNormalise)
                     .orElseGet(() -> {

            Filiere nouvelle = new Filiere();
            nouvelle.setNom(nomFiliereNormalise);
            nouvelle.setCode(codeFiliere);

         return filiereRepository.save(nouvelle);
         });

        if (filiere.getResponsableFiliere() != null) {
             throw new IllegalArgumentException(
             "Cette filière possède déjà un responsable pédagogique."
             );
        }

        // 3. Création du responsable et lien
        ResponsablePedagogique respo = new ResponsablePedagogique();
        respo.setUser(user);
        respo.setTelephone(telephone);
        respo.setFiliere(filiere);
        responsablePedagogiqueRepository.save(respo);

        // 4. Mise à jour bidirectionnelle
        filiere.setResponsableFiliere(respo);
        filiereRepository.save(filiere);
    }

    @Transactional
public User registerResponsableSansFiliere(String username, String password,
                                           String nom, String prenom, String telephone) {
    User user = new User();
    user.setUsername(username);
    user.setPassword(passwordEncoder.encode(password));
    user.setNom(nom);
    user.setPrenom(prenom);
    user.setRoles(Set.of(Role.ROLE_RESPONSABLE_PEDAGOGIQUE));
    user = userRepository.save(user);

    ResponsablePedagogique rp = new ResponsablePedagogique();
    rp.setUser(user);
    rp.setTelephone(telephone);
    responsablePedagogiqueRepository.save(rp);
    return user;
}
}