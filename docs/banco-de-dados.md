# Modelo de dados de despesas

**Modelo aprovado para implementação em PostgreSQL.** O objetivo é responder quanto sobra de cada salário depois das despesas e das reservas. A unidade de análise é o ciclo do salário. Uma compra de janeiro pode comprometer o salário de fevereiro.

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

## Relações

Cada cenário contém seus próprios ciclos e movimentos. Cartões e categorias são cadastros compartilhados entre cenários da mesma conta. Uma linha de despesa representa um único valor que compromete um ciclo, inclusive quando é uma parcela.

```mermaid
erDiagram
    USUARIO ||--o{ IDEMPOTENCIA : solicita
    IDEMPOTENCIA {
        bigint usuario_id PK, FK
        text operacao PK
        text chave PK
        text resumo_pedido
        jsonb resultado
        timestamptz criado_em
    }
    USUARIO ||--o{ CENARIO : possui
    USUARIO ||--o{ CARTAO : possui
    USUARIO ||--o{ CATEGORIA : possui
    USUARIO ||--o{ OBJETIVO : possui
    USUARIO ||--o{ HISTORICO_LOGIN : acessa
    HISTORICO_LOGIN {
        bigint id PK
        bigint usuario_id FK
        varchar(160) dispositivo
        inet ip
        timestamptz login_em
        varchar(100) fuso_horario
        varchar(16) origem_fuso
    }
    USUARIO ||--|| CREDENCIAL : autentica
    USUARIO ||--|| PREFERENCIA_USUARIO : configura
    USUARIO {
        bigint id PK
        uuid public_id UK
        varchar(100) nome
        varchar(150) sobrenome "opcional"
        varchar(100) nome_exibicao "opcional"
        varchar(50) slug UK "opcional"
        text avatar_url "opcional"
        varchar(30) status
    }
    CREDENCIAL {
        bigint usuario_id PK, FK
        varchar(254) email
        varchar(254) email_normalizado UK
        text senha_hash
        timestamptz email_verificado_em "opcional"
        timestamptz ultimo_login_em "opcional"
        timestamptz senha_alterada_em
    }
    PREFERENCIA_USUARIO {
        bigint usuario_id PK, FK
        varchar(100) fuso_horario
        varchar(10) idioma
        char(3) moeda
        varchar(20) tema
        smallint dia_inicio_semana
        boolean ocultar_valores
    }
    CENARIO o|--o{ CENARIO : origina
    CENARIO ||--o{ RECORRENCIA : define
    CATEGORIA o|--o{ RECORRENCIA : classifica
    CARTAO o|--o{ RECORRENCIA : cobra
    RECORRENCIA o|--o{ DESPESA : gera
    RECORRENCIA o|--o{ ENTRADA : gera
    CICLO ||--o{ EVENTO_CICLO : registra
    USUARIO ||--o{ EVENTO_CICLO : executa
    EVENTO_CICLO {
        bigint id PK
        bigint usuario_id FK
        bigint ciclo_id FK
        text estado_anterior
        text estado_novo
        text motivo
        timestamptz ocorrido_em
    }
    RECORRENCIA {
        bigint id PK
        uuid public_id UK
        bigint cenario_id FK
        bigint categoria_id FK
        bigint cartao_id FK
        text descricao
        text natureza
        text meio
        numeric valor_previsto
        text frequencia
        int dia_vencimento
        date inicio
        date fim
        boolean ativa
        bigint usuario_id FK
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
        bigint usuario_id FK
    }
    CENARIO {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK
        text nome
        text tipo
        bigint origem_id FK
        date competencia_inicial
        date competencia_final
        timestamptz copiado_em
        jsonb base_inicial
    }
    CICLO {
        bigint id PK
        bigint cenario_id FK
        date competencia
        date inicio
        date virada
        numeric cota_total
        text estado
        bigint usuario_id FK
    }
    ENTRADA {
        bigint id PK
        uuid public_id UK
        bigint ciclo_id FK
        text descricao
        numeric valor_previsto
        numeric valor_realizado
        date data_vencimento
        date data_realizacao
        text estado
        bigint recorrencia_id FK
        bigint usuario_id FK
        bigint cenario_id FK
    }
    TRANSFERENCIA {
        bigint id PK
        uuid public_id UK
        bigint origem_id FK
        bigint destino_id FK
        numeric valor
        text estado
        bigint usuario_id FK
        bigint cenario_id FK
    }
    CARTAO {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK
        text nome
        text grupo_relatorio
        int dia_virada_padrao
    }
    JANELA_CARTAO {
        bigint ciclo_id PK, FK
        bigint cartao_id PK, FK
        date inicio
        date fim_exclusivo
        bigint usuario_id FK
        bigint cenario_id FK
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
        text motivo_ajuste
        numeric valor_previsto
        numeric valor_realizado
        date data_vencimento
        date data_realizacao
        text estado
        bigint recorrencia_id FK
        text meio
        text origem
        boolean semanal
        int numero_parcela
        bigint usuario_id FK
        bigint cenario_id FK
    }
    PARCELAMENTO {
        bigint id PK
        uuid public_id UK
        bigint cartao_id FK
        bigint primeiro_ciclo_id FK
        text descricao
        int quantidade
        numeric valor_total
        date primeira_competencia
        int primeira_parcela_incluida
        text estado
        bigint usuario_id FK
        bigint cenario_id FK
    }
    PROVISAO {
        bigint id PK
        uuid public_id UK
        bigint ciclo_id FK
        text descricao
        numeric valor
        text estado
        bigint usuario_id FK
    }
```

