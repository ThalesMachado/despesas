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

Cada cenário contém seus próprios ciclos e movimentos. Cartões e categorias são cadastros compartilhados entre cenários da mesma conta. Uma linha de despesa representa um único valor que compromete um ciclo, inclusive quando é uma parcela.

```mermaid
erDiagram
    USUARIO ||--o{ CENARIO : possui
    USUARIO ||--o{ CARTAO : possui
    USUARIO ||--o{ CATEGORIA : possui
    USUARIO ||--o{ OBJETIVO : possui
    USUARIO {
        bigint id PK
        uuid public_id UK
        text email_normalizado UK
        text senha_hash
    }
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

    CICLO ||--o{ APORTE : financia
    OBJETIVO ||--o{ APORTE : recebe

    OBJETIVO {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK
        text nome
        numeric valor_alvo
        date data_alvo "opcional"
        numeric saldo_inicial
    }
    APORTE {
        bigint id PK
        uuid public_id UK
        bigint ciclo_id FK
        bigint objetivo_id FK
        numeric valor
        text estado
        date previsto_para "opcional"
        date confirmado_em
    }
    CENARIO {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK
        text nome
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
        uuid public_id UK
        bigint ciclo_id FK
        text descricao
        numeric valor
    }
    TRANSFERENCIA {
        bigint id PK
        uuid public_id UK
        bigint origem_id FK
        bigint destino_id FK
        numeric valor
    }
    CARTAO {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK
        text nome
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
        uuid public_id UK
        bigint usuario_id FK
        text nome
    }
    DESPESA {
        bigint id PK
        uuid public_id UK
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
        uuid public_id UK
        bigint cartao_id FK
        bigint primeiro_ciclo_id FK
        text descricao
        int quantidade
        numeric valor_parcela
    }
    PROVISAO {
        bigint id PK
        uuid public_id UK
        bigint ciclo_id FK
        text descricao
        numeric valor
    }
```

## Regras para as migrações

- **Identificadores externos.** Conforme o [ADR 0002](adr/0002-identificadores-publicos.md), manter bigint interno e adicionar public_id UUIDv4 obrigatório, único e imutável nas entidades indicadas. O ciclo usa a competência no contexto do cenário. A janela usa ciclo e cartão. Nenhum dos dois precisa armazenar slug.

- **Titularidade.** Criar USUARIO antes dos cadastros. Em cenário, categoria e cartão, tornar o nome único por usuario_id. Objetivos também pertencem ao titular. Demais entidades herdam a conta pelo ciclo. Validar vínculos cruzados e consultas conforme a [política da API](autenticacao.md).

- **Tipos.** Usar IDs gerados, datas sem horário e valores em reais com NUMERIC(14,2). Valores positivos, exceto a cota e o saldo inicial, que podem ser zero. Campos obrigatórios salvo as exceções abaixo.
- **Cenários.** Um único cenário PRINCIPAL por usuário, garantido por índice único parcial. Para SIMULACAO, copiar os ciclos envolvidos e seus movimentos, remapeando as referências internas. Nunca somar cenários. Comparar janeiro e fevereiro dentro do mesmo cenário.
- **Ciclos.** Competência é o primeiro dia do mês do salário, única por cenário. Exigir início anterior à virada. A janela de cada cartão inclui o início e exclui o fim. Validar ausência de sobreposição por cartão dentro do cenário e exigir uma única janela para cada nova compra no crédito. Persistir o ciclo encontrado. Não recalcular o histórico automaticamente ao editar o calendário.
- **Despesas.** Origens BASE, NOVA e PARCELA. Meios CREDITO, PIX, DEBITO e OUTRO. Cartão obrigatório apenas no crédito e nulo nos demais meios. Usar chave estrangeira composta de (ciclo_id, cartao_id) para janela_cartao. A data pode faltar nas bases e parcelas históricas. Exigir data para compras novas e gastos semanais. Uma linha sem cartão reconhecido em B22 fica em revisão e continua no total de conferência da importação até ser classificada.
- **Bases.** Registrar cada item por ciclo. Ao confirmar uma despesa prevista, atualizar a mesma linha. Preservar o cartão individual e agrupar Uniclass Black e Unique apenas no relatório. Totais de fatura e colunas de comparação nunca geram lançamentos.
- **Parcelas.** Quantidade inteira positiva. Apenas PARCELA exige parcelamento_id e numero_parcela, ambos nulos nas demais origens. Garantir unicidade por (parcelamento_id, numero_parcela) e por (parcelamento_id, ciclo_id). Gerar em uma transação as parcelas de 1 até a quantidade, em competências consecutivas do mesmo cenário e cartão. Criar os ciclos necessários antes da geração. Somar só as despesas geradas. Conferir datas inferidas e divergências indicadas em A4 do controle antes da importação.
- **Reservas.** Transferência liga dois ciclos distintos do mesmo cenário, com destino posterior. Debitar na origem e creditar no destino uma vez. Uma provisão cobre várias despesas do mesmo ciclo via provisao_id opcional. Impedir que a mesma despesa consuma simultaneamente a cota semanal e uma provisão.
- **Integridade.** Validar regras entre linhas na transação de gravação, inclusive cenário, calendário e sequência de parcelas. Bloquear exclusão de cadastros em uso. Indexar despesa por (ciclo_id, data_compra), (ciclo_id, cartao_id) e (ciclo_id, categoria_id).

