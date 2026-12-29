# Tasks

Uma por vez, com um commit em cada uma. Só marque `[x]` depois de rodar o comando de Confere e ele passar.

## 1. Na versão antiga

- [ ] 1.1 Escrever os testes que faltam para cada linha de "O que a lib faz hoje"
  - Confere: `mvn -q test`, com o JDK 8

## 2. Na versão nova

- [ ] 2.1 Trocar o build, a versão e as dependências
  - Confere: `mvn -q -DskipTests package`, com o JDK 25
- [ ] 2.2 PREENCHER: uma tarefa para cada peça da L01
  - Confere: `PREENCHER`
- [ ] 2.3 Levar os testes da 1.1, com as mesmas verificações
  - Confere: `mvn -q test`

## 3. Prova

- [ ] 3.1 Aplicação Spring Boot 4 mínima que usa a lib, em porta de verdade: cada chamada da 1.1, com e sem o que a lib exige, em sucesso, 404, 405, 406, 415, erro tratado e erro 500, e a peça trocada pelo serviço
  - Confere: `mvn -q verify`
- [ ] 3.2 Comparar a API pública e explicar cada item
  - Confere: `mvn -q verify -Pcomparar-api -Dversao.antiga=VERSAO && ls target/japicmp`
- [ ] 3.3 Olhar o jar pronto
  - Confere: `Libs.java olhar`, com resultado `SERVE`
- [ ] 3.4 Escrever como migrar da versão antiga para a nova
  - Confere: um serviço de teste migrou só com esse texto
