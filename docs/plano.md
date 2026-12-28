# Plano do projeto Despesas

## Ponto de partida

O backend usa Kotlin, Spring Boot e Spring Data JPA. A conexão com PostgreSQL está configurada e há um teste de inicialização com H2. Ainda não há endpoints de despesas.

## Objetivo da primeira versão

Planejar cada mês pelo salário que vai pagar as contas, acompanhar o que ainda está livre e decidir quanto da sobra investir em objetivos futuros. O uso inicial é pessoal. Nomes de cartões, datas de corte, categorias, valores e objetivos pertencem ao cadastro de quem usa o sistema. Os exemplos de 2027 servem para testar as regras.

## Fluxo mensal

1. Abrir o ciclo atual ou futuro e informar receitas previstas, contas, parcelas, provisões e orçamento semanal.
2. Conferir o saldo livre e ajustar o plano conforme entram compras ou mudam as previsões.
3. Criar ou escolher um objetivo pelo nome, valor alvo, saldo já acumulado e data alvo opcional. Com prazo, consultar quanto investir por mês e comparar com a sobra disponível.
4. Destinar parte ou toda a sobra a um ou mais objetivos. Mostrar cada aporte como saída na seção **Investimentos** do mês.
5. Confirmar o que foi investido e consultar o progresso por objetivo e por mês de origem.

## Próximos passos

- [ ] Validar os [identificadores públicos e slugs mensais](adr/0002-identificadores-publicos.md) com dois titulares e dois cenários.

- [ ] Revisar o [ADR 0001](adr/0001-autenticacao-jwt.md) e testar a [matriz de rotas](autenticacao.md) com duas contas antes de expor dados financeiros.

- [ ] Validar o [exemplo de planejamento e aportes](objetivos.md) e as regras de confirmação.
- [ ] Reproduzir os saldos da planilha em meses sem aportes.
- [ ] Testar o fluxo completo em dois meses, incluindo simulações e cancelamentos.
- [ ] Preparar as migrações e implementar o planejamento mensal antes dos relatórios.

## Acompanhamento

Atualize a lista conforme o escopo evoluir. Quando uma decisão de arquitetura afetar o plano, inclua no item correspondente um link para o [registro da decisão](adr/README.md).

## Banco de dados

- [Modelo proposto a partir da planilha de 2027](banco-de-dados.md)
- [ ] Resolver as questões do modelo e validar os cálculos antes das migrações.

- [Regras observadas na planilha e conferências para a migração](regras-planilha.md)