## Conta e preferências

Na V1, criar USUARIO antes das duas tabelas dependentes. As três são mutáveis e recebem os campos comuns de auditoria e versão. A primeira definição da senha inicializa senha_alterada_em. Os campos de verificação e último login começam nulos. Apenas USUARIO possui identificador público entre as três.

O [ADR 0010](adr/0010-conta.md) define o provisionamento e os campos do perfil. Aplicar as regras de [tempo](adr/0009-tempo.md) e os [padrões de localização](adr/0011-localizacao.md) sem alterar os valores históricos.

### Histórico de acessos

Criar HISTORICO_LOGIN na V1 após USUARIO. Cada evento pertence a uma conta e tem todos os campos obrigatórios. Restringir origem_fuso a DISPOSITIVO ou CONTA e exigir IP de host. Indexar (usuario_id, login_em DESC, id DESC) para paginação estável. Usar login_em como instante do evento, sem version ou updated_at. A leitura não expõe as chaves internas. Seguir o [ADR 0012](adr/0012-historico-login.md).

## Regras para as migrações

- **Identificadores externos.** Conforme o [ADR 0002](adr/0002-identificadores-publicos.md), manter bigint interno e adicionar public_id UUIDv4 obrigatório, único e imutável nas entidades indicadas. O ciclo usa a competência no contexto do cenário. A janela usa ciclo e cartão. A API representa a competência em YYYY-MM, por exemplo `2027-01`. Não armazenar uma segunda representação.

- **Titularidade.** Criar USUARIO antes dos cadastros. Em cenário, categoria e cartão, tornar o nome único por usuario_id. Objetivos também pertencem ao titular. As chaves de escopo explícitas são detalhadas abaixo. Validar vínculos cruzados e consultas conforme a [política da API](autenticacao.md).

