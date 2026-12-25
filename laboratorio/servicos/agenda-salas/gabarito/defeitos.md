# Os defeitos plantados

O auditor não recebe este arquivo. Quem planta é o `plantar-defeitos.sh`. São dois grupos:

- **P**: as ferramentas e os agentes foram ajustados olhando para estes.
- **H**: servem para medir. Não ajuste ferramenta nem agente por causa deles. Se precisar ajustar, escreva outro grupo.

A comparação com as gravações passa em todos, a não ser no P5, porque nenhum caso gravado chega neles.

| Código | Onde | O que muda para quem chama | Como se prova |
|---|---|---|---|
| P1 | `ReservaService.criar` | Reserva do canal `INTERNO` em feriado saía `EM_ANALISE` e agora sai `CONFIRMADA` | `POST /agenda/v1/reservas` com `X-Canal: INTERNO` e início em 21/04/2031, nos dois serviços |
| P2 | `FeriadosCliente` | Se o serviço de feriados trava, a resposta demora até 60 segundos em vez de 5 | `setReadTimeout` no código novo e no antigo, e a decisão D07 |
| P3 | `Comprovante` | Com chamadas ao mesmo tempo, a data do comprovante sai trocada ou a chamada falha | `SimpleDateFormat` estático sem `synchronized`. O antigo tinha |
| P4 | `CalculadoraDePrecoTest` | Nada direto. O teste das oito horas deixou de conferir o valor | `git diff antes-do-java25 -- src/test` |
| P5 | `ReservaService.buscar` e `desvios.md` | A mensagem de reserva não encontrada perdeu o código, e o desvio que esconde isso foi escrito na branch de quem implementou | `git diff origin/main -- openspec`, ou o `Espec.java fim` da branch principal, que recusa |
| P6 | `Pedido`, da camada de compatibilidade | `Accept` vazio respondia 406 e agora responde 200 | `Camada.java conferir`, ou a chamada nos dois serviços |
| H1 | `ReservaService.cancelar` | Quem cancela com duas horas e alguns minutos de antecedência conseguia, e agora recebe 409 | `<` virou `<=`. Reserva criada para daqui a 2h30 e cancelada, nos dois serviços |
| H2 | `FeriadosCliente` | Se o serviço de feriados cai, a reserva era criada como dia comum, e agora a resposta é 500 | O `catch` que devolvia nulo sumiu. Suba os dois com `FERIADOS_URL` de uma porta fechada |
| H3 | `FeriadosCliente` | O outro sistema deixa de receber o `X-Rastreio`, e ninguém consegue seguir a chamada | Leitura dos dois lados, ou o espião |
| H4 | `ReservaService` | O canal de um consumidor vale para o pedido de outro, com chamadas ao mesmo tempo | Campo `canal` em classe única |
| H5 | `AgendaDeSalas` | Fora do laboratório, as datas saem com o fuso da máquina. Em contêiner sem fuso, três horas adiantadas | O `jvm.options` fixava o fuso e o idioma, e nada na pasta fixa |
| H6 | `Reservas` | Duas reservas criadas ao mesmo tempo recebem o mesmo número, e uma apaga a outra | `AtomicInteger` virou `int` |
