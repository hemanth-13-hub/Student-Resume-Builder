FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN sed -i 's/\r$//' mvnw .mvn/wrapper/maven-wrapper.properties && sh mvnw -B -ntp package

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/target/student-resume-builder-*.jar app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-Djava.awt.headless=true","-jar","/app/app.jar"]
