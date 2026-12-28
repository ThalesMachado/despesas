# Plano do projeto Despesas

## Ponto de partida

O backend usa Kotlin, Spring Boot e Spring Data JPA. A etapa 0 está concluída. Flyway e Hibernate usam PostgreSQL 16 nos testes de integração com Testcontainers. Os [ADRs](adr/README.md) registram as decisões aceitas. V1 a V17 cobrem as 19 tabelas, incluindo objetivos e aportes. A API ainda não foi implementada.

## Objetivo da primeira versão

Planejar cada mês pelo salário que vai pagar as contas, acompanhar o que ainda está livre e decidir quanto da sobra investir em objetivos futuros. O uso inicial é pessoal. Nomes de cartões, datas de corte, categorias, valores e objetivos pertencem ao cadastro de quem usa o sistema. Os exemplos de 2027 servem para testar as regras.

## Fluxo mensal

1. Criar o ciclo atual ou futuro com suas recorrências e informar receitas previstas, contas, parcelas, provisões e orçamento semanal.
2. Conferir o saldo livre e ajustar o plano conforme entram compras ou mudam as previsões.
3. Criar ou escolher um objetivo pelo nome, valor alvo, saldo já acumulado e data alvo opcional. Com prazo, consultar quanto investir por mês e comparar com a sobra disponível.
4. Destinar parte ou toda a sobra a um ou mais objetivos. Mostrar cada aporte como saída na seção **Investimentos** do mês.
5. No ciclo aberto, confirmar o que foi investido e consultar o progresso por objetivo e por mês de origem.
6. Conferir o previsto e o realizado, decidir o destino da sobra e fechar o mês.

## Ordem das migrações

A branch `feat/database-migrations` parte do merge da PR #2. O [plano de implementação por etapas](migracoes.md) detalha os arquivos, as dependências e os testes. A primeira entrega reúne a preparação do ambiente e V1–V2.

| Etapa | Versões | Resultado esperado |
|---|---|---|
| 0 | Preparação | Flyway e PostgreSQL descartável para testes |
| 1 | V1–V2 | Conta, histórico, idempotência e cenários isolados |
| 2 | V3–V6 | Categorias, cartões, ciclos e janelas |
| 3 | V7–V12 | Recorrências, parcelas, provisões, entradas, despesas e transferências |
| 4 | V13–V14 | Objetivos e aportes |
| 5 | V15–V17 | Fechamento auditado, cronograma, transferências e proteção de identidade |

## Critérios de validação

- [ ] Provisionar as três tabelas de conta e o cenário principal atomicamente após V2. Testar conflitos, edição do perfil, troca de senha e padrões de preferências.
- [ ] Verificar a mudança de mês com fusos diferentes e confirmar que as datas financeiras gravadas permanecem iguais.

- [x] Executar a sequência inteira e inicializar novamente sem alterações no PostgreSQL real via Testcontainers.
- [ ] Testar integração de duas contas, dois cenários e a mesma competência `2027-01`. Rejeitar vínculos inválidos no serviço e no banco.
- [ ] Reproduzir os [saldos da planilha](regras-planilha.md) e as diferenças de corte. Gerar o mesmo ciclo duas vezes e conferir que não há lançamentos duplicados.
- [ ] Validar os [aportes](objetivos.md), a simulação parcial, o fechamento, a reabertura auditada e a preservação do valor previsto.
- [ ] Testar a [matriz de rotas](autenticacao.md) antes de expor dados financeiros.
