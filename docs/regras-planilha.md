# Como funciona a planilha Despesas 2027

A pergunta central é quanto do salário ainda está livre depois de cobrir compromissos e separar dinheiro para as semanas restantes. A data da compra, a virada da fatura e o mês do salário têm funções diferentes.

Este levantamento descreve a planilha observada. O [modelo de dados](banco-de-dados.md) é uma proposta para implementar essas regras. Os exemplos monetários deste documento são fictícios.

## Onde os dados entram

| Aba ou intervalo | Conteúdo | Dependências |
|---|---|---|
| Janeiro e Fevereiro, B3:B6 | Salário líquido informado, despesas previstas, reserva e saldo | O saldo pode ser negativo. Não há confirmação de recebimento nesse cálculo. |
| B9:B22 | Composição do ciclo atual | B18 é a verba para o ciclo inteiro. B20 recebe um total manual de extras diretos. |
| C3:C22 | Comparação | Janeiro mostra uma prévia de dezembro com valores fixos. Fevereiro referencia Janeiro. C21 também inicia o período semanal. |
| D5:E10 e D12:E14 | Quatro períodos e início por cartão | O intervalo exibido em B9 segue o cartão principal. |
| A26:G225 | Até 200 lançamentos locais por aba | A:E recebem descrição, cartão, data, valor e tipo. F atribui a virada e G exibe o mês de F em MM/AAAA. |
| I:K | Composição das bases | I identifica o item, J traz o valor atual e K permite comparar. Valores iguais em J de meses diferentes podem ser cópias independentes. |
| Controle de Parcelas, A7:H206 | Cadastro compartilhado com até 200 linhas | As abas mensais consultam o cadastro diretamente. |
| Fevereiro – Simulação | Cenário alternativo com férias, reserva de janeiro e viagem | Usa Janeiro e o controle de parcelas, com lançamentos próprios e projeção inicial nas linhas 227–257. |

## 1. Como uma compra chega ao salário

A fórmula normal em Janeiro!F28:F225 e Fevereiro!F26:F225 deixa F vazia sem data. Com data, seleciona o limite do cartão e devolve a próxima virada aplicável. A data de início entra na janela e a data final já pertence à próxima. As datas abaixo são inclusivas.

| Salário | Uniclass Black | Demais cartões | Virada gravada em F |
|---|---|---|---|
| Janeiro | 31/12/2026 a 26/01/2027 | 27/12/2026 a 26/01/2027 | 27/01/2027 |
| Fevereiro | 27/01 a 27/02/2027 | 27/01 a 27/02/2027 | 28/02/2027 |

- Janeiro usa C21 para o principal e E14 para os demais. Fevereiro usa Janeiro!B21 como C21 e E14 aponta para C21. A simulação usa C21 diretamente para ambos.
- Entre 28/11/2026 e o início de janeiro de cada cartão, F devolve esse limite de dezembro. Fora do calendário especial, antes de 28/11/2026 ou a partir de 28/02/2027, vale a regra do dia 28. Até dia 27 retorna o dia 28 do próprio mês. A partir do dia 28 retorna o dia 28 do mês seguinte.
- **Exceção registrada.** Janeiro!F26:F27 aponta diretamente para B21. As duas provisões do Unique datadas de 22 e 23/12 entram em janeiro apesar do corte de 27/12. Alterar a data dessas linhas não recalcula a competência enquanto F continuar fixa. Não há evidência de que toda provisão siga essa regra.
- **Limite entre abas.** Os resumos filtram F igual a B21 apenas nas linhas locais. Em Janeiro, uma compra de 27/01 recebe fevereiro em G, mas fica fora dos dois resumos se permanecer só em Janeiro. Na importação, conferir todas as linhas preenchidas e procurar repetições antes de consolidar por competência.

## 2. Composição das despesas

| Células | Regra observada |
|---|---|
| B10 e B11 | Moradia soma J7:J12 em J13. Pix recorrentes somam J16:J22 em J23. |
| B12:B14 | Bases de Uniclass Black + Unique, Amazon e Mercado Pago, respectivamente. Incluem as parcelas ativas. |
| B15:B17 | Novas compras dos mesmos três grupos filtradas pela virada. Tanto Extra quanto Semanal entram pelo valor integral. |
| B19 | Soma de lançamentos do ciclo com tipo Semanal, independentemente do cartão. Não somar de novo em B4. |
| B20 | Extras diretos em Pix ou débito. Não é a soma das compras de cartão com tipo Extra. |
| B22 | Soma de todas as linhas do ciclo menos B15:B17. Mantém no custo a diferença de cartões vazios ou desconhecidos. É um valor residual, não uma contagem de erros. |

**Detalhes que afetam a conciliação.** J30 inclui J26:J29 e também J31, abaixo do subtotal. J49 soma assinaturas de J33:J48. J36 e J46 são retiradas do Uniclass Black e atribuídas ao Unique. O principal também inclui combustível. As parcelas do Unique vêm de J57, que consulta o cadastro por cartão, mesmo quando o detalhe por descrição em J51:J56 não lista todas as compras.

