FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/campus-signup.jar app.jar
USER 10001:10001
EXPOSE 18080
ENTRYPOINT ["java","-jar","app.jar"]
