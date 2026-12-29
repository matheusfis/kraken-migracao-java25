# Filtros e servlets comuns, web.xml e arquivos públicos

Aqui está o que o serviço antigo fazia fora do JAX-RS: classes de `javax.servlet.Filter` e `HttpServlet`, o `web.xml` e a pasta `src/main/webapp`. O Spring Boot não lê nada disso, e sobe sem avisar. Cada item precisa de um lugar novo.

Com a camada copiada, o pedido e a resposta que filtros, servlets e rotas recebem se comportam como os do Liberty. Por isso, o código dessas classes quase não muda: troque `javax.servlet` por `jakarta.servlet` e leve o resto como está. Não reescreva para o jeito do Spring.

## Para onde vai cada item

| No serviço antigo | No serviço novo |
|---|---|
| `<filter>` do `web.xml` | Um `FilterRegistrationBean` para cada um, com os endereços do `<filter-mapping>` em `addUrlPatterns` e os `<init-param>` em `addInitParameter` |
| `@WebFilter`, `@WebServlet`, `@WebListener` | `@ServletComponentScan` na classe principal, com o pacote deles |
| `<servlet>` do `web.xml` | Um `ServletRegistrationBean`, com os endereços do `<servlet-mapping>` |
| `<listener>` | Um `ServletListenerRegistrationBean` |
| `<error-page>` (F41) | Um bean `ErrorPageRegistrar`, de `org.springframework.boot.web.error`, com as mesmas páginas. A camada entende quais são do serviço |
| `<session-config>` (F46) | `server.servlet.session.timeout`, com o `m` de minutos: `<session-timeout>5</session-timeout>` vira `5m`. Os outros dois ajustes já estão no modelo de `application.properties` |
| `<context-param>` (E28) | `server.servlet.context-parameters.NOME=valor` |
| `<welcome-file>` | `compatibilidade.pagina-inicial`. Sem a linha, vale `index.html` |
| `<mime-mapping>` | `compatibilidade.tipos-de-arquivo=extensao=tipo`, com vírgula entre um par e outro |
| `<security-constraint>`, `<login-config>`, `<security-role>` | Skill `kraken-seguranca` |
| Arquivo de `src/main/webapp` (E27) | `src/main/resources/webapp`, com as mesmas pastas, menos `WEB-INF` e `META-INF`. Não use a pasta `static`: mudam o tipo, o cache e os verbos aceitos |
| Arquivo lido com `getServletContext().getResourceAsStream("/WEB-INF/x")` (E28) | `src/main/resources`, lido com o `getResourceAsStream` da classe |
| Página `.jsp` | Não roda no jar do Spring Boot. Vira uma rota que devolve o mesmo HTML, se alguém a chama. É dúvida para a pessoa |

```java
@Configuration
class FiltrosDoServico {
    @Bean
    FilterRegistrationBean<Porteiro> porteiro() {
        FilterRegistrationBean<Porteiro> filtro = new FilterRegistrationBean<>(new Porteiro());
        filtro.addUrlPatterns("/api/*");
        filtro.setOrder(1);
        return filtro;
    }

    @Bean
    ErrorPageRegistrar paginasDeErro() {
        return paginas -> paginas.addErrorPages(new ErrorPage(HttpStatus.NOT_FOUND, "/erro/404.html"));
    }
}
```

- **A ordem dos filtros** era: primeiro os do `web.xml`, na ordem dos `<filter-mapping>`; depois os `@WebFilter`, pelo nome da classe. Repita com `setOrder(1)`, `setOrder(2)` e assim por diante. Os que vierem do `@ServletComponentScan` ficam depois desses, na mesma ordem de antes.
- **Nunca use `Ordered.HIGHEST_PRECEDENCE`:** é a posição da camada. O filtro passaria na frente dela e veria o pedido do Tomcat, com `getPathInfo()` nulo, cookie com aspas e acento trocado.
- **Um filtro com `@Component` já se registra sozinho**, para todo endereço. Com o `FilterRegistrationBean` ao lado, escolha um dos dois.

## O que a camada já resolve

Nada a fazer nestes pontos, além de provar com um caso gravado:

| O que o código faz | Código |
|---|---|
| Lê `getServletPath()` e `getPathInfo()` para liberar ou barrar um caminho | E24 |
| Lê cookie, parâmetro e charset | E26, E30 |
| Pergunta por HTTPS, servidor ou endereço de quem chamou, atrás de um proxy | E31 |
| Lê campo de formulário pelo `HttpServletRequest` dentro da rota | E32 |
| Embrulha o pedido (`HttpServletRequestWrapper`) para limpar texto, guardar o corpo para o log ou acrescentar cabeçalho | E33 |
| Embrulha a resposta para guardar o corpo ou o status | E33 |
| Barra com `sendError(401, "texto")` | F40 |
| Redireciona com `sendRedirect` | F42 |
| Escreve direto na resposta e grava cookie | F43, F44 |

**Um embrulho que troca só o `getParameter` nunca mudou o que a rota recebia (E33).** O motor antigo lia a URL por `getQueryString()`, e a camada lê igual. Se o filtro parecia limpar o texto e a gravação mostra o texto sujo, é assim que fica. Avise a pessoa no `duvidas.md`, porque o serviço pode estar sem uma proteção que o time acha que tem.

## O que muda mesmo com a camada

- **Cabeçalho ou status posto depois do `doFilter`:** no Liberty a resposta de um servlet já tinha saído, e quem chama nunca via essa linha. No serviço novo ela chega. Não traga a linha.
- **`getServletContext().getRealPath(...)`** era nulo dentro do WAR e agora aponta para uma pasta temporária (E28). Se o código testa o nulo, escreva o caminho que ele seguia.
- **Verbo que o servlet não trata** responde 405 com `Allow` (E29). A chamada já falhava.

## Pronto quando

- Cada `<filter>`, `<servlet>`, `<listener>`, `<error-page>`, `<context-param>` e `<session-config>` do `web.xml` tem um destino escrito no `design.md`.
- Os casos `GERAL-v-arquivo-*`, e os que cada filtro barra ou redireciona, saem iguais.
