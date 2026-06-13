package com.fst.settat.gestion_salles_edt;

import com.fst.settat.gestion_salles_edt.entities.*;
import com.fst.settat.gestion_salles_edt.repositories.*;
import com.fst.settat.gestion_salles_edt.repositories.repositoryTechnicien.TechnicienRepository;
import com.fst.settat.gestion_salles_edt.repositories.repositoryEtudiant.EtudiantRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Set;

@SpringBootApplication
@EnableScheduling 
@EnableAsync 
public class GestionSallesEdtApplication {

    public static void main(String[] args) {
        SpringApplication.run(GestionSallesEdtApplication.class, args);
    }

    @Bean
    CommandLineRunner init(UserRepository userRepository, 
                           TechnicienRepository technicienRepository, 
                           EtudiantRepository etudiantRepository, 
                           FiliereRepository filiereRepository,
                           NiveauRepository niveauRepository,
                           GroupeRepository groupeRepository,
                           PasswordEncoder passwordEncoder) {
        return args -> {
            
            // 1. INITIALISATION DE LA STRUCTURE
            if (filiereRepository.count() == 0) {
                Filiere f = new Filiere();
                f.setNom("Génie Logiciel");
                f.setCode("GL");
                filiereRepository.save(f);
                
                Niveau n = new Niveau();
                n.setIntitule("LST1");
                n.setFiliere(f);
                niveauRepository.save(n);
                
                Groupe g = new Groupe();
                g.setNom("Groupe 1");
                g.setNiveau(n);
                groupeRepository.save(g);
            }

            // 2. INITIALISATION DE L'ADMINISTRATEUR
            if (userRepository.findByUsername("admin@fst.ma").isEmpty()) {
                User admin = new User();
                admin.setUsername("admin@fst.ma");
                admin.setPassword(passwordEncoder.encode("pfe2026")); 
                admin.setNom("System");
                admin.setPrenom("Admin");
                admin.setRoles(Set.of(Role.ROLE_ADMIN));
                userRepository.save(admin);
            }

            // 3. INITIALISATION DE L'ÉTUDIANT
            if (userRepository.findByUsername("etudiant@fst.com").isEmpty()) {
                // Création du User de base
                User user = new User();
                user.setUsername("etudiant@fst.com");
                user.setPassword(passwordEncoder.encode("password"));
                user.setNom("Raphael");
                user.setPrenom("Nolan");
                user.setRoles(Set.of(Role.ROLE_ETUDIANT));
                
                // Création de l'entité Etudiant et association
                Etudiant etudiant = new Etudiant();
                etudiant.setUser(user); // <--- Lien créé ici
                
                niveauRepository.findAll().stream().findFirst().ifPresent(etudiant::setNiveau);
                groupeRepository.findAll().stream().findFirst().ifPresent(etudiant::setGroupe);
                
                etudiantRepository.save(etudiant);
            }

            // 4. INITIALISATION DU TECHNICIEN
            if (userRepository.findByUsername("technicien@fst.com").isEmpty()) {
                // Création du User de base
                User user = new User();
                user.setUsername("technicien@fst.com");
                user.setPassword(passwordEncoder.encode("password"));
                user.setNom("Alami");
                user.setPrenom("Said");
                user.setRoles(Set.of(Role.ROLE_TECHNICIEN));
                
                // Création de l'entité Technicien et association
                Technicien tech = new Technicien();
                tech.setUser(user); // <--- Lien créé ici
                tech.setTelephone("0600000000");
                
                technicienRepository.save(tech);
            }
            
            System.out.println("✅ Initialisation terminée avec succès.");
        };
    }
}