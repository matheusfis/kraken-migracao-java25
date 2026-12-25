# Do web.xml e do server.xml para a configuração

## Índice

1. O exemplo inteiro
2. Linha por linha
3. Qual regra vence
4. LDAP
5. Teste local
6. Endereço escrito de outro jeito

## 1. O exemplo inteiro

Antes, no `web.xml` e no `server.xml`:

```xml
<security-constraint>
  <web-resource-collection><url-pattern>/api/*</url-pattern></web-resource-collection>
  <auth-constraint><role-name>operador</role-name><role-name>gestor</role-name></auth-constraint>
</security-constraint>
<security-constraint>
  <web-resource-collection><url-pattern>/api/itens/*</url-pattern><http-method>DELETE</http-method></web-resource-collection>
  <auth-constraint><role-name>gestor</role-name></auth-constraint>
</security-constraint>
<security-constraint>
  <web-resource-collection><url-pattern>/api/saude</url-pattern></web-resource-collection>
</security-constraint>
<login-config><auth-method>BASIC</auth-method><realm-name>Estoque</realm-name></login-config>
```

```xml
<application location="estoque.war">
  <application-bnd>
    <security-role name="gestor"><group name="GestoresDoEstoque"/></security-role>
    <security-role name="operador"><special-subject type="ALL_AUTHENTICATED_USERS"/></security-role>
  </application-bnd>
</application>
```

Depois:

```java
@Configuration
@Import(PecasDaSeguranca.class)
class ConfiguracaoDeSeguranca {

    @Bean
    SecurityFilterChain senhaEPapeis(HttpSecurity http, AuthenticationManager usuarios) throws Exception {
        return SegurancaDoServidor.comSenha("Estoque")
                .papelDeGrupos("gestor", "GestoresDoEstoque")
                .papelDeQuemTemSenha("operador")
                .proteger("/api/*", "operador", "gestor")
                .protegerVerbos("/api/itens/*", Set.of("DELETE"), "gestor")
                .liberar("/api/saude")
                .verboTrocadoPassa()
                .montar(http, usuarios);
    }
}
```

Os endereços ficam como estão no `web.xml`, sem o endereço base (`contextRoot`). Não troque `/api/*` por `/api/**`.

## 2. Linha por linha

| No Liberty | Aqui |
|---|---|
| `realm-name` do `login-config` | `comSenha("...")`. Sem `realm-name`, use o `realm` do cadastro de usuários, e confira no `WWW-Authenticate` gravado |
| `security-constraint` com papéis | `proteger("/api/*", "papel1", "papel2")` |
| Com `http-method` | `protegerVerbos("/api/*", Set.of("POST", "PUT"), "papel")` |
| Com `http-method-omission` | Escreva todos os verbos que não foram omitidos |
| `role-name` `**` | `proteger("/api/*", "**")`: qualquer um com a senha certa |
| `role-name` `*` | Escreva todos os papéis dos `security-role` do `web.xml`. Não medido |
| `<auth-constraint/>` vazio | `proteger("/api/interno/*")`, sem papel |
| Sem `auth-constraint` | `liberar("/api/saude")` |
| `security-role` com `group` | `papelDeGrupos("papel", "grupo1", "grupo2")` |
| `security-role` com `user` | `papelDeUsuarios("papel", "usuario")` |
| `special-subject` `ALL_AUTHENTICATED_USERS` | `papelDeQuemTemSenha("papel")` |
| `special-subject` `EVERYONE` | `papelDeTodos("papel")`: o endereço fica aberto até sem senha |
| Papel sem linha no `application-bnd` | Com `basicRegistry`, `papelDeGrupos("papel", "papel")`. Com LDAP, `papelDeGrupos("papel")`, porque ninguém tinha |
| `group` com `access-id` | O nome do grupo que está no `cn` do `access-id` |
| `-Dfile.encoding` no `jvm.options` | `charsetDaSenha(StandardCharsets.ISO_8859_1)`, quando não for UTF-8 |

Papel que só aparece em `@RolesAllowed` ou `isUserInRole` também precisa da linha `papelDe...`. Sem ela, ninguém tem o papel e nenhum erro avisa.

## 3. Qual regra vence

Vale o que foi medido no Liberty:

1. Separe as regras que citam o verbo do pedido. Regra sem `http-method` cita todos.
2. Entre elas, vale a do endereço mais específico: o igual, depois o caminho mais longo, depois a extensão (`*.csv`) e por fim `/`.
3. Regras com o mesmo endereço se somam. Uma vazia fecha para todos, e uma sem `auth-constraint` abre.

Duas consequências que surpreendem: uma regra só para `DELETE` em `/api/itens/*` não abre o `GET` quando há regra em `/api/*`; e `/api/exato` não cobre `/api/exato/`. Verbo que nenhuma regra cita fica aberto. A peça faz igual, então não tente arrumar na migração. Se achar um buraco, registre no `duvidas.md`.

