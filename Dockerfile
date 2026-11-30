# --- Étape 1 : construction du jar ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Les dépendances d'abord : cette couche est réutilisée tant que le pom ne change pas
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# --- Étape 2 : image d'exécution, sans Maven ni sources ---
FROM eclipse-temurin:21-jre
WORKDIR /app

# L'application ne tourne pas en root
RUN useradd --system --no-create-home shopwise
USER shopwise

COPY --from=build /build/target/app-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080
# À fournir au lancement : -e SHOPWISE_JWT_SECRET=... (32 caractères au minimum)
ENTRYPOINT ["java", "-jar", "app.jar"]
