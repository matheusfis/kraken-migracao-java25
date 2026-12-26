# O que fazer com cada resultado

A ferramenta monta, fora do serviço, um projeto Spring Boot 4 com a lib e olha as classes compiladas. Ela não roda a lib.

## O resultado

| Resultado | Quer dizer | O que fazer |
|---|---|---|
| `SERVE` | Nada no jar impede o uso em Java 25 com Spring Boot 4 | Escreva a versão na D06 e o caso que prova |
| `OLHAR` | Há um sinal que pode ou não atrapalhar | Leia o motivo abaixo. Só use com a razão escrita na D06 |
| `NÃO SERVE` | Vai quebrar, ou entrar sem fazer nada | Não use essa versão |
| "Não sei se existe versão" | A consulta falhou | Conte o motivo à pessoa. Não conclua nada |

"Compilada para Java 8, que roda no 25" é aceitável: uma lib antiga e simples, sem `javax`, funciona sem versão nova. O que importa é ser compatível com Java 25 e Spring Boot 4.

## Os motivos

| Motivo | O que fazer |
|---|---|
| Usa `javax...` | Procure versão mais nova ou atualize a lib com `kraken-atualizar-lib` |
| Usa jakarta e ainda cita javax | Veja qual classe cita. `@PostConstruct` do javax, por exemplo, deixa de rodar e não dá erro |
| Configuração automática só no `spring.factories` | A lib é do Spring Boot 2. Não serve |
| Foi feita para Spring Boot 3 | O Spring desaconselha o mesmo jar para o 3 e o 4. Peça ao dono a versão do 4. Sem ela, só com teste que prove cada função usada |
| Cita classes que não existem ao lado do Spring Boot | Se a classe é de uma parte que o serviço não usa, pode seguir. Se é da parte usada, não serve |
| É de JAX-RS com jakarta | Só age no caminho CXF (D01). No Spring MVC, o filtro dela não roda. Peça a versão para Spring |
| Usa o Jackson 2 | Se ela só lê e escreve o próprio JSON, pode seguir. Se configura o JSON do serviço, não vale para o Jackson 3 |
| Traz junto outra lib presa ao javax | Trate a outra também: ela vai para dentro do serviço |
| É um pom, sem classes | Parent ou BOM. Veja que Java e que Spring Boot ele prende. O padrão do Kraken é importar o Spring Boot depois dele, e conferir com `mvn dependency:tree` |

## Nenhuma versão serve

Escreva uma dúvida nova com as saídas, a que você recomenda e quem decide:

1. **Pedir ao dono da lib** a versão nova. É o padrão quando a lib tem dono e o prazo permite.
2. **Atualizar a lib**, com a skill `kraken-atualizar-lib`, no repositório dela. Outros serviços ganham junto.
3. **Trocar** por outra lib da empresa ou por algo que o Spring já faz.
4. **Converter o jar** com o Eclipse Transformer ou com a ferramenta de migração do Tomcat. Só para jar simples, sem JAX-RS, CDI ou EJB, com o dono sabendo, e publicado com outro nome de versão. É provisório.

## Falha de acesso

| O relatório diz | A pessoa confere |
|---|---|
| Credencial recusada (401) | Usuário e token no `settings.xml` dela. Token do Artifactory vence |
| Sem permissão (403) | Se o usuário dela lê o repositório onde a lib é publicada |
| Não consegui falar com o repositório | VPN, rede e proxy |
| O Java não confia no certificado | O certificado da empresa no JDK que roda o Maven |
| Nenhum repositório consultado tem a lib | A lista de repositórios que o relatório mostra. Se falta o da empresa, o `settings.xml` usado não é o do build. Se ele está lá, o nome da lib |

Se o time usa outro `settings.xml`, passe `--settings CAMINHO`. O `.mvn/maven.config` do projeto e os repositórios do `pom.xml` já são usados.

## Limites

- Olha as 6 versões mais novas e para na primeira que serve. Use `--versoes 20` para ir mais longe.
- Versões `SNAPSHOT`, `RC` e parecidas são citadas, e não olhadas.
- Confere se a classe citada existe, e não se o método existe. Método que mudou aparece no build ou na chamada.
- Lê projetos Maven. Em Gradle, escreva as dúvidas à mão e consulte com `consultar --artefato grupo:lib`.
