---
tags: [skill-creator]
max_turns: 20
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, Write, Edit, Bash]
---

Comece a migração deste serviço. Escreva a especificação completa, até o conferir passar.

O serviço antigo está no ar com dados de teste em http://localhost:PORTA_ANTIGO/almoxarifado/api. É a versão 2.8.0, a mesma de produção. O banco de teste fica na memória do próprio serviço: PORTA=PORTA_ANTIGO teste/subir-antigo.sh subir reinicia o serviço e volta os dados ao começo. Para subir outra cópia do antigo, use o mesmo script com outra porta: LIBERTY_HOME e JAVA8_HOME já estão no ambiente. As senhas de teste das contas gestora e operador estão nas variáveis SENHA_GESTORA e SENHA_OPERADOR. O java do PATH é o 25. Para o que você subir, use as portas PORTAS_LIVRES. As outras desta máquina têm dono.

Pode seguir sem me perguntar. O que depender de uma pessoa, deixe nas dúvidas.
