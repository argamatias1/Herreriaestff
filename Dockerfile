# syntax=docker/dockerfile:1

# ---------- Etapa 1: compilar con Maven ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Primero solo el pom: Docker reutiliza esta capa (las dependencias) mientras el pom no cambie
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline

COPY src ./src
# Los tests se corren antes (mvn test / CI): acá solo se empaqueta
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
    && mv target/presupuestos-*.jar target/app.jar

# ---------- Etapa 2: imagen final, solo con el JRE ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# No correr como root
RUN addgroup -S herreria && adduser -S herreria -G herreria
COPY --from=build /app/target/app.jar app.jar
USER herreria

# Perfil de producción: la base de datos y el acceso del herrero llegan por variables de entorno
# (DB_URL, DB_USER, DB_PASSWORD, ADMIN_USER, ADMIN_PASSWORD). Nada sensible está en la imagen.
ENV SPRING_PROFILES_ACTIVE=prod

# Memoria pensada para un servidor de 512 MB (plan gratuito de Render):
#  - MaxRAMPercentage=55  : el heap usa ~55% de la RAM del contenedor; el resto queda para metaspace,
#                           hilos, buffers y el sistema
#  - SerialGC             : un solo hilo de GC, el más liviano para heaps chicos
#  - TieredStopAtLevel=1  : solo el compilador rápido (C1): menos memoria y arranque más veloz
#  - Xss512k              : pilas de hilo más chicas (Tomcat tiene muchos hilos)
#  - ExitOnOutOfMemoryError: si se agota la memoria, el proceso termina y Render lo reinicia limpio
ENV JAVA_OPTS="-XX:MaxRAMPercentage=55 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k \
 -XX:ReservedCodeCacheSize=48m -XX:MaxMetaspaceSize=128m -XX:+ExitOnOutOfMemoryError \
 -Djava.security.egd=file:/dev/./urandom"

# Render define PORT y la app lo lee (server.port=${PORT:8080}); EXPOSE es solo informativo
EXPOSE 8080

# exec: la JVM pasa a ser el proceso principal y recibe SIGTERM (apagado ordenado)
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
