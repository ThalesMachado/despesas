# Modelo de dados de despesas

**Proposta para PostgreSQL, em revisão.** O objetivo é responder quanto sobra de cada salário depois das despesas e das reservas. A unidade de análise é o ciclo do salário. Uma compra de janeiro pode comprometer o salário de fevereiro.

## Da planilha para o banco

Referência usada em «Despesas 2027». Os endereços abaixo permitem conferir o modelo sem copiar dados financeiros pessoais para o repositório.

| Origem | Destino | O que deve ser calculado |
|---|---|---|
| Janeiro e Fevereiro, B3:B22 | ciclo, entrada e despesa | Saldo, comparação com o ciclo anterior e totais por grupo |
| D4:E10 e B18:B19 | ciclo.cota_total e despesa.semanal | Quatro períodos e reserva restante |
| D12:E14, B21:C21 e A26:G225 | janela_cartao e despesa | Virada e salário da compra |
| I5:K, detalhamento das bases | categoria e despesas de origem BASE | Subtotais de moradia, Pix recorrentes e cartões |
| Controle de Parcelas, A7:H206 | parcelamento e despesas de origem PARCELA | Número da parcela ativa, última competência e total por cartão |
| Fevereiro – Simulação | cenario, entrada, transferencia e provisao | Efeito de férias, reserva anterior e gastos de viagem |

## Relações propostas

Cada cenário contém seus próprios ciclos e movimentos. Cartões e categorias são cadastros compartilhados. Uma linha de despesa representa um único valor que compromete um ciclo, inclusive quando é uma parcela.

```mermaid
erDiagram
    CENARIO ||--o{ CICLO : organiza
    CICLO ||--o{ ENTRADA : recebe
    CICLO ||--o{ TRANSFERENCIA : origem
    CICLO ||--o{ TRANSFERENCIA : destino
    CICLO ||--o{ JANELA_CARTAO : inclui
    CARTAO ||--o{ JANELA_CARTAO : delimita
    CICLO ||--o{ DESPESA : contabiliza
    CATEGORIA ||--o{ DESPESA : classifica
    CARTAO o|--o{ DESPESA : cobra
    CARTAO ||--o{ PARCELAMENTO : financia
    CICLO ||--o{ PARCELAMENTO : inicia
    PARCELAMENTO o|--|{ DESPESA : gera
    CICLO ||--o{ PROVISAO : reserva
    PROVISAO o|--o{ DESPESA : cobre

    CENARIO {
        bigint id PK
        text nome UK
        text tipo
    }
    CICLO {
        bigint id PK
        bigint cenario_id FK
        date competencia
        date inicio
        date virada
        numeric cota_total
    }
    ENTRADA {
        bigint id PK
        bigint ciclo_id FK
        text descricao
        numeric valor
    }
    TRANSFERENCIA {
        bigint id PK
        bigint origem_id FK
        bigint destino_id FK
        numeric valor
    }
    CARTAO {
        bigint id PK
        text nome UK
        text grupo_relatorio
    }
    JANELA_CARTAO {
        bigint ciclo_id PK, FK
        bigint cartao_id PK, FK
        date inicio
        date fim_exclusivo
    }
    CATEGORIA {
        bigint id PK
        text nome UK
    }
    DESPESA {
        bigint id PK
        bigint ciclo_id FK
        bigint categoria_id FK
        bigint cartao_id FK
        bigint parcelamento_id FK
        bigint provisao_id FK
        text descricao
        date data_compra
        numeric valor
        text meio
        text origem
        boolean semanal
        int numero_parcela
    }
    PARCELAMENTO {
        bigint id PK
        bigint cartao_id FK
        bigint primeiro_ciclo_id FK
        text descricao
        int quantidade
        numeric valor_parcela
    }
    PROVISAO {
        bigint id PK
        bigint ciclo_id FK
        text descricao
        numeric valor
    }
```

## Regras para as migrações

