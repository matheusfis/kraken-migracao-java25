# Virada e volta

Os dois serviços ficam no ar ao mesmo tempo, e o tráfego muda aos poucos. A volta precisa ser uma troca de configuração, e não um novo deploy.

## Antes

- [ ] `Espec.java fim` termina com código 0, e o pull request foi revisado.
- [ ] O serviço novo responde em ambiente de teste com as mesmas variáveis, o mesmo banco de teste e os mesmos vizinhos.
- [ ] Teste de carga com a ferramenta que o time já usa: mesma quantidade de chamadas contra os dois serviços. Anote tempo médio, tempo dos 5% mais lentos, erros e memória.
- [ ] A imagem antiga continua publicada, com a versão anotada.
- [ ] Nenhuma mudança de banco nesta entrega. Se houver, os dois serviços precisam funcionar com ela.
- [ ] Quem consome foi avisado da data, mesmo sem precisar mudar nada.

## Durante

| Etapa | Tráfego no novo | Tempo mínimo | Continua se |
|---|---|---|---|
| 1 | Só chamadas de teste, em produção | 1 hora | Todas iguais às gravações que podem rodar em produção (só leitura) |
| 2 | 1 instância, ou perto de 5% | 1 dia útil, com horário de pico | Erros por rota e status iguais aos do antigo |
| 3 | Metade | 1 dia útil | O mesmo |
| 4 | Tudo | 1 semana, com o antigo de prontidão | O mesmo |

Ajuste os tempos ao volume do serviço. Uma rota que roda uma vez por mês só é provada quando rodar.

Compare sempre **por rota**: quantidade de chamadas, distribuição de status, tempo e tamanho da resposta. Um total geral esconde uma rota pequena que quebrou.

## Quando voltar

Combine antes, com número:

- qualquer status que o serviço antigo não devolvia naquela rota;
- erros 5xx acima do que o antigo tinha no mesmo horário da semana anterior;
- tempo dos 5% mais lentos acima do limite combinado;
- um consumidor relatando resposta diferente.

Volte primeiro e investigue depois. A volta é apontar o balanceador para a imagem antiga.

## Cuidados

- **Fila:** os dois serviços podem consumir a mesma fila ao mesmo tempo. A mensagem que um grava, o outro precisa ler.
- **Tarefa agendada:** com os dois no ar, ela roda duas vezes. Desligue no novo até a etapa 4.
- **Cache ou sessão em memória:** quem começou em um serviço pode continuar no outro.

## Depois

- `java openspec/changes/migrar-java25/ferramentas/Espec.java guardar` move a mudança para o arquivo. As gravações viram teste de regressão do serviço novo.
- A camada de compatibilidade fica. Cada peça só sai com o acordo de quem consome, em uma mudança própria.
