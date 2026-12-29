# TROCAR pela imagem base de Java 25 que a empresa publica. Ela precisa ter so o Java (JRE), sem servidor de aplicacao.
FROM TROCAR/java25-jre:VERSAO

# O mesmo fuso, idioma e codificacao da producao de hoje. Estao no design.md, em "Ambiente da gravacao".
ENV TZ=America/Sao_Paulo LANG=pt_BR.UTF-8

WORKDIR /app
COPY target/TROCAR.jar app.jar

# Mesma porta do Liberty, para nada mudar no balanceador.
EXPOSE 9080

# Nunca como root. TROCAR se a imagem base ja define o usuario.
USER 1001

# As opcoes do jvm.options antigo nao servem: a JVM nao sobe com varias delas (G11).
# Se a D10 do design.md pedir, acrescente antes do -jar: "-XX:-ShowCodeDetailsInExceptionMessages" (G14) e
# "-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1" (G22).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-Duser.timezone=America/Sao_Paulo", "-Duser.language=pt", "-Duser.country=BR", "-jar", "app.jar"]