- **Tipos.** Usar IDs gerados, datas sem horário e valores em reais com NUMERIC(14,2). Valores positivos, exceto a cota, que pode ser zero. Campos obrigatórios salvo as exceções abaixo.
- **Cenários.** Um único cenário PRINCIPAL por enquanto, garantido por índice único parcial. Para SIMULACAO, copiar os ciclos envolvidos e seus movimentos, remapeando as referências internas. Nunca somar cenários. Comparar janeiro e fevereiro dentro do mesmo cenário.
- **Ciclos.** Competência é o primeiro dia do mês do salário, única por cenário. Exigir início anterior à virada. A janela de cada cartão inclui o início e exclui o fim. Validar ausência de sobreposição por cartão dentro do cenário e exigir uma única janela para cada nova compra no crédito. Persistir o ciclo encontrado. Não recalcular o histórico automaticamente ao editar o calendário.
- **Despesas.** Origens BASE, NOVA e PARCELA. Meios CREDITO, PIX, DEBITO e OUTRO. Cartão obrigatório apenas no crédito e nulo nos demais meios. Usar chave estrangeira composta de (ciclo_id, cartao_id) para janela_cartao. A data pode faltar nas bases e parcelas históricas. Exigir data para compras novas e gastos semanais. Uma linha sem cartão reconhecido em B22 fica em revisão e continua no total de conferência da importação até ser classificada.
- **Bases.** Registrar cada item por ciclo. Ao confirmar uma despesa prevista, atualizar a mesma linha. Preservar o cartão individual e agrupar Uniclass Black e Unique apenas no relatório. Totais de fatura e colunas de comparação nunca geram lançamentos.
- **Parcelas.** Quantidade inteira positiva. Apenas PARCELA exige parcelamento_id e numero_parcela, ambos nulos nas demais origens. Garantir unicidade por (parcelamento_id, numero_parcela) e por (parcelamento_id, ciclo_id). Gerar em uma transação as parcelas de 1 até a quantidade, em competências consecutivas do mesmo cenário e cartão. Criar os ciclos necessários antes da geração. Somar só as despesas geradas. Conferir datas inferidas e divergências indicadas em A4 do controle antes da importação.
- **Reservas.** Transferência liga dois ciclos distintos do mesmo cenário, com destino posterior. Debitar na origem e creditar no destino uma vez. Uma provisão cobre várias despesas do mesmo ciclo via provisao_id opcional. Impedir que a mesma despesa consuma simultaneamente a cota semanal e uma provisão.
- **Integridade.** Validar regras entre linhas na transação de gravação, inclusive cenário, calendário e sequência de parcelas. Bloquear exclusão de cadastros em uso. Indexar despesa por (ciclo_id, data_compra), (ciclo_id, cartao_id) e (ciclo_id, categoria_id).

## Como reproduzir o saldo

```text
recursos = soma das entradas + transferências recebidas − transferências enviadas
reserva semanal = máximo(0, cota total − soma das despesas semanais)
restante de cada provisão = máximo(0, valor previsto − despesas vinculadas)
saldo = recursos − todas as despesas − reserva semanal − soma dos restantes das provisões
```

A cota de B18 cobre o ciclo inteiro. Os três primeiros períodos têm sete dias cada. O quarto começa no dia 22 do ciclo e vai até a véspera da virada. Dividir a cota por quatro e ajustar centavos no último período. Cada período pode ficar negativo. Aplicar o piso zero somente à reserva do ciclo, como em B5.

**Exemplo fictício.** Com R$ 1.000 de entradas, R$ 400 de cota e R$ 100 gastos como semanal, sobram R$ 600 livres. Se houver mais R$ 50 de gasto extra, o saldo cai para R$ 550. A compra semanal já consumiu parte da reserva.

## Ordem de implementação e conferência

1. Criar cenário, categoria, cartão, ciclo e janelas. Testar a véspera e o dia da virada com dois cartões de calendários diferentes.
2. Criar entradas, parcelamentos, provisões e despesas. Conferir uma compra em três parcelas atravessando dezembro e janeiro. Repetir a geração sem duplicar valores.
3. Criar transferências e consultas de saldo. Testar uma provisão de R$ 300 com R$ 120 já lançados. Devem restar R$ 180 reservados. Mover R$ 200 entre ciclos deve preservar o total combinado.
4. Comparar os resultados com B4:B6, B10:B22 e E5:E8 de cada mês. Explicar diferenças antes de importar. Alterar a simulação e verificar que o principal permanece intacto.

## Questões antes de escrever SQL

- Manter a referência do dia 28 para parcelas quando o fechamento real do cartão mudar? A proposta usa a competência da primeira fatura e avança mês a mês.
- Como tratar compras anteriores à primeira semana? Janeiro!E5 as inclui se a virada coincidir. Fevereiro!E5 exige também a data inicial.
- Precisamos distinguir valores previstos, confirmados e pagos? O modelo inicial mantém um valor por item e não registra pagamentos parciais.
- O sistema será pessoal ou compartilhado? O desenho assume um único titular. Se houver vários, definir a titularidade e o escopo das chaves únicas antes da primeira migração.

## Ajustes identificados na leitura das fórmulas

As [regras da planilha](regras-planilha.md) mostram que a janela automática não explica Janeiro!F26:F27. Na importação, preservar a competência de origem e propor um campo opcional de motivo para ajustes manuais. A chave composta valida a existência da janela, mas a data pode ficar fora dela quando houver ajuste. Para reproduzir janeiro, incluir essas despesas semanais anteriores na primeira faixa.

A baixa automática de provisões é uma melhoria proposta. Hoje a redução é manual. Também precisamos distinguir a projeção inicial da simulação atualizada se ambas forem mantidas.
