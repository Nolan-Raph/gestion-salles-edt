package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.ResponsablePedagogique;
import com.fst.settat.gestion_salles_edt.entities.User; // Import indispensable
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional; // Import indispensable


public interface ResponsablePedagogiqueRepository extends JpaRepository<ResponsablePedagogique, Long> { 
    
    // Spring Data JPA va automatiquement générer la requête SQL à partir du nom de la méthode
    Optional<ResponsablePedagogique> findByUser(User user);

    // Optionnel : méthode alternative plus légère
Optional<ResponsablePedagogique> findByUserId(Long userId);

Optional<ResponsablePedagogique> findByUserUsername(String username); 
}