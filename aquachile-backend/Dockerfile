# Etapa 1: compilar el jar
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Las pruebas corren en GitHub Actions (necesitan PostgreSQL); aqui solo se compila
RUN mvn -B -q package -DskipTests

# Etapa 2: imagen final solo con el jar y el JRE
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home aquachile \
    && mkdir /app/almacen \
    && chown aquachile /app/almacen
COPY --from=build /app/target/*.jar app.jar
USER aquachile
# Memoria acotada para planes pequenos (el plan gratuito de Render tiene 512 MB):
# la JVM usa hasta el 75 % de la RAM del contenedor y un recolector de basura liviano
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k"
# Render define el puerto en la variable PORT; en local es 8080
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
