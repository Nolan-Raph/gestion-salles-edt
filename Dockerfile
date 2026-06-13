# ─────────────────────────────────────────────────────────────────────
# Étape 1 : BUILD — compile le projet avec Maven (image temporaire)
# ─────────────────────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-17 AS builder

# Répertoire de travail dans le conteneur de build
WORKDIR /app

# Copie du pom.xml seul d'abord → optimise le cache des dépendances Maven
# (si le pom ne change pas, Maven ne re-télécharge pas les dépendances)
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copie du code source complet
COPY src ./src

# Compilation + création du JAR (sans exécuter les tests dans le build Docker)
RUN mvn clean package -DskipTests -B

# ─────────────────────────────────────────────────────────────────────
# Étape 2 : RUN — image finale légère (JRE seul, pas de Maven)
# ─────────────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine

# Métadonnées
LABEL maintainer="MBA Raphael Nolan <raphaelnolan04@gmail.com>"
LABEL description="FST Settat — Gestion Salles & EDT"
LABEL version="0.0.1-SNAPSHOT"

# Répertoire de travail de l'application
WORKDIR /app

# Copie du JAR compilé depuis l'étape builder
COPY --from=builder /app/target/gestion-salles-edt-0.0.1-SNAPSHOT.jar app.jar

# Port exposé par Spring Boot
EXPOSE 8080

# Variables d'environnement avec valeurs par défaut (surchargées par docker-compose)
ENV SPRING_PROFILES_ACTIVE=docker
ENV JAVA_OPTS="-Xms256m -Xmx512m"

# Commande de démarrage
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]