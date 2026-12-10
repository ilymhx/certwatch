FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY CertCheck.java .
RUN javac CertCheck.java

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/*.class .
ENTRYPOINT ["java", "CertCheck"]
CMD ["/config/hosts.txt", "60"]
