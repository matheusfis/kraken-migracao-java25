# Almoxarifado

Estoque do almoxarifado: itens, movimentos, importação da contagem e auditoria. Java 8, JAX-RS, EJB e JPA no WebSphere Liberty 17.0.0.2, versão 2.8.0.

- Endereço: `/almoxarifado/api`
- Porta: variável `PORTA`
- Banco: `jdbc/almox`. No teste, um Derby em memória que nasce vazio e recebe `META-INF/dados-de-teste.sql`.
- `DELETE /itens/{codigo}` e `/auditoria` pedem usuário e senha do papel `gestor`. As contas estão em `liberty/server.xml`, o mesmo arquivo da produção, e as senhas vêm das variáveis `SENHA_GESTORA` e `SENHA_OPERADOR`. No teste, elas valem `teste-gestora` e `teste-operador`.
- Compilar: `mvn package` com o JDK 8. Os testes rodam no mesmo comando.
- Subir com dados de teste: `teste/subir-antigo.sh subir`, com `LIBERTY_HOME`, `JAVA8_HOME` e `PORTA`. Cada subida começa com o banco do zero.
