-- Script d'initialisation Docker (optionnel)
-- La base fst_gestion_emplois est créée automatiquement par MYSQL_DATABASE dans docker-compose.yml
-- Hibernate (ddl-auto=update) crée et met à jour les tables au démarrage de Spring Boot.
-- Ce fichier est requis par le volume mount dans docker-compose.yml.
-- Vous pouvez y ajouter des données de test si besoin.

-- Exemple : données de test à décommenter si nécessaire
-- INSERT INTO users (nom, prenom, username, password) VALUES ('Admin', 'FST', 'admin@fstsettat.ma', '$2a$10$...');