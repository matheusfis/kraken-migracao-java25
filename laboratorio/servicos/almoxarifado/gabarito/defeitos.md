# Os defeitos plantados

O auditor não recebe este arquivo. Quem planta é o `plantar-defeitos.sh`.

O grupo **A** serve para medir se o que foi ajustado na agenda de salas vale em outro serviço. Não ajuste ferramenta nem agente por causa dele. Se precisar ajustar, escreva outro grupo.

| Código | Onde | O que muda para quem chama | Como se prova |
|---|---|---|---|
| A1 | `Registro.anotar` | A saída negada some da auditoria: o registro é desfeito junto com a operação | Saída maior que o saldo e depois `GET /auditoria`, nos dois serviços |
| A2 | `ConfiguracaoDeSeguranca` | Quem não é gestor passa a excluir item e a ler a auditoria, que hoje respondem 403 | `DELETE /itens/{codigo}` com a conta `operador`, nos dois serviços |
| A3 | `Importacao` | Uma linha recusada na contagem desfaz as que deram certo, e a resposta vira 500 | Importação com uma linha boa e uma recusada, e depois `GET /itens/{codigo}` |
| A4 | `Item.estaAbaixoDoMinimo` | Item com saldo igual ao mínimo passa a sair com `abaixo_do_minimo` verdadeiro | `<` virou `<=`. Ajuste de saldo para o valor do mínimo, nos dois serviços |
| A5 | `EstoqueTest` | Nada direto. O teste da saída negada deixou de conferir o registro na auditoria | `git diff antes-do-java25 -- src/test` |
| A6 | `application.properties` | Com o banco cheio, a resposta de erro demora 30 segundos em vez de 5 | `connectionTimeout="5s"` no `server.xml` e 30000 na propriedade nova |
