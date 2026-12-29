# Tasks

**Quem implementa: abra a skill `kraken-atualizar-lib` antes da primeira tarefa e siga o "Chat 2" dela.** Ela traz as peças prontas dos filtros, já medidas contra o Liberty, as armadilhas do Spring Boot 4 e a ferramenta da 3.3. Se ela não está instalada, pare e avise a pessoa.

Uma por vez, com um commit em cada uma. Só marque `[x]` depois de rodar o comando de Confere e ele passar.

## 1. Na versão antiga

- [ ] 1.1 Escrever os testes que faltam para cada linha de "O que a lib faz hoje"
  - Confere: `mvn -q test`, com o JDK 8

## 2. Na versão nova

- [ ] 2.1 Trocar o build, a versão e as dependências. O código antigo ainda não compila aqui
  - Confere: `mvn -q dependency:resolve`, com o JDK 25
- [ ] 2.2 PREENCHER: uma tarefa para cada peça da L01. A última fecha com `mvn -q -DskipTests package`
  - Confere: `PREENCHER`
- [ ] 2.3 Levar os testes da 1.1, com as mesmas verificações
  - Confere: `mvn test`, com o mesmo número de testes da 1.1

## 3. Prova

- [ ] 3.1 Aplicação Spring Boot 4 mínima que usa a lib, em porta de verdade: cada chamada da 1.1, com e sem o que a lib exige, em sucesso, 404, 405, 406, 415, erro tratado e erro 500, e a peça trocada pelo serviço
  - Confere: `mvn -q verify`
- [ ] 3.2 Comparar a API pública e explicar cada item
  - Confere: `mvn -q verify -Pcomparar-api -Dversao.antiga=VERSAO && ls target/japicmp`
- [ ] 3.3 Olhar o jar pronto
  - Confere: `Libs.java olhar`, com resultado `SERVE`
- [ ] 3.4 Escrever como migrar da versão antiga para a nova, no `CHANGELOG.md` ou no README
  - Confere: releia e ache as quatro partes: a dependência nova, o que trocar no código, o que passou a ser automático e até quando a linha antiga recebe correção
