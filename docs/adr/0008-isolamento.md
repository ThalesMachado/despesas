# 0008 — Integridade e isolamento por titular

2026-12-27 · Aceita

## Contexto

Uma referência válida pode apontar para dados de outra conta ou cenário.

## Alternativas

Validar apenas no serviço deixa gravações diretas sem proteção. Usar somente UUIDs não garante autorização.

## Decisão

Resolver o titular a partir do JWT e filtrar toda operação. Reforçar no banco com chaves compostas de titular e cenário conforme o [modelo](../banco-de-dados.md). Criar usuário, credencial, preferências e cenário principal na mesma transação. O índice parcial impede um segundo principal. Bloquear remoção ou troca do principal.

## Consequências

Aceitar a redundância controlada de chaves internas para impedir referências cruzadas. Testar duas contas e dois cenários por conta, incluindo gravação direta inválida no PostgreSQL e acesso HTTP retornando 404.

## Aplicação no [ADR 0013](0013-integridade-orcamento.md)

O bloqueio de ciclos no banco complementa a validação do titular. Usar controle otimista na camada de persistência e recarregar o ciclo após evento.
