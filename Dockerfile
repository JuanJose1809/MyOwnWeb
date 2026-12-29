# Imagen de producción. En local no hace falta: basta ./gradlew bootRun.
# Render la construye solo con este archivo. No lleva claves: llegan como
# variables de entorno al arrancar (docs/PUBLICACION.md).

FROM eclipse-temurin:21-jdk AS construccion
WORKDIR /codigo
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies --configuration runtimeClasspath > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar \
    && mv build/libs/*.jar web.jar \
    && java -Djarmode=tools -jar web.jar extract --destination /aplicacion

FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home web
WORKDIR /aplicacion
COPY --from=construccion /aplicacion ./

# El plan gratuito tiene 512 MB y 0,1 de CPU: memoria acotada y arranque corto.
ENV JAVA_OPCIONES="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxRAMPercentage=40 -XX:MaxMetaspaceSize=160m -Xss512k"

# Ensayo de arranque sin base de datos: deja las clases ya preparadas en
# clases.jsa, para que despertar el servidor tome menos.
RUN java $JAVA_OPCIONES -XX:ArchiveClassesAtExit=clases.jsa -Xlog:cds=off \
    -Dspring.context.exit=onRefresh \
    -Dspring.flyway.enabled=false \
    -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
    -jar web.jar

USER web
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
CMD ["sh", "-c", "exec java $JAVA_OPCIONES -XX:SharedArchiveFile=clases.jsa -jar web.jar"]
