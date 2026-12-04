# Etapa 1: compila el proyecto con Maven y Java 21
FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

# Etapa 2: solo el JRE y el .jar, para que la imagen sea liviana
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilacion /app/target/*.jar app.jar
# El plan gratuito tiene 512 MB: la JVM usa como máximo el 75 % de esa memoria.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k"
EXPOSE 10000
CMD ["java", "-jar", "app.jar"]
