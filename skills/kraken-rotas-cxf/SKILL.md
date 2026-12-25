---
name: kraken-rotas-cxf
description: Caminho alternativo da migração, em que as classes JAX-RS continuam JAX-RS, com jakarta no lugar de javax, e rodam no Apache CXF dentro do Spring Boot 4. É o mesmo motor que o WebSphere Liberty usava. Use só quando o design.md do serviço diz "Caminho: CXF" na decisão D01, ou quando a comparação não fecha no Spring MVC por causa de MessageBodyWriter, ReaderInterceptor, SSE ou sub-recurso escolhido em tempo de execução. Para o caminho padrão, use kraken-rotas-mvc.
---

# Rotas no Apache CXF

O Liberty usava o Apache CXF por dentro. Manter o motor evita a maior parte das diferenças. O preço é continuar com JAX-RS, que não é o padrão deste pacote.

**Risco a registrar no D01:** o CXF 4.2.5 não declara suporte ao Spring Boot 4.2. Ele rodou no 4.2.1 no laboratório, com 109 chamadas de teste e 430 ao mesmo tempo. Antes de cada atualização do Spring Boot, rode a comparação inteira.

## Passos

1. **Dependências**, no lugar do `spring-boot-starter-webmvc`:

   ```xml
   <dependency><groupId>org.apache.cxf</groupId><artifactId>cxf-spring-boot-starter-jaxrs</artifactId><version>4.2.5</version></dependency>
   <dependency><groupId>com.fasterxml.jackson.jakarta.rs</groupId><artifactId>jackson-jakarta-rs-json-provider</artifactId></dependency>
   ```

   No `maven-compiler-plugin`, configure `<parameters>false</parameters>`. O Spring Boot liga essa opção, e o caminho do campo no erro de validação muda de `criar.arg0.prazo` para `criar.pedido.prazo` (F19).

2. **`application.properties`**, além da base:

   ```
   server.servlet.context-path=/CONTEXTO
   cxf.path=/APPLICATION-PATH
   cxf.servlet.init.hide-service-list-page=true
   ```

3. **Copie a pasta** [assets/compatibilidade](assets/compatibilidade) para um pacote do serviço e complete as duas listas em `ServidorJaxrs.java`. Tudo que tinha `@Provider`, ou que o `Application` registrava, entra na lista. O CXF não procura sozinho.

4. **Troque os imports** de `javax.ws.rs` por `jakarta.ws.rs`, e faça o mesmo em `javax.validation`, `javax.annotation` e `javax.inject`. Não mude mais nada na classe nesta fase.

5. **Parâmetro numérico no caminho.** Para cada `@PathParam` do tipo `int`, `long` ou `short`, troque `{id}` por `{id: -?[0-9]+}`. O motor do Liberty fazia isso por dentro: um texto no lugar do número era rota inexistente, e os filtros não rodavam. No exemplo, isto resolveu 7 de 19 diferenças.

6. **Dependências das classes.** `@Inject` funciona no Spring. O `PorChamada.java` cria um objeto por chamada, como antes, então o campo com dado da chamada continua seguro (A1). As classes injetadas seguem a skill `kraken-integracoes`.

7. **Compare** os casos de cada rota.

## O que ainda fica diferente

No exemplo, 12 de 109 chamadas:

| O quê | Quantas | O que fazer |
|---|---|---|
| Página HTML de erro do servidor antigo, em erro não tratado e em endereço que não existe | 8 | O status é igual. Sugira o desvio à pessoa |
| Página `/` do servidor antigo | 1 | DUVIDA-02 e skill `kraken-operacao` |
| `?_wadl` | 2 | DUVIDA-03 |
| Corpo vazio, quando o JSON vinha do servidor | 1 | O status é igual, e falta um cabeçalho posto por filtro de resposta. Rejeite o corpo vazio antes do método |

## Armadilhas

- **Não use `setServiceBean`** nem `@Component` na classe com `@Path`: um objeto só passa a atender todo mundo (A1).
- **Não use o `JAXRSBeanValidationInInterceptor`** com um objeto por chamada: ele deixa corpo inválido passar com status 200 (A2). Use o `JAXRSBeanValidationInvoker`, que já está no `ServidorJaxrs.java`.
- **O JSON aqui é do Jackson 2** (`com.fasterxml`), e não do Jackson 3. A skill `kraken-json` vale para saber o que o motor antigo lia, mas as classes dela não servem neste caminho.
- **`Application` com `getSingletons()`** registrava objetos prontos. Crie o mesmo objeto em `ServidorJaxrs.java`.

## Pronto quando

- `Contrato.java comparar` dos casos da rota sai igual, a não ser pelas linhas da tabela acima, já em `desvios.md` com o aceite de uma pessoa.
- A rodada com chamadas ao mesmo tempo sai com 0 diferentes.