## 4. LDAP

```xml
<ldapRegistry realm="Empresa" host="ldap.exemplo" port="636" sslEnabled="true" baseDN="dc=exemplo,dc=com"
    bindDN="cn=consulta,dc=exemplo,dc=com" bindPassword="${env.LDAP_SENHA}" ldapType="Custom" recursiveSearch="true">
  <customFilters userFilter="(&amp;(uid=%v)(objectclass=inetOrgPerson))" userIdMap="*:uid"
      groupIdMap="*:cn" groupMemberIdMap="groupOfNames:member;groupOfUniqueNames:uniqueMember"/>
</ldapRegistry>
```

```java
@Bean
AuthenticationManager usuarios(@Value("${ldap.endereco}") String endereco, @Value("${ldap.usuario}") String usuario,
        @Value("${ldap.senha}") String senha) {
    return CadastroLdap.em("dc=exemplo,dc=com", endereco)
            .consultandoCom(usuario, senha)
            .usuarios("(&(uid=%v)(objectclass=inetOrgPerson))", "uid")
            .grupos("cn", "member", "uniqueMember")
            .gruposDentroDeGrupos()
            .montar();
}
```

Quando o `server.xml` não traz os filtros, valem os do tipo. Li estes nos metadados do Liberty 17.0.0.2:

| `ldapType` | `userFilter` | `userIdMap` | `groupMemberIdMap` |
|---|---|---|---|
| Microsoft Active Directory | `(&(sAMAccountName=%v)(objectcategory=user))` | `user:sAMAccountName` | `memberOf:member` |
| IBM Tivoli Directory Server | `(&(uid=%v)(objectclass=ePerson))` | `*:uid` | `ibm-allGroups:member;ibm-allGroups:uniqueMember;groupOfNames:member;groupOfUniqueNames:uniqueMember` |

- `recursiveSearch` vem desligado. Só chame `gruposDentroDeGrupos()` se ele estiver `true`.
- O tempo limite de conexão e de busca era de 1 minuto. A peça usa o mesmo, e `limite(...)` troca.
- O `authCache` guardava quem acertou a senha por 10 minutos, com até 25.000 entradas. A peça faz igual, e `senhaValePor(...)` troca. Sem isso, cada pedido viraria uma ida ao LDAP.
- `failoverServers` viram o segundo endereço em diante no `em(...)`.
- `ldaps://` usa o `truststore` do Java. O certificado que estava no `keyStore` do Liberty precisa ir para lá.
- O Liberty aceitava também o nome completo do diretório (`uid=ana,ou=pessoas,...`) no lugar do usuário. A peça responde 401. Se alguém entra assim, registre a dúvida.
- Medido com um diretório de teste do tipo `Custom`. Active Directory e o da IBM não foram medidos: rode a comparação com o diretório de homologação antes de publicar.

## 5. Teste local

Para comparar na máquina do desenvolvedor, os dois lados precisam dos mesmos usuários de teste. No antigo, um `basicRegistry` de teste. No novo, um `@TestConfiguration` ou um perfil que nunca vai para produção:

```java
@Bean
@Profile("teste-local")
AuthenticationManager usuariosDeTeste(@Value("${TESTE_SENHA_GESTORA}") String senha) {
    return new ProviderManager(new DaoAuthenticationProvider(new InMemoryUserDetailsManager(
            User.withUsername("gestora").password("{noop}" + senha).authorities("GestoresDoEstoque").build())));
}
```

As `authorities` são os grupos do usuário, e não os papéis. Quem não tem grupo recebe um nome qualquer, porque o Spring não aceita a lista vazia.

Nos casos do contrato, a credencial é `Basic ${basico:USUARIO:VARIAVEL}`, e a senha vem da variável de ambiente. Grave cada rota protegida quatro vezes: com o papel certo, sem o papel, com senha errada (o mesmo usuário, com a variável da senha de outro) e sem senha.

## 6. Endereço escrito de outro jeito

O Liberty conferia a regra no endereço já limpo, e o motor escolhia a rota pelo texto cru. Por isso `//api/x`, `/api/%78` e `/api/x;a=1` nunca pulavam a senha. O filtro que o Spring Security traz responde 400 a esses pedidos, e quem monta a URL com uma barra a mais seria cortado. A `PecasDaSeguranca` tira esse filtro, e a `SegurancaDoServidor` confere todas as leituras do endereço: o pedido precisa atender a regra de cada uma. Uma peça não anda sem a outra.

Em 204 pedidos com endereço ou verbo fora do comum, 30 deram status diferente do antigo. São erros que trocaram de número ou pedidos que a versão nova barra a mais, como um código de item com `../` codificado no meio. Nenhum abriu o que era fechado.
