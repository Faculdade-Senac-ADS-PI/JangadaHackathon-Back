# Imagem de produção da API (usada pelo Railway). Dois estágios:
# o primeiro compila com o JDK; o segundo leva só o JAR e um JRE, bem menor.

# ---- Estágio 1: compilar --------------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Baixa as dependências antes de copiar o código: enquanto o pom.xml não muda,
# esta camada fica em cache e os builds seguintes são bem mais rápidos.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -q -DskipTests package && mv target/caderneta-api-*.jar app.jar

# ---- Estágio 2: executar --------------------------------------------------
FROM eclipse-temurin:25-jre
WORKDIR /app

# Não roda como administrador dentro do container.
RUN useradd --system --uid 1001 app
COPY --from=build /app/app.jar app.jar
USER app

# Planos pequenos têm pouca memória: limita o heap e usa o coletor mais leve.
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"

# O Railway informa a porta pela variável PORT (a aplicação já lê); localmente cai em 8000.
EXPOSE 8000
ENTRYPOINT ["java", "-jar", "app.jar"]
