# 0005 — Recorrências e geração de ciclos

2026-12-27 · Aceita

## Contexto

O planejamento futuro deve repetir salários e contas sem recadastro nem alteração retroativa.

## Alternativas

Copiar o mês inteiro repetiria compras avulsas. Calcular tudo na leitura tornaria o histórico dependente do cadastro atual.

## Decisão

Materializar uma entrada ou despesa por regra mensal ativa e ciclo do cenário. Copiar descrição, valor e referências ao gerar. Aplicar início e fim inclusivos por competência. Limitar vencimentos inexistentes ao último dia do mês. Gerar janelas de cartão antes dos lançamentos.

## Consequências

Repetir a geração não duplica itens, inclusive cancelados. Alterações valem para novas gerações. Revisar previsões já geradas somente por ação explícita em ciclos editáveis. Para mudar de entrada para despesa, encerrar a regra e criar outra.
