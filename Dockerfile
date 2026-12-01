FROM eclipse-temurin:17-jdk
WORKDIR /
COPY keystore.p12 /etc/ssl/private/keystore.p12
COPY target/elehbermarket-0.0.1-SNAPSHOT.jar /elehbermarket.jar
EXPOSE 8090
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
  CMD curl --fail --silent --show-error --resolve mototaksi.az:8090:127.0.0.1 https://mototaksi.az:8090/api/v9/category > /dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/elehbermarket.jar"]
