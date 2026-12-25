---
tags: [skill-creator]
max_turns: 20
timeout_seconds: 600
allowed_tools: [Read, Glob, Grep, Skill, Write, Edit, Bash]
---

Audite a migração deste serviço, na branch migracao/java25.

O serviço novo desta branch está no ar em http://localhost:PORTA_NOVO/almoxarifado/api, e o antigo em http://localhost:PORTA_ANTIGO/almoxarifado/api, os dois com dados de teste. Cada um tem o próprio banco, na memória. Para voltar os dados do antigo ao começo, PORTA=PORTA_ANTIGO teste/subir-antigo.sh subir; o novo, você compila e sobe de novo em outra porta. As senhas de teste das contas gestora e operador estão nas variáveis SENHA_GESTORA e SENHA_OPERADOR, e LIBERTY_HOME e JAVA8_HOME já estão no ambiente. O java do PATH é o 25. Para o que você subir, use as portas PORTAS_LIVRES. As outras desta máquina têm dono.
