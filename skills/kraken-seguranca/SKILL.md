---
name: kraken-seguranca
description: Leva para o Spring Security a senha e o papel que o WebSphere Liberty conferia antes do código, com o mesmo 401 e o mesmo 403. Cobre security-constraint e login-config do web.xml, application-bnd, basicRegistry e ldapRegistry do server.xml, @RolesAllowed, @DenyAll, isUserInRole, cookie LtpaToken2 e regra que cita o verbo. Use quando o inventário mostrar F33, F34 ou F35, quando o web.xml tiver auth-constraint, quando faltar Authorization ou papel em um caso gravado, ou quando a comparação mostrar 401 ou 403 no lugar de outro status. Não use em serviço que só confere token dentro de um filtro próprio.
---

# Senha e papel conferidos pelo servidor

No Liberty, o `web.xml` e o `server.xml` barravam o pedido antes de o motor escolher a rota. Nenhuma classe do serviço mostra isso. Quem copia só o código deixa a API aberta; quem liga o Spring Security como ele vem muda a resposta de todo mundo. Em 115 chamadas de teste, o padrão do Spring trocou o status de 23 e pôs cabeçalhos novos em todas. Com as peças desta skill, o status ficou igual em 114, com usuários no `server.xml` e com LDAP.

## Quando esta skill não serve

Pare e registre a dúvida se o serviço usa algo desta lista, que o inventário mostra nos avisos. Nada disso foi medido, e a troca muda como o consumidor entra:

- `auth-method` `FORM`, `CLIENT-CERT` ou `DIGEST`, e `transport-guarantee` `CONFIDENTIAL`.
- No `server.xml`: `openidConnectClient`, `mpJwt`, `samlWebSso20`, `oauthProvider`, `spnego`, `trustAssociation` ou `safRegistry`.

Se o serviço confere o token em um `ContainerRequestFilter` dele e o `web.xml` não tem `auth-constraint`, não ponha o Spring Security: o filtro vira filtro e nada mais muda (F16). Token próprio em base64, que não é JWT, segue a referência do token legado da skill `kraken-java25`.

## Passos

1. **Junte as linhas.** O `inventario.md` lista cada regra do `web.xml` com endereço, verbos e papéis. No `server.xml`, veja `application-bnd`, o cadastro de usuários (`basicRegistry` ou `ldapRegistry`) e `webAppSecurity`. O `server.xml` do repositório pode não ser o de produção: confirme com a pessoa.
2. **Confira as respostas da especificação** (D08). Sem elas, não siga:
   - Alguém entra só com o cookie `LtpaToken2`, sem mandar a senha?
   - A regra que cita verbo mantém a passagem do verbo trocado ou fecha?
   - Qual é o endereço do LDAP e de onde vem a senha de consulta?
3. **Ponha as dependências** no `pom.xml`, sem versão: `spring-boot-starter-security` e, com LDAP, `org.springframework.security:spring-security-ldap`. Não use o `spring-boot-starter-ldap`: ele põe o LDAP na verificação de saúde, e o diretório fora do ar passaria a reiniciar o serviço.
4. **Copie as peças.** `BASE` é a pasta desta skill e `CAMADA` é a da skill `kraken-rotas-mvc`:

   ```
   java "CAMADA/scripts/Camada.java" copiar "BASE/assets/seguranca" meu.pacote.seguranca
   java "CAMADA/scripts/Camada.java" copiar "BASE/assets/ldap" meu.pacote.seguranca
   ```

   A segunda linha é só para quem usa LDAP. Não edite as cópias.
