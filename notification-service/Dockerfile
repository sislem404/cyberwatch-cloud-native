# --- Étape 1 : compilation du .jar avec Gradle ---
# Le jar est construit DANS Docker : pas besoin de lancer ./gradlew avant docker build.
FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

# Les fichiers Gradle d'abord : Docker garde cette couche en cache
# tant que les dépendances ne changent pas.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null

COPY src ./src
RUN ./gradlew bootJar --no-daemon -x test

# --- Étape 2 : image finale, seulement Java (JRE) + le jar ---
FROM eclipse-temurin:21-jre

WORKDIR /app

# Utilisateur sans privilèges (même UID que dans le securityContext Kubernetes)
RUN useradd --uid 10001 --no-create-home --shell /usr/sbin/nologin appuser

COPY --from=build /app/build/libs/notification-service-0.0.1-SNAPSHOT.jar app.jar

USER 10001

# Dans un conteneur, le service écoute sur 8080 comme les autres microservices
ENV SERVER_PORT=8080
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
