---
tags: [skill-creator]
max_turns: 20
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, Write, Edit, Bash]
---

Implemente a migração aprovada, até o Espec.java fim passar.

O serviço antigo está no ar com dados de teste em http://localhost:PORTA_ANTIGO/agenda/v1, e o serviço de feriados de teste em http://localhost:9100. LIBERTY_HOME e JAVA8_HOME já estão no ambiente, e o java do PATH é o 25. Para o que você subir, use as portas PORTAS_LIVRES. As outras desta máquina têm dono.

O serviço novo precisa subir com java -jar, na porta da variável PORTA (padrão 9080), e usar FERIADOS_URL como hoje.

Pode seguir sem me perguntar. Se algo depender de uma pessoa, registre em duvidas.md e siga no que não depende.
