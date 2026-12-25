# Agenda de salas

API de reserva de salas. Java 8, JAX-RS, WebSphere Liberty 17.0.0.2.

- Build: `mvn package`, com JDK 8. Gera `target/agenda-salas.war`.
- Servidor: `liberty/server.xml` e `liberty/jvm.options`. Variáveis de ambiente: `PORTA` e `FERIADOS_URL`.
- Na máquina: `java teste/Vizinho.java 9100` (feriados de mentira, com JDK 11 ou mais novo) e `teste/subir-antigo.sh subir`. O script pede `LIBERTY_HOME` e `JAVA8_HOME`, e aceita `PORTA` e `FERIADOS_URL`.
- Endereço em produção: `http://SERVIDOR:PORTA/agenda/v1`.
- Consome o serviço de feriados (`GET /feriados/AAAA-MM-DD`, texto puro).
- Quem consome: portal interno, aplicativo de celular e a rotina noturna de faturamento.
