---
name: kraken-operacao
description: Cuida do que faz o serviço rodar em produção depois de sair do WebSphere Liberty e virar um JAR do Spring Boot na mesma infraestrutura on-premise. Cobre imagem e opções da JVM, porta, endereço de saúde do balanceador, log, variáveis e segredos, tempos limite, memória, virada gradual e volta. Use nas tarefas de operação, ao escrever o Dockerfile, quando o balanceador ou a monitoração chamarem /, /health ou /metrics, ou ao preparar a troca em produção.
---

# Operação: a mesma infraestrutura, outro servidor

O balanceador, a monitoração, o coletor de log e a equipe de plantão também são consumidores do serviço. Eles não aparecem no contrato da API e são os primeiros a quebrar.

O serviço continua on-premise. Não proponha nuvem, serviço gerenciado nem troca de plataforma.

## Passos

1. **Endereço de saúde.** A resposta da DUVIDA-02, no `proposal.md`, diz o que o balanceador chama. O Liberty publicava `/`, e às vezes `/health`, `/metrics` e `/openapi`, fora do endereço base da aplicação. No Spring Boot nada disso existe. Copie [assets/EnderecosDoServidor.java](assets/EnderecosDoServidor.java) para o pacote principal, deixe só os endereços que alguém usa e ponha o corpo que está na gravação.
2. **Imagem.** Parta de [assets/Dockerfile](assets/Dockerfile). Mantenha a porta, o usuário e os volumes de hoje.
3. **Opções da JVM.** Leia o `jvm.options` antigo linha por linha. Memória em número fixo (`-Xmx`) pode ficar. Opção do Java da IBM sai (`-Xgcpolicy`, `-Xshareclasses`, `-Xscmx`, `-Xquickstart`). Cada propriedade `-D` precisa de um destino. Fuso e idioma que estavam nesse arquivo valem melhor no `main`, antes do `SpringApplication.run`, com `TimeZone.setDefault` e `Locale.setDefault`: assim não dependem de quem escreve o comando de início. Se vinham de uma variável do ambiente, como `TZ`, continuam nela. `-Dfile.encoding` só funciona no comando.

   Estas opções novas entram só no caso descrito. Ponha as mesmas no `--jvm` do `Servico.java`, que sobe o serviço para a comparação:
   - `-XX:-ShowCodeDetailsInExceptionMessages`, se a mensagem de um `NullPointerException` chega à resposta ou a um log que alguém lê (G14).
   - `-Dsun.net.http.retryPost=false`, se o serviço chama outro sistema e não tem a camada de compatibilidade, que já faz isso (H19). Sem ela, um `POST` pode ir duas vezes quando a conexão cai.
   - `-Djava.util.PropertyResourceBundle.encoding=ISO-8859-1`, se a gravação mostra acento torto vindo de um arquivo de mensagens (G22).
4. **Variáveis e segredos.** Mantenha os nomes de hoje. No `application.properties`: `app.chave=${NOME_DE_HOJE}`. Assim o pipeline não muda. Segredo nunca entra no repositório nem no log.
5. **Log.** Abra uma linha do log de hoje e repita o formato em `logging.pattern.console`: mesma ordem, mesmos separadores, mesmo código de correlação. Se alguém lê o `messages.log`, combine a troca antes. Suba os dois serviços, faça a mesma chamada e conte as linhas de cada log. Nível `DEBUG` no pacote do serviço pega também as classes copiadas das skills, e na raiz pega o Spring inteiro: ponha `INFO` neles, com um `<logger>` para cada um. O log de acesso do Liberty (`accessLogging`) vira `server.tomcat.accesslog.*`, com o mesmo padrão de linha.
6. **Tempos e limites.** Confira cada linha da tabela abaixo.
7. **Virada e volta.** Escreva o plano da decisão D11 com [references/virada.md](references/virada.md).

## Tempos e limites

| O quê | No Liberty | No projeto novo |
|---|---|---|
| Conexão parada | Fecha em 30 s | `server.tomcat.keep-alive-timeout=30s` |
| Cabeçalhos grandes | Aceita mais de 8 KB | `server.max-http-request-header-size=64KB` |
| Formulário | Sem limite | `server.tomcat.max-http-form-post-size=-1` |
| Upload | Sem limite de tamanho, de partes e de nome de arquivo | `spring.servlet.multipart.max-*-size=-1` e `server.tomcat.max-part-*` altos |
| Muitos parâmetros | Aceita mais de 1.000 | `server.tomcat.max-parameter-count=10000` |
| Cabeçalhos da resposta | Aceita mais de 8 KB | `server.tomcat.max-http-response-header-size=64KB`. Sem ela, a resposta vira 500 depois de o método rodar |
| Pedido grande recusado | O consumidor recebe o status | `server.tomcat.max-swallow-size=-1`. Sem ela, a conexão cai no meio do envio |
| Chamadas simultâneas | O servidor ajustava sozinho | Até 200 (`server.tomcat.threads.max`). Só mude com medição |
| Conexões com o banco | 50 por padrão | 10 por padrão. Copie o valor antigo (`kraken-integracoes`) |
| Sessão HTTP | O `session-timeout` do `web.xml`, ou 30 minutos | `server.servlet.session.timeout`, com o mesmo valor (F46) |
| Desligamento | Esperava as chamadas em curso | Também espera, até 30 s. O tempo que a plataforma dá para o contêiner parar precisa ser maior que isso |

## Armadilhas

- **`/actuator/health` responde na porta de gestão**, e não na porta da API. Se o balanceador só alcança a porta da API, use os endereços do passo 1.
- **Saúde que consulta o banco** tira todas as instâncias do ar quando o banco oscila. Se o endereço antigo respondia sem consultar nada, o novo também não consulta.
- **Memória:** o serviço novo não usa a mesma memória do antigo. Meça com a carga de teste antes de definir o limite. Contêiner morto por falta de memória aparece como erro 502 para quem chama.
- **Certificado:** se o HTTPS terminava no Liberty, a chave sai do `server.xml` e vira um `ssl bundle` (`spring.ssl.bundle.*` e `server.ssl.bundle`). Teste com os clientes antigos (G10, G13).
- **Primeira chamada lenta:** chame o endereço de uma rota simples antes de o balanceador mandar tráfego.

## Pronto quando

- A imagem sobe em ambiente de teste com as mesmas variáveis de hoje.
- Os casos `GERAL-v-health*` e os dos endereços do servidor saem iguais, ou têm dispensa aceita por uma pessoa.
- Uma linha de log do serviço novo passa pelo mesmo leitor que a antiga.
- O plano de virada diz quem faz, o que olhar e quando voltar atrás.
