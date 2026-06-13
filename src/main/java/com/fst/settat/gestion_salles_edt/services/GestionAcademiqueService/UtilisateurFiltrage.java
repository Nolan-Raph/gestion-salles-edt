package com.fst.settat.gestion_salles_edt.services.GestionAcademiqueService;

import com.fst.settat.gestion_salles_edt.dto.UtilisateurDTO;
import com.fst.settat.gestion_salles_edt.entities.User;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UtilisateurFiltrage {

    // On supprime @Autowired private UserRepository, car on ne l'utilise pas ici.
    
    public List<UtilisateurDTO> filtrer(List<User> utilisateurs) {
        return utilisateurs.stream()
                .map(UtilisateurDTO::new)
                .collect(Collectors.toList());
    }
}