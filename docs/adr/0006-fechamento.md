# 0006 — Fechamento e histórico mensal

2026-12-27 · Aceita

## Contexto

É preciso planejar meses futuros sem alterar o mês encerrado.

## Alternativas

Fechar automaticamente pelo calendário pode impedir conciliações tardias. Exclusão física perde o histórico.

## Decisão

Começar em PLANEJADO, permitir abertura explícita para ABERTO e fechamento para FECHADO. Realizar lançamentos e confirmar aportes apenas em ABERTO no principal. Exigir resolução de aportes planejados antes de fechar o principal. Registrar autor, data e motivo de cada transição. Reabrir explicitamente com motivo antes de corrigir um mês fechado.

## Consequências

O fechamento preserva previsões ainda pendentes, identificadas como tal. Destinar a sobra a aporte, transferência ou mantê-la sem destino antes do fechamento. Nenhum repasse automático. Bloquear qualquer alteração que afete ciclo fechado, inclusive via transferência, recorrência ou parcela.

## Aplicação no [ADR 0013](0013-integridade-orcamento.md)

Desde V15, inserir evento_ciclo é o único comando de transição. A trigger verifica o estado anterior, protege o fechamento e atualiza a versão. O serviço verifica a versão esperada antes de inserir o evento.
