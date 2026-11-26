FROM eclipse-temurin:21.0.11_10-jre
ARG MODULE
WORKDIR /app
COPY ${MODULE}/target/${MODULE}-0.1.0.jar /app/application.jar
USER 10001
ENTRYPOINT ["java", "-jar", "/app/application.jar"]
