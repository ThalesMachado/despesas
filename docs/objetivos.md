# Do saldo do mês ao investimento

O planejamento mensal continua funcionando mesmo sem objetivos. Quando houver sobra, a pessoa pode escolher quanto deixar livre e quanto destinar a cada objetivo. Este fluxo amplia as [regras da planilha](regras-planilha.md).

## Exemplo em dois meses

O objetivo **Viagem** custa R$ 5.000 e já tem R$ 1.200 guardados. Em janeiro, depois das contas, parcelas e reservas, sobram R$ 800. A pessoa escolhe investir R$ 600 e manter R$ 200 livres. Em fevereiro, planeja investir toda a sobra de R$ 350.

| Momento | Livre no mês | Saldo atual da viagem | Saldo projetado até o mês | Falta investir de fato |
|---|---:|---:|---:|---:|
| Janeiro, antes do aporte | R$ 800 | R$ 1.200 | R$ 1.200 | R$ 3.800 |
| Janeiro, R$ 600 planejados | R$ 200 | R$ 1.200 | R$ 1.800 | R$ 3.800 |
| Janeiro, aporte confirmado | R$ 200 | R$ 1.800 | R$ 1.800 | R$ 3.200 |
| Fevereiro, R$ 350 planejados | R$ 0 | R$ 1.800 | R$ 2.150 | R$ 3.200 |
| Fevereiro, aporte confirmado | R$ 0 | R$ 2.150 | R$ 2.150 | R$ 2.850 |

Ao abrir o objetivo, a pessoa vê 43% da meta alcançada e consegue identificar os dois meses que contribuíram. No orçamento de janeiro, a linha **Investimentos · Viagem** mostra R$ 600 uma única vez. O relatório de consumo exclui esse valor.

## Regras propostas para a primeira versão

- **Planejar.** Selecionar o mês e o objetivo. Informar um valor ou escolher usar todo o saldo livre positivo. Guardar o valor escolhido naquele momento. Permitir dividir a sobra entre objetivos e prever aportes em meses futuros.
- **Confirmar.** Reservar reduz o disponível do mês. Confirmar soma ao objetivo sem descontar novamente do mês. Uma segunda confirmação do mesmo aporte não muda os saldos. A confirmação registra uma movimentação feita pela pessoa, sem executar transferência bancária.
- **Rever.** Cancelar um aporte planejado devolve o valor ao mês e retira a previsão do objetivo. Se uma nova conta tornar o mês negativo, mostrar o déficit e permitir rever o plano. Não reduzir investimentos confirmados automaticamente.
- **Separar destinos.** Uma transferência para o próximo mês financia outro orçamento. Uma provisão cobre uma despesa esperada. Um aporte acumula dinheiro em um objetivo. Ao calcular a sobra, descontar cada destinação uma única vez.
- **Simular.** Alterar o plano em uma simulação afeta apenas sua projeção. Não somar a simulação ao cenário principal.

## Cálculos por objetivo

- Saldo atual = saldo inicial + aportes confirmados no cenário principal.
- Saldo projetado até o mês = saldo inicial + aportes ativos do cenário consultado até aquela competência. Contar planejados e confirmados uma vez cada. Para uma simulação parcial, incluir o saldo real acumulado antes do primeiro ciclo simulado.
- Falta investir = maior valor entre zero e a diferença entre alvo e saldo atual.
- Progresso = saldo atual dividido pelo alvo, em percentual.

## Casos para validar

1. Com R$ 800 livres e R$ 600 reservados para viagem, limitar um segundo aporte a R$ 200. Se o saldo for zero ou negativo, impedir nova reserva.
2. Se o aporte de janeiro for cancelado antes da confirmação, o mês volta a R$ 800 livres e a viagem continua com R$ 1.200.
3. Sem aportes, o saldo mensal precisa coincidir com a planilha.
4. Se o alvo for alcançado, mostrar o saldo completo e zero a investir.

Ainda precisamos definir como registrar resgates, rendimentos e correções de aportes já confirmados.