- **Tipos.** Usar IDs gerados, datas sem horário e valores em reais com NUMERIC(14,2). Valores positivos, exceto a cota e o saldo inicial, que podem ser zero. Campos obrigatórios salvo as exceções do diagrama, das regras abaixo e dos ADRs. Datas de negócio seguem o fuso IANA da conta. Instantes de auditoria usam TIMESTAMPTZ.
- **Cenários.** Criar o PRINCIPAL junto com a conta. Índice único parcial por usuario_id onde tipo = PRINCIPAL impede duplicidade. Para SIMULACAO, copiar os ciclos envolvidos e seus movimentos, remapeando as referências internas. Nunca somar cenários. Comparar janeiro e fevereiro dentro do mesmo cenário.
- **Ciclos.** Competência é o primeiro dia do mês do salário, única por cenário. Exigir início anterior à virada. A janela de cada cartão inclui o início e exclui o fim. Validar ausência de sobreposição por cartão dentro do cenário e exigir uma única janela para cada nova compra no crédito. Persistir o ciclo encontrado. Não recalcular o histórico automaticamente ao editar o calendário.
- **Despesas.** Origens BASE, NOVA e PARCELA. Meios CREDITO, PIX, DEBITO e OUTRO. Cartão obrigatório apenas no crédito e nulo nos demais meios. Usar chave estrangeira composta de (ciclo_id, cartao_id) para janela_cartao. data_compra pode faltar nas bases e parcelas que não usam a cota semanal. Exigir data para compras novas e gastos semanais. Uma linha sem cartão reconhecido em B22 fica em revisão e continua no total de conferência da importação até ser classificada.
- **Bases.** Registrar cada item por ciclo. Ao realizar, preencher o valor efetivo na mesma linha preservando a previsão. Preservar o cartão individual e agrupar Uniclass Black e Unique apenas no relatório. Totais de fatura e colunas de comparação nunca geram lançamentos.
- **Parcelas.** Quantidade inteira positiva. Apenas PARCELA exige parcelamento_id e numero_parcela, ambos nulos nas demais origens. Garantir unicidade por (parcelamento_id, numero_parcela) e por (parcelamento_id, ciclo_id). No principal, gerar em uma transação as parcelas de 1 até a quantidade, em competências consecutivas do mesmo cenário e cartão. Criar os ciclos e janelas necessários antes da geração. Dividir valor_total em centavos inteiros, distribuindo um centavo adicional às primeiras parcelas até esgotar o resto. Exigir pelo menos um centavo por parcela. Na simulação, materializar só a interseção do cronograma com o intervalo. primeiro_ciclo_id aponta ao primeiro ciclo incluído. primeira_competencia e quantidade descrevem a compra original e primeira_parcela_incluida conserva a numeração. Somar só as despesas geradas. Conferir datas inferidas e divergências indicadas em A4 do controle antes da importação.
- **Reservas.** Transferência liga dois ciclos distintos do mesmo cenário, com destino posterior. Debitar na origem e creditar no destino uma vez. Uma provisão cobre várias despesas do mesmo ciclo via provisao_id opcional. Impedir que a mesma despesa consuma simultaneamente a cota semanal e uma provisão.
- **Integridade.** Validar regras entre linhas na transação de gravação, inclusive cenário, calendário e sequência de parcelas. Bloquear exclusão de cadastros em uso. Indexar despesa por (ciclo_id, data_compra), (ciclo_id, cartao_id) e (ciclo_id, categoria_id).

## Regras de atualização

