FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY pom.xml .
RUN mvn -q dependency:go-offline || true

COPY src ./src
RUN mvn -q -DskipTests package

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/target/coffee-shop-1.0.0.jar"]
