# Plano do projeto Despesas

## Ponto de partida

O backend usa Kotlin, Spring Boot e Spring Data JPA. A conexão com PostgreSQL está configurada e há um teste de inicialização com H2. Os [doze ADRs](adr/README.md) registram as decisões aceitas. A implementação das migrations e da API ainda não começou.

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

Após a revisão da PR de documentação, iniciar a implementação em `feat/database-migrations`. Seguir o [ADR 0003](adr/0003-migracoes.md) e o [modelo de dados](banco-de-dados.md). Criar índices e restrições junto às tabelas correspondentes.

| Versão | Conteúdo |
|---|---|
| V1 | Usuário, credencial, preferências, histórico de login e registro técnico de idempotência |
| V2 | Cenários, origem de simulação e unicidade do principal por conta |
| V3 | Categorias |
| V4 | Cartões e padrão de virada |
| V5 | Ciclos e eventos de transição |
| V6 | Janelas de cartão |
| V7 | Recorrências |
| V8 | Parcelamentos |
| V9 | Provisões |
| V10 | Entradas |
| V11 | Despesas |
| V12 | Transferências |
| V13 | Objetivos |
| V14 | Aportes |

## Critérios de validação

- [ ] Provisionar as três tabelas de conta e o cenário principal atomicamente após V2. Testar conflitos, edição do perfil, troca de senha e padrões de preferências.
- [ ] Verificar a mudança de mês com fusos diferentes e confirmar que as datas financeiras gravadas permanecem iguais.

- [ ] Executar a sequência inteira e inicializar novamente sem alterações no PostgreSQL real via Testcontainers.
- [ ] Testar integração de duas contas, dois cenários e a mesma competência `2027-01`. Rejeitar vínculos inválidos no serviço e no banco.
- [ ] Reproduzir os [saldos da planilha](regras-planilha.md) e as diferenças de corte. Gerar o mesmo ciclo duas vezes e conferir que não há lançamentos duplicados.
- [ ] Validar os [aportes](objetivos.md), a simulação parcial, o fechamento, a reabertura auditada e a preservação do valor previsto.
- [ ] Testar a [matriz de rotas](autenticacao.md) antes de expor dados financeiros.
