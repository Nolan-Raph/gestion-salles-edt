package com.fst.settat.gestion_salles_edt.repositories;

import com.fst.settat.gestion_salles_edt.entities.Niveau;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;


public interface NiveauRepository extends JpaRepository<Niveau, Long> {
    List<Niveau> findByFiliereId(Long filiereId);
}
