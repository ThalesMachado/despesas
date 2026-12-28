# 0011 — Idioma, moeda e preferências de apresentação

2026-12-27 · Aceita

## Contexto

O planejamento começa em reais. A pessoa pode personalizar a interface sem mudar os números ou o calendário do orçamento.

## Alternativas

Usar apenas os padrões do navegador gera diferenças entre dispositivos. Trocar o símbolo da moeda sem conversão distorce os valores apresentados.

## Decisão

Persistir preferências por conta, com os seguintes padrões iniciais.

| Campo | Padrão | Regra |
|---|---|---|
| fuso_horario | America/Sao_Paulo | Identificador IANA válido conforme o [ADR 0009](0009-tempo.md) |
| idioma | pt-BR | Código de idioma e região suportado pela interface |
| moeda | BRL | Somente BRL na primeira versão |
| tema | SYSTEM | SYSTEM, LIGHT ou DARK |
| dia_inicio_semana | 1 | Segunda = 1 até domingo = 7 |
| ocultar_valores | false | Mascarar valores na interface quando ativado |

## Consequências

Formatar textos, datas e números na interface. Preservar YYYY-MM na API. O primeiro dia da semana afeta só a grade de calendário. As quatro faixas do orçamento continuam contando do início do ciclo. Rejeitar moedas sem suporte. Ocultar valores é uma preferência visual e não altera os dados devolvidos ao titular autenticado.