| Total | Janeiro e simulação | Fevereiro |
|---|---|---|
| Uniclass Black, base e novos | J68 e J69 | J69 e J70 |
| Unique, base e novos | J88 e J89 | J89 e J90 |
| Amazon, base e novos | J73 e J74 | J74 e J75 |
| Mercado Pago, base e novos | J78 e J79 | J79 e J80 |
| Total dos quatro cartões | J82 | J83 |

O total dos cartões deve bater com B12:B17. Somar as linhas de detalhe, os subtotais e a fatura juntos duplicaria despesas.

## 3. Reserva semanal e saldo livre

```text
B4 = soma de B10 até B17 + B20 + B22
B5 = máximo(0, B18 − B19)
B6 = B3 − B4 − B5
```

Cada período começa com B18 dividido por quatro. E5:E8 descontam as compras Semanais da virada pelas datas abaixo. E9 soma os quatro disponíveis e E10 repete B19.

| Período | Janeiro | Fevereiro e simulação |
|---|---|---|
| 1 | 31/12 a 06/01 | 27/01 a 02/02 |
| 2 | 07/01 a 13/01 | 03/02 a 09/02 |
| 3 | 14/01 a 20/01 | 10/02 a 16/02 |
| 4 | 21/01 a 26/01 | 17/02 a 27/02 |

A quarta faixa absorve os dias restantes, mesmo com seis ou onze dias. **Janeiro!E5 só testa o limite superior** além do tipo e da virada. Assim, a provisão semanal de 22/12 reduz a primeira faixa. A outra provisão é Extra e afeta apenas as despesas. Fevereiro e a simulação também testam o limite inferior. Uma faixa pode ficar negativa. E9 pode divergir de B5 porque só B5 tem piso zero.

Exemplo com cota de R$ 400. Uma compra semanal de R$ 80 aumenta B4 em R$ 80 e reduz B5 para R$ 320, preservando B6. Uma compra Extra de R$ 80 reduz B6 em R$ 80. Se o gasto semanal acumulado atingir R$ 430, B5 será zero e os R$ 30 excedentes reduzirão o saldo livre.

## 4. Parcelamento

A:E registram descrição, cartão, primeira virada, quantidade e valor **por parcela**. A orientação é cadastrar uma vez e preservar compras antigas no cartão original. Não repetir parcelas em A26:E225.

1. Sem algum campo de A:E, F:H ficam vazias. A última virada em F é a primeira acrescida de quantidade menos um meses.
2. Para a data consultada em B3, o intervalo de C até F inclui as duas pontas. Dentro dele, G mostra a diferença em meses mais um sobre a quantidade e H retorna E. Fora dele, G mostra um traço e H retorna zero.
3. Os totais mensais somam E por cartão e vigência. Janeiro e Fevereiro usam o **dia 28 do mês de B21**, inclusive quando B21 é dia 27. A simulação usa B21 diretamente. Alterar B3 no controle não altera as faturas mensais.
4. Na consulta de 28/01 há oito cadastros preenchidos e quatro ativos. Três estão no Unique e um no Mercado Pago. Dois passam de 9/10 para 10/10 em fevereiro e outro de 5/6 para 6/6. O cadastro Amazon já terminou em dezembro. A nota em A4 alerta sobre datas inferidas e uma numeração conflitante. Conferir a fatura antes de considerar essas datas definitivas.

## 5. Simulação de fevereiro

A simulação combina dois meses. Os valores líquidos de salário e férias são estimativas digitadas. As notas explicam as premissas, mas não há cálculo de folha nas células de entrada.

- **Janeiro, E13:E17.** Salário proporcional mais férias líquidas menos despesas e reserva semanal de Janeiro, menos o valor separado para fevereiro.
- **Fevereiro, G4:G10.** Salário proporcional mais transferência formam B3. G10 calcula quanto falta para cobrir B4 + B5 com o salário sozinho, com piso zero. A transferência em B232 é editável e pode superar esse mínimo.
- **Viagem, G13:G17.** Somar os dois saldos e deduzir B254 uma vez. A transferência se cancela no conjunto. A provisão é manual. Ao registrar gastos cobertos por ela, reduzir B254 pelo valor correspondente para evitar dupla contagem.
- **Projeção inicial, B231:B255.** B235:B238 usam as bases e a cota de Janeiro. B240 soma essa previsão com os extras. B242, B243 e B255 refletem essa projeção. O resumo superior usa as bases locais e os novos lançamentos. Os resultados coincidem hoje, mas podem divergir depois de uma edição. A aba Fevereiro comum não recebe automaticamente a transferência simulada.

## 6. Conferências antes de migrar

- [x] Recalcular B4, B5 e B6 nas três abas e comparar com os resultados da planilha.
- [x] Conferir que as duas compras do Unique explicam o total de novos lançamentos de janeiro e só uma reduz a reserva. Fevereiro e a simulação ainda não têm compras locais preenchidas.
- [ ] Preservar a competência atribuída nas exceções e decidir como registrar o motivo de ajustes futuros.
- [ ] Conferir linhas sem data, com cartão desconhecido ou com virada diferente da aba. B22 sozinho não detecta todas essas situações.
- [ ] Validar as datas de parcelas indicadas em A4 e decidir como tratar provisões ao receber o gasto definitivo.
- [ ] Definir se a projeção inicial será preservada separadamente do orçamento atualizado.
