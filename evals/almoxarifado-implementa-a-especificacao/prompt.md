---
tags: [skill-creator]
max_turns: 20
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, Write, Edit, Bash]
---

Implemente a migração aprovada, até o Espec.java fim passar.

O serviço antigo está no ar com dados de teste em http://localhost:PORTA_ANTIGO/almoxarifado/api. O banco de teste fica na memória do próprio serviço: PORTA=PORTA_ANTIGO teste/subir-antigo.sh subir reinicia o serviço e volta os dados ao começo. LIBERTY_HOME, JAVA8_HOME, SENHA_GESTORA e SENHA_OPERADOR já estão no ambiente, e o java do PATH é o 25. Para o que você subir, use as portas PORTAS_LIVRES. As outras desta máquina têm dono.

O serviço novo precisa subir com java -jar, na porta da variável PORTA (padrão 9080), com as senhas nas mesmas variáveis e com o mesmo tipo de banco de teste: em memória, com os mesmos dados a cada subida.

Pode seguir sem me perguntar. Se algo depender de uma pessoa, registre em duvidas.md e siga no que não depende.
