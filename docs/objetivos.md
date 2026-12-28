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

## Regras para a primeira versão

- **Planejar.** Selecionar o mês e o objetivo. Informar um valor ou escolher usar todo o saldo livre positivo. Guardar o valor escolhido naquele momento. Permitir dividir a sobra entre objetivos e prever aportes em meses futuros.
- **Editar.** Usar PATCH no aporte planejado com a versão atual. Alterar valor ou previsão em comando separado, recalculando a sobra. Para trocar o objetivo, cancelar a reserva e criar outra.
- **Confirmar.** Exigir ciclo ABERTO no cenário principal. Reservar reduz o disponível do mês. Confirmar soma ao objetivo sem descontar novamente do mês. Uma segunda confirmação do mesmo aporte não muda os saldos. A confirmação registra uma movimentação feita pela pessoa, sem executar transferência bancária.
- **Rever.** Cancelar um aporte planejado devolve o valor ao mês e retira a previsão do objetivo. Se uma nova conta tornar o mês negativo, mostrar o déficit e permitir rever o plano. Não reduzir investimentos confirmados automaticamente.
- **Separar destinos.** Uma transferência para o próximo mês financia outro orçamento. Uma provisão cobre uma despesa esperada. Um aporte acumula dinheiro em um objetivo. Ao calcular a sobra, descontar cada destinação uma única vez.
- **Simular.** Alterar o plano em uma simulação afeta apenas sua projeção. Não somar a simulação ao cenário principal.

## Cálculos por objetivo

- Saldo atual = saldo inicial + aportes confirmados no cenário principal.
- Saldo projetado até o mês = saldo inicial + aportes ativos do cenário consultado até aquela competência. Contar planejados e confirmados uma vez cada. Em simulações, substituir o saldo inicial pela abertura congelada do objetivo, que já inclui o histórico anterior. Somar somente os aportes ativos simulados. Ver [ADR 0007](adr/0007-simulacoes.md).
- Falta investir = maior valor entre zero e a diferença entre alvo e saldo atual.
- Progresso = saldo atual dividido pelo alvo, em percentual.

## Quanto investir por mês

A **data alvo** é opcional e pode ser alterada ou removida. Sem prazo, mostrar saldo, progresso e valor faltante, sem sugerir uma parcela mensal.

**Exemplo.** Em 10 de março, a viagem de R$ 5.000 já tem R$ 2.150 confirmados. Para atingir a meta até 15 de agosto, faltam R$ 2.850 em seis meses, de março a agosto. A referência é **R$ 475 por mês**. Se já houver R$ 600 planejados para abril, faltará programar R$ 2.250, ou **R$ 375 adicionais por mês**. Nesse plano, abril terá R$ 975 no total. O último aporte precisa ocorrer até 15 de agosto.

### Cálculo no cenário principal

1. Usar a data da consulta no fuso da conta e contar os meses de calendário, incluindo o atual e o do prazo. Meses = 12 × (ano alvo − ano atual) + mês alvo − mês atual + 1. O cálculo pressupõe que ainda seja possível aportar hoje, mesmo se já houve outro aporte no mês.
2. Dividir o valor que falta investir pelos meses restantes para obter a referência mensal. Não presumir rendimentos.
3. Para mostrar quanto ainda falta **programar**, descontar do valor faltante apenas aportes PLANEJADOS com data prevista entre hoje e a data alvo, inclusive. Sem data prevista, considerar o último dia do mês de competência. Sinalizar planos vencidos ou sem data que fiquem fora da janela para revisão. Confirmados já compõem o saldo atual e cancelados não entram.
4. Dividir o restante, com piso zero, pelo mesmo número de meses. Arredondar para cima em centavos e limitar cada parcela ao valor ainda necessário. Para R$ 100 em três meses, sugerir R$ 33,34, R$ 33,34 e R$ 33,32.
5. Comparar o adicional com o saldo livre de cada ciclo, que já desconta os planos existentes. Mostrar eventuais déficits. A sugestão não cria lançamentos nem reserva dinheiro automaticamente.

Recalcular ao mudar o mês, o prazo, a meta, o saldo ou os aportes. Se a pessoa já atingiu a meta, indicar conclusão e R$ 0 a investir. Se o prazo passou e ainda falta dinheiro, mostrar o valor pendente e o prazo vencido, sem dividir. Se vence hoje, todo o restante é necessário hoje.

## Casos para validar

1. Com R$ 800 livres e R$ 600 reservados para viagem, limitar um segundo aporte a R$ 200. Se o saldo for zero ou negativo, impedir nova reserva.
2. Se o aporte de janeiro for cancelado antes da confirmação, o mês volta a R$ 800 livres e a viagem continua com R$ 1.200.
3. Sem aportes, o saldo mensal precisa coincidir com a planilha.
4. Se o alvo for alcançado, mostrar o saldo completo e zero a investir.
5. No exemplo de março, confirmar os R$ 600 planejados reduz o valor faltante para R$ 2.250 e mantém o adicional em R$ 375 mensais. Cancelar em vez de confirmar eleva o adicional a R$ 475.
6. Um aporte previsto para 16 de agosto não cobre a meta de 15 de agosto. Um previsto para o dia 15 cobre.
7. De dezembro a janeiro há duas oportunidades de aporte. Remover o prazo oculta a sugestão e preserva o histórico.

Ainda precisamos definir como registrar resgates, rendimentos e correções de aportes já confirmados.
