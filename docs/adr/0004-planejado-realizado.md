# 0004 — Previsão e realização financeira

2026-12-27 · Aceita

## Contexto

Uma conta pode chegar com valor diferente da previsão. Substituir o orçamento apaga a diferença.

## Alternativas

Um único valor perde a previsão. Uma tabela de liquidações parciais adicionaria complexidade ao primeiro fluxo.

## Decisão

Entradas e despesas têm valor_previsto, valor_realizado, data_vencimento, data_realizacao e estado. PREVISTO usa a previsão. REALIZADO usa o valor efetivo e exige a data. CANCELADO não entra nos totais. Manter a previsão após realizar. Para gasto imprevisto, admitir previsão nula somente com realização.

## Consequências

O orçamento soma um valor efetivo por item. O relatório realizado considera só REALIZADO. Cancelar apenas previsões. Pagamentos parciais ficam fora da primeira versão. Testar uma conta prevista em R$ 250 e paga por R$ 310. O orçamento considera R$ 310 e a diferença é R$ 60.

## Aplicação no [ADR 0013](0013-integridade-orcamento.md)

O contrato de criação rejeita valores financeiros explicitamente nulos. V15 só aceita realização no principal aberto.
