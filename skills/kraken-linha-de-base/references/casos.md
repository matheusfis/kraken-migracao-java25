# Formato de contrato/casos.json e contrato/ruido.json

Os dois arquivos são uma lista simples, que começa com `[`.

## Casos

```json
[
  {
    "id": "ROTA-001-ok",
    "metodo": "GET",
    "caminho": "/contexto/api/itens/1",
    "cabecalhos": { "Accept": "application/json", "Authorization": "Bearer ${env:TOKEN_TESTE}" }
  },
  {
    "id": "ROTA-002-ok",
    "metodo": "POST",
    "caminho": "/contexto/api/itens",
    "cabecalhos": { "Content-Type": "application/json" },
    "corpo": { "valor": 10.50, "prazo": 3 },
    "guarda": { "novo": "$.numero", "local": "cabecalho:Location" }
  },
  { "id": "ROTA-001-criado", "metodo": "GET", "caminho": "/contexto/api/itens/${novo}" },
  { "id": "ROTA-002-json-quebrado", "metodo": "POST", "caminho": "/contexto/api/itens",
    "cabecalhos": { "Content-Type": "application/json" }, "corpoTexto": "{\"valor\":" }
]
```

| Campo | Regra |
|---|---|
| `id` | `ROTA-nnn-nome`, com o código do inventário, ou `GERAL-nome` para o que vale para o serviço todo. Letras, números, ponto e hífen. Os que têm `-v-` no meio são da ferramenta |
| `caminho` | O caminho inteiro, com o endereço base. Acento e espaço vão como `%XX` |
| `corpo` | JSON. Os números são enviados como estão escritos |
| `corpoTexto` | Qualquer texto: formulário, XML, JSON quebrado |
| `corpoArquivo` | Corpo binário ou grande, lido de um arquivo dentro de `contrato/`, como `arquivos/contagem.xlsx` |
| `partes` | Upload. A ferramenta monta o multipart e o `Content-Type`. Veja [Upload](#upload) |
| `guarda` | Guarda um valor da resposta para os casos seguintes. Os casos rodam na ordem do arquivo |
| `repetir` | `true`, o padrão, para a chamada que só consulta ou calcula. `false` para a que grava ou apaga dado: ela roda uma vez na gravação e fica fora da comparação com o antigo ao vivo e da rodada de chamadas ao mesmo tempo |
| `${env:NOME}` | Lê uma variável de ambiente, como o token de teste do exemplo acima |
| `${basico:USUARIO:VARIAVEL}` | Monta a credencial do `Basic` com a senha que está na variável: `"Authorization": "Basic ${basico:gestora:SENHA_GESTORA}"` |
| `${base64:CHARSET:texto}` | Monta o base64 de um texto inventado, como um token próprio do serviço: `"X-Token": "${base64:ISO-8859-1:0001JOÃO  20261230}"`. Nunca o texto de um token real |
| `${repetir:N:c}` | Repete o texto `c` N vezes, até 32 MiB. Faz um pedido grande sem pôr arquivo grande no repositório |

### Upload

```json
{ "id": "ROTA-009-ok", "metodo": "POST", "caminho": "/contexto/api/importacao", "repetir": false,
  "partes": [
    { "nome": "descricao", "valor": "contagem de março" },
    { "nome": "arquivo", "arquivo": "arquivos/contagem.csv", "nomeDoArquivo": "contagem.csv", "tipo": "text/csv" }
  ] }
```

- Não escreva o `Content-Type` do pedido: a ferramenta põe, com o separador das partes.
- Arquivo pequeno pode ir no próprio caso, com `valor` e `nomeDoArquivo` no lugar de `arquivo`.
- Pasta `contrato/arquivos/` pede um `.gitattributes` dentro dela, com a linha `* binary`. Sem ele, o git do Windows troca o fim de linha e o pedido muda.
- O arquivo é de teste, feito para isso. Planilha de cliente não entra.
- Se o log de acesso mostra upload grande, ou com muitos campos, grave um caso do tamanho do maior.

### Casos que enganam

- **Uma regra por campo.** Um valor que viola duas regras no mesmo campo recebe uma das duas mensagens, e qual delas muda quando o serviço reinicia. Faça um caso para cada regra.
- **Rota protegida pede quatro casos:** com o papel certo, sem o papel, com senha errada e sem senha. Para a senha errada, use o mesmo usuário com a variável da senha de outro. Se quem confere é o servidor (F33), essas respostas não saem do código do serviço.
- **Leitura depois da escrita.** O `200` de um `POST` não prova que gravou. Ponha em seguida um `GET` que mostra o dado, e outro depois de um erro no meio do caminho, para provar o que foi desfeito. A rodada de chamadas ao mesmo tempo não prova isso: depois das escritas, ela compara o serviço novo com ele mesmo.
- **Dado que o banco muda.** Um número gravado agora e o mesmo número lido depois podem sair com casas diferentes (`2.5` e `2.500`). Leia pelo menos um registro que já estava na massa.

## Ruído

```json
[
  { "caso": "*", "onde": "cabecalho:X-Correlacao",
    "formato": "^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$",
    "motivo": "código aleatório por chamada" },
  { "caso": "ROTA-003-*", "onde": "$.itens[*].atualizadoEm",
    "formato": "^\\d{13}$", "motivo": "hora da consulta, em milissegundos" },
  { "caso": "ROTA-002-*", "onde": "$.numero",
    "formato": "^PED-\\d{4,}$", "motivo": "número da sequência, gerado a cada POST" },
  { "caso": "ROTA-002-*", "onde": "cabecalho:Location",
    "formato": "^\\{base\\}/contexto/api/itens/PED-\\d{4,}$", "motivo": "endereço com o número gerado" },
  { "caso": "ROTA-005-xml", "onde": "texto:<criadoEm>([^<]*)</criadoEm>",
    "formato": "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}-0300$", "motivo": "hora do cadastro, dentro do XML" }
]
```

- `formato` descreve o valor inteiro, com `^` no começo e `$` no fim. Formato que aceita qualquer coisa, como `.*`, é recusado.
- `caso` aceita `*` e uma lista separada por vírgula, como `ROTA-002-ok, ROTA-002-regra-*`. O `conferir` recusa a regra que pega um caso em que o valor ficou igual nas duas chamadas.
- `onde` é um lugar exato: `cabecalho:Nome` ou o caminho do campo, como `$.itens[*].valor`. Em XML, CSV e texto, use `texto:` e uma expressão com um grupo só entre parênteses: o grupo é ignorado, e o resto do corpo continua valendo. Para outros parênteses, use `(?:...)`. Só vale um lugar que mudou entre duas chamadas iguais, ou que o `gravar` marcou como gerado.
- O valor antigo e o novo precisam seguir o mesmo formato, e o tipo do campo não pode mudar. É isso que pega uma data que trocou de desenho.
- Valor de negócio (preço, taxa, situação, quantidade) nunca é ruído.

## O que a comparação olha

| Item | Resultado |
|---|---|
| Status, cabeçalho a mais, a menos ou com outro valor | Reprova |
| Campo a mais, a menos, com outro valor ou outro tipo | Reprova |
| O mesmo número escrito de outro jeito (`1000.00` e `1000.0`) | Reprova |
| Corpo que não é JSON com qualquer byte diferente | Reprova |
| Dado de uma chamada na resposta de outra, com chamadas ao mesmo tempo | Reprova |
| Ordem dos campos, espaços, `utf-8` no lugar de `UTF-8` | Atenção. Reprova com `--estrito` |
| `Date`, `Server`, `X-Powered-By`, `Connection`, `Content-Length`, `Transfer-Encoding` | Atenção |

O endereço do serviço vira `{base}` nas gravações, para o `Location` do antigo ser igual ao do novo. O valor dos cookies não é gravado, só o nome e os atributos.

Ela não olha tempo de resposta, o que foi gravado em banco ou fila, nem o log.
