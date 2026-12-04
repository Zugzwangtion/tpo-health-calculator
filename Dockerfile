FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /app

COPY src/ src/
COPY tests/ tests/
COPY web/ web/

RUN mkdir -p build/classes build/tests \
    && javac -encoding UTF-8 -d build/classes src/health/Calculator.java src/health/Server.java \
    && javac -encoding UTF-8 -cp build/classes -d build/tests tests/CalculatorTest.java \
    && java -cp build/classes:build/tests CalculatorTest \
    && cp -R web build/classes/web \
    && jar --create --file build/health-calculator.jar --main-class health.Server -C build/classes .

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /app/build/health-calculator.jar app.jar

ENV BIND_ADDRESS=0.0.0.0
ENV PORT=8080
EXPOSE 8080
USER 10001:10001
CMD ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