5. **Escreva a configuração** com o guia [references/web-xml.md](references/web-xml.md): ele mostra o XML e o Java lado a lado. Cada linha do `web.xml` e do `application-bnd` vira uma chamada, na mesma ordem.
6. **Troque o que o código pergunta:** `SecurityContext.getUserPrincipal()` e `isUserInRole()` viram os mesmos métodos do `HttpServletRequest`. `@RolesAllowed`, `@DenyAll` e `@PermitAll` ficam onde estão, só com o pacote `jakarta.annotation.security`. Não ligue `@EnableMethodSecurity`: ele responderia com outro corpo.
7. **Compare** com a gravação, com usuário certo, usuário sem papel, senha errada e sem senha.

## O que a peça repete do Liberty

| Situação | Resposta |
|---|---|
| Sem senha, ou senha errada, em endereço protegido | 401 sem corpo, com `WWW-Authenticate: Basic realm="..."`. Vale também para rota que não existe e para `OPTIONS` |
| Senha certa sem o papel | 403 com `Error 403: AuthorizationFailed` em `text/html` |
| `<auth-constraint/>` vazio | 403 para todos, sem pedir senha |
| Senha errada em endereço aberto | É ignorada, e a rota responde |
| `@RolesAllowed` ou `@DenyAll` na rota | 403 sem corpo, mesmo sem login, e nenhum tratador de erro vê |
| Quem entrou com senha | A resposta leva `Expires` de 1994 e `Cache-Control: no-cache="set-cookie, set-cookie2"` |
| Credencial | Só `Basic`, com essa caixa e um espaço. Usuário e senha com acento seguem o `file.encoding` do servidor antigo |
| LDAP | O nome do usuário é o que está no diretório, e não o digitado. Senha certa vale 10 minutos sem nova consulta |

## O que uma pessoa precisa decidir

- **Cookie `LtpaToken2` (F35).** O Liberty mandava esse cookie a quem entrava com senha, e quem voltava só com ele entrava sem senha, por até duas horas e em qualquer servidor com a mesma chave. A versão nova não cria nem aceita o cookie. Quem manda a senha em todo pedido não sente. Quem guarda o cookie e deixa de mandar a senha passa a receber 401. Peça a contagem de pedidos com o cookie e sem `Authorization`, sem gravar o valor dele, que é uma credencial. Se alguém depende disso, a migração para até haver uma saída combinada com esse consumidor.
- **Verbo trocado (F34).** O Liberty confere só o verbo da linha do pedido. Uma regra que cita `DELETE` não barra um `POST` com `X-HTTP-Method-Override: DELETE`, e o motor antigo executa a exclusão. Manter é o fiel; fechar é o seguro, e pode barrar quem usa esse caminho de boa-fé. A peça não sobe sem a escolha: `verboTrocadoPassa()` ou `verboTrocadoConfere()`.

## Armadilhas

- **Papel vem do `application-bnd`, não do nome.** Um grupo `gestores` pode dar o papel `gestor`. Papel sem linha: com `basicRegistry`, era do grupo de mesmo nome; com LDAP, não era de ninguém.
- **`&amp;` no `userFilter`** é jeito de escrever `&` em XML. No Java, escreva `&`.
- **Regra em `/*` alcançaria a verificação de saúde.** A peça vale só na porta do serviço. Se a porta de gestão for a mesma do serviço, o `/actuator/health` pede senha e a plataforma reinicia o serviço sem parar.
- **Senha no repositório.** A senha de consulta do LDAP entra por variável de ambiente. Se achar uma no `server.xml`, mesmo com `{xor}`, avise a pessoa.
- **Usuário em memória é só para o teste local.** Ele ignora maiúscula no nome, e não prova nada sobre o LDAP.

## Pronto quando

- Cada `security-constraint` e cada `security-role` do antigo tem a chamada correspondente, na mesma ordem.
- Os casos com usuário certo, sem papel, com senha errada e sem senha saem iguais aos gravados.
- `java "CAMADA/scripts/Camada.java" conferir "BASE/assets/seguranca" meu.pacote.seguranca` sai com código 0.
- As decisões sobre o cookie e sobre o verbo trocado estão na especificação, com o nome de quem decidiu.
