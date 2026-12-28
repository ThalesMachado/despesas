# 0007 — Simulações com base congelada

2026-12-27 · Aceita

## Contexto

Uma simulação de fevereiro pode depender de parcelas antigas, reservas de janeiro e aportes anteriores.

## Alternativas

Referências dinâmicas ao principal mudariam a projeção sem intervenção. Copiar todo o histórico aumenta o custo e a exposição dos dados.

## Decisão

Copiar um intervalo contínuo do principal em transação com leitura consistente. Guardar origem, intervalo, instante e uma fotografia inicial imutável e versionada. Incluir saldos anteriores por objetivo, termos das metas, regras recorrentes, parâmetros dos cartões e parcelas remanescentes. Copiar os movimentos internos uma vez. Para transferências com uma ponta externa, congelar apenas o efeito líquido por ciclo na fotografia.

## Consequências

Recriar parcelamentos parciais com índice original e primeira competência original. Copiar previsões com novos identificadores. Valores já realizados entram pelo valor efetivo como projeções. Aportes ativos viram planejados. Não somar o saldo real atual à fotografia. Comparar a fotografia com a simulação editada. Não sincronizar nem promover alterações para o principal.

## Aplicação no [ADR 0013](0013-integridade-orcamento.md)

V16 valida a interseção do cronograma com o período simulado. V17 preserva os parâmetros da cópia e exige origem principal.
