# Encomendas

API de cotação, postagem e rastreio de encomendas. Java 8, JAX-RS, WebSphere Liberty 17.0.0.2.

- Build: `mvn package`, com JDK 8. Gera `target/encomendas.war`.
- Servidor: `liberty/server.xml` e `liberty/jvm.options`. Variáveis de ambiente: `PORTA` e `CIDADES_URL`.
- Na máquina: `java teste/Cidades.java 9110` (serviço de cidades de mentira, com JDK 11 ou mais novo) e `teste/subir-antigo.sh subir`. O script pede `LIBERTY_HOME` e `JAVA8_HOME`, e aceita `PORTA` e `CIDADES_URL`.
- Endereço em produção: `http://SERVIDOR:PORTA/encomendas`.
- Consome o serviço de cidades (`GET /cidades/CEP` e `POST /avisos`).
- Quem consome: lojas parceiras, impressoras de etiqueta dos galpões, site e atendimento.
