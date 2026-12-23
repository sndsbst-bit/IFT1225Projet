# Étape 1 : télécharger les dépendances et construire l'application
FROM maven:3.9-eclipse-temurin-21 AS construction
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Étape « tests » : docker compose run --rm --build tests
FROM construction AS tests
# Un premier passage télécharge tout : les tests tournent ensuite sans réseau.
RUN mvn -B -q test -Dmaven.test.failure.ignore=true
CMD ["mvn", "-B", "-o", "test"]

# Étape finale : seulement Java et l'application
FROM eclipse-temurin:21-jre
RUN useradd --system boussole
USER boussole
COPY --from=construction /app/target/boussole.jar /boussole.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/boussole.jar"]
