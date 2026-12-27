FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home chronos
COPY --from=build /app/target/*.jar app.jar
USER chronos
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]