package com.fst.settat.gestion_salles_edt.entities;

public enum TypePlanification {
    LIBRE,      // Planification classique et individuelle via le calendrier général
    PERMANENT,  // Modèle/Matrice théorique créée dans la grille hebdomadaire
    DISTRIBUE   // Séance réelle matérialisée et injectée dans les calendriers à partir de la matrice
}