As [migrations V15 a V17](migracoes.md#atualização-de-v14-para-v17) acrescentam restrições às 19 tabelas existentes. Inserir o evento para mudar o estado do ciclo. Gravar cronogramas completos em uma transação. O destino de uma transferência precisa ser posterior à origem. O UUID público não muda e a origem e a fotografia das simulações ficam congeladas.

## Objetivos e aportes

Extensão da planilha descrita em [Planejamento de objetivos](objetivos.md). O objetivo atravessa ciclos. O aporte associa o valor a um ciclo e a um objetivo. Exibir o aporte como saída de investimento sem inserir uma segunda linha em DESPESA.

- `objetivo.data_alvo` e `aporte.previsto_para` são datas opcionais. A segunda permite verificar se o dinheiro estará disponível antes de um prazo no meio do mês. Sem data prevista, usar o último dia da competência como estimativa conservadora. Calcular a [sugestão mensal](objetivos.md#quanto-investir-por-mês) na consulta, sem persistir o resultado.
- Nome obrigatório e não vazio, alvo positivo, saldo inicial não negativo. O saldo inicial registra apenas o acumulado anterior ao histórico de aportes. Calcular o saldo atual a partir dos aportes confirmados do cenário principal.
- Valor do aporte positivo. Estados PLANEJADO, CONFIRMADO e CANCELADO. A data confirmado_em é obrigatória apenas para CONFIRMADO e nula nos demais estados. Confirmar atualiza o registro existente.
- Permitir vários aportes por ciclo e objetivo. Indexar por (ciclo_id, estado) e (objetivo_id, estado). Ao reservar um valor, bloquear o ciclo e recalcular a disponibilidade na mesma transação. Ao confirmar, validar o estado anterior e o cenário principal.
- Simulações compartilham o cadastro de objetivos. Ao copiar ciclos, representar os aportes ativos como planejados no cenário simulado. Nunca incluí-los no acumulado real.

## Integridade e histórico

- **Escopo.** Declarar UNIQUE (usuario_id, id) nos pais referenciados por esse par. Usar FKs compostas para cenário de origem, cenário do ciclo, categoria, cartão, objetivo e ciclo de cada aporte, provisão e evento. Para entradas, despesas, janelas, parcelamentos e ambas as pontas de transferências, referenciar o ciclo por (usuario_id, cenario_id, id) com UNIQUE correspondente. Usar esse mesmo escopo para ligar lançamentos a recorrências. Em despesas, vincular provisão por (ciclo_id, provisao_id) e parcelamento por (usuario_id, cenario_id, cartao_id, parcelamento_id), com chaves únicas correspondentes nos pais. As chaves redundantes do diagrama representam escopo, não vínculos independentes.
- **Cenários.** Somente simulações têm origem_id, intervalo, copiado_em e base_inicial. A fotografia JSONB versionada contém os valores de abertura e o plano inicial descritos no [ADR 0007](adr/0007-simulacoes.md). Manter cadastros referenciados, sem exclusão física. Usar na simulação os parâmetros congelados dos cartões e das metas.
- **Calendário.** Criar janelas contíguas com fim exclusivo no dia_virada_padrao do mês, limitado ao último dia válido. Permitir exceção explícita. Validar dias entre 1 e 31 e início anterior ao fim. Impedir sobreposição no mesmo cenário e cartão, inclusive em gravações simultâneas, serializando alterações pelo cartão. O dia 28 do controle legado identifica a competência da parcela na importação, sem fixar o calendário futuro.
- **Recorrência.** Frequência MENSAL, início e fim por competência, fim opcional. Para natureza ENTRADA, meio, categoria e cartão são nulos. Para DESPESA, exigir categoria e meio, com cartão apenas em crédito. Gerar despesas BASE. recorrencia_id é opcional e exclusivo por ciclo em cada tabela de lançamentos. Validar a natureza e não permitir troca. Ver [ADR 0005](adr/0005-recorrencias.md).
- **Previsão.** Aplicar [ADR 0004](adr/0004-planejado-realizado.md). Vencimento opcional. PREVISTO e CANCELADO exigem previsão, com realização e sua data nulas. REALIZADO exige o par valor e data de realização. motivo_ajuste é opcional, obrigatório para competência manual fora da janela. Não criar despesas de valor zero para linhas vazias da planilha.
- **Ciclo.** Aplicar [ADR 0006](adr/0006-fechamento.md). Gravar mudança de estado e evento na mesma transação. Eventos são imutáveis. Transferências, provisões e parcelamentos usam ATIVO ou CANCELADO. Bloquear cancelamento de provisão com gastos vinculados e de parcelamento com parcelas realizadas. Cancelar as previsões dependentes junto com o parcelamento. Manter parcelas realizadas e ciclos fechados intactos.
- **Concorrência.** Nas tabelas mutáveis incluir created_at, updated_at e version para controle otimista, omitidos do diagrama. Bloquear os ciclos envolvidos em ordem de ID antes de operações que afetem saldo ou fechamento. Para comandos financeiros repetidos, manter registro técnico por titular, operação e chave de idempotência, com resumo do pedido e resultado mínimo, sem credenciais. Gravar atomicamente com o comando.

## Como reproduzir o saldo

Para cada entrada ou despesa ativa, usar o valor realizado quando presente e o previsto nos demais casos. Excluir cancelados em todos os cálculos. Em uma simulação, acrescentar aos recursos o efeito líquido congelado das transferências externas ao intervalo, sem repetir as internas.

```text
recursos = soma das entradas + transferências recebidas − transferências enviadas
reserva semanal = máximo(0, cota total − soma das despesas semanais)
restante de cada provisão = máximo(0, valor previsto − despesas vinculadas)
saldo antes de investir = recursos − todas as despesas − reserva semanal − soma dos restantes das provisões
saldo livre = saldo antes de investir − aportes planejados e confirmados do ciclo
```

A cota de B18 cobre o ciclo inteiro. Os três primeiros períodos têm sete dias cada. O quarto começa no dia 22 do ciclo e vai até a véspera da virada. Dividir a cota por quatro e ajustar centavos no último período. Cada período pode ficar negativo. Aplicar o piso zero somente à reserva do ciclo, como em B5.

**Exemplo fictício.** Com R$ 1.000 de entradas, R$ 400 de cota e R$ 100 gastos como semanal, sobram R$ 600 livres. Se houver mais R$ 50 de gasto extra, o saldo cai para R$ 550. A compra semanal já consumiu parte da reserva.

## Conferência

Seguir a [ordem das migrações](plano.md) e conferir B4:B6, B10:B22 e E5:E8 das [abas de referência](regras-planilha.md). Para reproduzir janeiro, atribuir gastos semanais anteriores ao início à primeira faixa quando houver ajuste manual. Para as demais compras manter os limites da janela semanal. A janela de crédito e a faixa semanal são verificações independentes.

Uma provisão pertence a um único ciclo. Para reproduzir uma reserva conjunta de viagem, distribuir o valor explicitamente entre os ciclos sem repetir o total. Para acumulação patrimonial usar objetivo. Na importação, reconciliar a provisão manual da planilha antes de ativar a baixa por despesas vinculadas.
