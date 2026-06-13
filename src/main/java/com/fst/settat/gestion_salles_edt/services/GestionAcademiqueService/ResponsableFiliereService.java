package com.fst.settat.gestion_salles_edt.services.GestionAcademiqueService;

import com.fst.settat.gestion_salles_edt.entities.Filiere;
import com.fst.settat.gestion_salles_edt.entities.ResponsablePedagogique;
import com.fst.settat.gestion_salles_edt.entities.User;
import com.fst.settat.gestion_salles_edt.repositories.ResponsablePedagogiqueRepository;
import com.fst.settat.gestion_salles_edt.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.fst.settat.gestion_salles_edt.repositories.FiliereRepository;
import com.fst.settat.gestion_salles_edt.entities.Role;

//import java.util.Optional;

@Service
public class ResponsableFiliereService {

    @Autowired
    private ResponsablePedagogiqueRepository responsablePedagogiqueRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FiliereRepository filiereRepository;

@Transactional
public void setResponsablePedagogique(Long userId, Long filiereId, String telephone) {
    // 1. Récupération
    Filiere filiere = filiereRepository.findById(filiereId)
        .orElseThrow(() -> new RuntimeException("Filière introuvable"));
    User user = userRepository.findById(userId)
        .orElseThrow(() -> new RuntimeException("Utilisateur introuvable"));

    // 2. Vérification métier : ROLE_ENSEIGNANT OU ROLE_RESPONSABLE_PEDAGOGIQUE
    boolean estAutorise = user.getRoles().contains(Role.ROLE_ENSEIGNANT) || 
                          user.getRoles().contains(Role.ROLE_RESPONSABLE_PEDAGOGIQUE);
    
    if (!estAutorise) {
        throw new RuntimeException("Seul un enseignant ou un responsable pédagogique peut être affecté.");
    }
    
    // 3. Gestion du responsable (recherche ou création)
    ResponsablePedagogique rp = responsablePedagogiqueRepository.findByUserId(userId)
            .orElse(new ResponsablePedagogique());
    
    rp.setUser(user);
    rp.setTelephone(telephone);
    rp = responsablePedagogiqueRepository.save(rp);

    // 4. LIAISON BIDIRECTIONNELLE
    filiere.setResponsableFiliere(rp);
    rp.setFiliere(filiere);
    
    // 5. Sauvegarde finale
    filiereRepository.save(filiere);
}
}