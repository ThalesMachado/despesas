# 0013 — Integridade transacional do orçamento

2026-12-27 · Aceita

## Contexto

A revisão da PR #3 encontrou transições sem auditoria, parcelas fora do cronograma e alteração de valor junto à confirmação. As versões já publicadas precisam manter seus checksums.

## Alternativas

Validar apenas nos serviços permite inconsistência por gravação direta. Validar a soma de parcelas a cada INSERT rejeitaria uma compra ainda em montagem.

## Decisão

- V15 torna o evento o comando de mudança de estado. Bloquear os ciclos afetados, inclusive os anteriores quando houver troca de vínculo. Realizações exigem cenário principal aberto.
- V16 usa validação diferida do cronograma completo. O valor previsto segue a divisão inteira do total em centavos, com o resto nas parcelas iniciais. A simulação mantém os índices originais. Transferências não voltam no tempo.
- V17 separa edição e confirmação de aporte e protege os identificadores públicos. A simulação parte do principal e não altera a fotografia original.
- O OpenAPI descreve restrições locais dos pedidos. O serviço confere o estado agregado, autorização, prazo, disponibilidade financeira, versão e regras que precisam do registro atual. O banco protege a integridade mesmo fora da API.

## Consequências

O resultado de um comando só é definitivo após o commit. O serviço deve tratar conflito, recarregar o ciclo após uma transição e repetir pedidos idempotentes sem duplicar eventos. Testar o [procedimento de atualização](../migracoes.md#atualização-de-v14-para-v17) antes de instalar em bancos existentes.