## Objetivos e aportes

Extensão da planilha descrita em [Planejamento de objetivos](objetivos.md). O objetivo atravessa ciclos. O aporte associa o valor a um ciclo e a um objetivo. Exibir o aporte como saída de investimento sem inserir uma segunda linha em DESPESA.

- `objetivo.data_alvo` e `aporte.previsto_para` são datas opcionais. A segunda permite verificar se o dinheiro estará disponível antes de um prazo no meio do mês. Sem data prevista, usar o último dia da competência como estimativa conservadora. Calcular a [sugestão mensal](objetivos.md#quanto-investir-por-mês) na consulta, sem persistir o resultado.
- Nome obrigatório e não vazio, alvo positivo, saldo inicial não negativo. O saldo inicial registra apenas o acumulado anterior ao histórico de aportes. Calcular o saldo atual a partir dos aportes confirmados do cenário principal.
- Valor do aporte positivo. Estados PLANEJADO, CONFIRMADO e CANCELADO. A data confirmado_em é obrigatória apenas para CONFIRMADO e nula nos demais estados. Confirmar atualiza o registro existente.
- Permitir vários aportes por ciclo e objetivo. Indexar por (ciclo_id, estado) e (objetivo_id, estado). Ao reservar um valor, bloquear o ciclo e recalcular a disponibilidade na mesma transação. Ao confirmar, validar o estado anterior e o cenário principal.
- Simulações compartilham o cadastro de objetivos. Ao copiar ciclos, representar os aportes ativos como planejados no cenário simulado. Nunca incluí-los no acumulado real.

## Como reproduzir o saldo

```text
recursos = soma das entradas + transferências recebidas − transferências enviadas
reserva semanal = máximo(0, cota total − soma das despesas semanais)
restante de cada provisão = máximo(0, valor previsto − despesas vinculadas)
saldo antes de investir = recursos − todas as despesas − reserva semanal − soma dos restantes das provisões
saldo livre = saldo antes de investir − aportes planejados e confirmados do ciclo
```

A cota de B18 cobre o ciclo inteiro. Os três primeiros períodos têm sete dias cada. O quarto começa no dia 22 do ciclo e vai até a véspera da virada. Dividir a cota por quatro e ajustar centavos no último período. Cada período pode ficar negativo. Aplicar o piso zero somente à reserva do ciclo, como em B5.

**Exemplo fictício.** Com R$ 1.000 de entradas, R$ 400 de cota e R$ 100 gastos como semanal, sobram R$ 600 livres. Se houver mais R$ 50 de gasto extra, o saldo cai para R$ 550. A compra semanal já consumiu parte da reserva.

## Ordem de implementação e conferência

1. Criar cenário, categoria, cartão, ciclo e janelas. Testar a véspera e o dia da virada com dois cartões de calendários diferentes.
2. Criar entradas, parcelamentos, provisões e despesas. Conferir uma compra em três parcelas atravessando dezembro e janeiro. Repetir a geração sem duplicar valores.
3. Criar transferências e consultas de saldo. Testar uma provisão de R$ 300 com R$ 120 já lançados. Devem restar R$ 180 reservados. Mover R$ 200 entre ciclos deve preservar o total combinado.
4. Comparar os resultados com B4:B6, B10:B22 e E5:E8 de cada mês. Explicar diferenças antes de importar. Alterar a simulação e verificar que o principal permanece intacto.
5. Criar objetivos e aportes. Validar a evolução do saldo nos dois ciclos do [exemplo](objetivos.md).

## Questões antes de escrever SQL

- Manter a referência do dia 28 para parcelas quando o fechamento real do cartão mudar? A proposta usa a competência da primeira fatura e avança mês a mês.
- Como tratar compras anteriores à primeira semana? Janeiro!E5 as inclui se a virada coincidir. Fevereiro!E5 exige também a data inicial.
- Precisamos distinguir valores previstos, confirmados e pagos? O modelo inicial mantém um valor por item e não registra pagamentos parciais.

## Ajustes identificados na leitura das fórmulas

As [regras da planilha](regras-planilha.md) mostram que a janela automática não explica Janeiro!F26:F27. Na importação, preservar a competência de origem e propor um campo opcional de motivo para ajustes manuais. A chave composta valida a existência da janela, mas a data pode ficar fora dela quando houver ajuste. Para reproduzir janeiro, incluir essas despesas semanais anteriores na primeira faixa.

A baixa automática de provisões é uma melhoria proposta. Hoje a redução é manual. Também precisamos distinguir a projeção inicial da simulação atualizada se ambas forem mantidas.
