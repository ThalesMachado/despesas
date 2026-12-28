# Plano de implementação do banco

A primeira entrega cobre **Flyway, PostgreSQL de teste, V1 e V2**. Os testes verificam como gravar duas contas completas e seus cenários principais, verificar o isolamento e repetir a inicialização sem alterar os dados. Login HTTP e operações financeiras entram depois.

O [modelo de dados](banco-de-dados.md) define as colunas. Este plano organiza as dependências e os testes das 19 tabelas. Cada etapa pode ser revisada separadamente. Os nomes de arquivo abaixo são propostos para `src/main/resources/db/migration`.

## Etapa 0 — Infraestrutura validada

- [x] Adotar PostgreSQL 16 no desenvolvimento e nos testes com a imagem `postgres:16-alpine`.
- [x] Validar a base d769688 com H2 e substituir esse teste por PostgreSQL descartável com Testcontainers e `@ServiceConnection`.
- [x] Configurar Flyway com suporte a PostgreSQL, sem baseline automático, mantendo Hibernate em `validate` conforme o [ADR 0003](adr/0003-migracoes.md).
- [x] Executar `mvn clean verify` com Docker. Verificar a sessão UTC e a ausência de migrations pendentes. Em schema isolado, aplicar um script de teste e confirmar que a segunda execução preserva o registro sem reaplicar o script.

A V1 em `src/test/resources/flyway-smoke` só existe no classpath de testes. A V1 do domínio está em `src/main/resources/db/migration`.

## Etapa 1 — Conta e isolamento

As duas migrations estão implementadas. Os testes exercitam o PostgreSQL diretamente, sem endpoints ou serviço de provisionamento. O isolamento nesta etapa protege os vínculos entre cenários. A autorização das leituras por titular continua a cargo da futura API.

### V1__contas.sql

O banco gera email_normalizado com `lower(btrim(email) COLLATE "C")`. Usar a mesma expressão no login e mapear a coluna como somente leitura. O serviço deverá validar o fuso IANA e atualizar os campos de auditoria e versão nas edições.

Criar as cinco tabelas na ordem abaixo. Usar chaves internas BIGINT geradas para usuário e evento de login. Nas três tabelas mutáveis de conta, registrar created_at, updated_at e version. Não inserir credenciais ou usuário padrão na migration.

| Tabela | Garantia no PostgreSQL | Teste de aceitação |
|---|---|---|
| usuario | PK id, UUID público único, nome não vazio, status permitido, slug opcional único e normalizado | Aceitar dois slugs nulos e rejeitar slug repetido |
| credencial | PK e FK usuario_id, email_normalizado único, hash e instante de definição obrigatórios | Rejeitar segunda credencial para a mesma conta e e-mail duplicado |
| preferencia_usuario | PK e FK usuario_id, padrões do [ADR 0011](adr/0011-localizacao.md), limites de tema, dia e moeda | Omitir campos com valor padrão e conferir padrões. Rejeitar dia 8 |
| historico_login | FK usuario_id, IP INET de host, login_em TIMESTAMPTZ, origem_fuso limitada, índice por titular e ordem decrescente de instante e id | Aceitar IPv4 e IPv6, rejeitar prefixo de rede e preservar fuso histórico |
| idempotencia | PK composta por usuario_id, operacao e chave | Permitir a mesma chave em contas diferentes e rejeitar repetição no mesmo escopo |

### V2__cenarios.sql

A fotografia exige um objeto JSON com o campo numérico inteiro positivo `versao`. A aplicação validará o conteúdo correspondente a cada versão.

- Criar cenario com FK para usuario, UUID único, unicidade de (usuario_id, id) e (usuario_id, nome). Ligar a origem pelo par (usuario_id, origem_id) e impedir autorreferência direta.
- Exigir tipo PRINCIPAL ou SIMULACAO. Aplicar índice único parcial em usuario_id para PRINCIPAL. Exigir campos de cópia nulos no principal e preenchidos na simulação, com intervalo válido e base_inicial JSONB versionada.
- O índice garante no máximo um principal. O provisionamento cria usuário, credencial, preferências e principal na mesma transação. A V17 também valida a origem principal no banco. Não gravar dados de teste nos scripts versionados.

**Aceite da primeira entrega.** Em banco vazio, aplicar V1 e V2 e contar seis tabelas do domínio, excluindo o histórico do Flyway. Em outro banco, parar em V1, inserir dados sintéticos e avançar a V2 sem perda. Testar rollback de um provisionamento com e-mail repetido, segunda criação de principal e cópia entre titulares. Reexecutar Flyway e esperar zero migrações pendentes. Conferir as restrições com inserções negativas, mesmo antes de existir mapeamento JPA.

## Etapa 2 — Calendário de planejamento

| Arquivo | Tabelas e dependências | Aceite |
|---|---|---|
| V3__categorias.sql | categoria → usuario | Nome único por conta, permitido em titulares distintos |
| V4__cartoes.sql | cartao → usuario | Dia de virada entre 1 e 31 e nome único por conta |
| V5__ciclos.sql | ciclo → cenario, evento_ciclo → ciclo e usuario | Competência no dia 1, única por cenário, início anterior à virada e evento do mesmo titular |
| V6__janelas_cartao.sql | janela_cartao → ciclo e cartao | PK por ciclo e cartão, limites válidos e bloqueio de vínculo entre titulares |

V3 a V6 incluem as chaves compostas usadas nas próximas etapas. V5 impede trocar o titular, o cenário ou a competência de um ciclo e impede editar ou excluir eventos. V6 usa a extensão PostgreSQL `btree_gist` para excluir sobreposições por cenário e cartão. O intervalo inclui o início e exclui o fim. A extensão deve estar disponível no servidor e a conta de migração deve poder instalá-la ou encontrá-la instalada no schema public.

Os testes cobrem atualização de V2 para V6, reexecução, isolamento, transições permitidas, imutabilidade e virada entre janelas consecutivas. Na camada de serviço, ainda será preciso gerar as datas para meses curtos, garantir continuidade das janelas e solicitar mudanças via evento conforme V15.

## Etapa 3 — Orçamento e movimentações

| Arquivo | Tabelas e dependências | Aceite |
|---|---|---|
| V7__recorrencias.sql | recorrencia → cenario, categoria e cartao opcionais conforme natureza | Validar natureza, frequência, intervalo e meio de pagamento |
| V8__parcelamentos.sql | parcelamento → primeiro ciclo incluído e cartao | Validar quantidade, total e índice inicial de cópia parcial |
| V9__provisoes.sql | provisao → ciclo | Valor positivo, estado válido e chave única (ciclo_id, id) |
| V10__entradas.sql | entrada → ciclo e recorrencia opcional | Exigir valor e data em realização. Impedir recorrência duplicada no ciclo |
| V11__despesas.sql | despesa → ciclo, categoria e vínculos condicionais com janela, recorrência, parcelamento e provisão | Impedir parcela repetida, provisão de outro ciclo e uso simultâneo de cota semanal e provisão |
| V12__transferencias.sql | transferencia → ciclos de origem e destino | Rejeitar mesmo ciclo ou cenários distintos. V16 exige destino posterior |

V7–V12 implementam as restrições de banco. A coluna gerada natureza_recorrencia em entrada e despesa é somente leitura. Ela compõe a chave estrangeira da recorrência para impedir que uma regra de entrada gere despesas ou vice-versa. Os testes usam dados sintéticos em transações revertidas e exercitam a atualização de V6 para V12 em schema separado.

**Aceite funcional posterior.** Validar no serviço a competência de destino posterior à origem, a vigência de cada regra, a sequência e o valor de cada parcela e as exceções de janela. Gerar duas vezes o mesmo planejamento sem duplicar entradas ou despesas. Dividir R$ 100 em três parcelas que somem exatamente R$ 100. Conferir os [casos da planilha](regras-planilha.md) com dados sintéticos, incluindo compra de dezembro ajustada para janeiro, e verificar que a transferência não aumenta o saldo conjunto.

## Etapa 4 — Objetivos e investimentos

| Arquivo | Tabelas e dependências | Aceite |
|---|---|---|
| V13__objetivos.sql | objetivo → usuario | Nome preenchido, alvo positivo, saldo inicial não negativo e data alvo opcional |
| V14__aportes.sql | aporte → ciclo e objetivo do mesmo titular | Valor positivo e confirmado_em preenchido somente no estado CONFIRMADO |

V13 e V14 vinculam cada aporte ao ciclo e ao objetivo do mesmo titular. A trigger de gravação bloqueia o ciclo durante a transação e confere se a confirmação ocorre no principal aberto. Não permite editar aportes encerrados, trocar vínculos ou excluir o histórico. Para redirecionar um aporte planejado, cancelar e criar outro.

Os testes de banco reproduzem o [exemplo em dois meses](objetivos.md) com sobras informadas e consultas de conferência. Também verificam a atualização de V12 para V14 com um ciclo preexistente.

**Aceite funcional posterior.** O serviço deverá bloquear o ciclo antes de consultar a sobra, recalcular a disponibilidade e gravar na mesma transação. Testar duas reservas concorrentes, idempotência da confirmação e projeções por prazo na API. O bloqueio da trigger sozinho não calcula a disponibilidade.

## Atualização de V14 para V17

| Arquivo | Garantia adicional |
|---|---|
| V15__historico_ciclos.sql | Novo ciclo planejado. A gravação do evento altera o estado. O fechamento do principal exige resolver os aportes pendentes. Movimentações não podem alterar períodos fechados. |
| V16__cronograma_e_transferencias.sql | Transferência para competência posterior. Cronograma completo validado no fim da transação. Preservação de parcelas realizadas. |
| V17__aportes_e_identidade.sql | Reserva antes de confirmação, edição separada, UUIDs imutáveis, origem principal e fotografia congelada nas simulações. |

### Antes de aplicar

1. Fazer backup e testar a atualização em uma cópia com dados representativos. Interromper gravações durante a troca do fluxo de fechamento. V1 a V14 permanecem intactas.
2. Revisar principais fechados com aportes pendentes e realizações em planejamento ou simulação. Conferir transferências inversas, parcelas incompletas ou divergentes e simulações derivadas de outra simulação.
3. As verificações interrompem a versão incompatível. Uma versão anterior pode já ter sido aplicada. Identificar os registros, reconciliar com a fonte e repetir Flyway. Não apagar histórico nem fabricar eventos retroativos. O banco não reconstrói alterações passadas sem evidência.

### Contrato de gravação

- **Ciclo.** Bloquear o ciclo do titular, conferir a versão recebida e inserir um evento com estado anterior, novo estado e motivo. O banco aplica a transição e incrementa version e updated_at. Recarregar a entidade após o evento. Não executar um segundo UPDATE de estado. Bloquear ciclos em ordem de ID para comandos multiusuário ou multiciclo.
- **Cronograma.** Criar a compra e todas as parcelas na mesma transação. A V16 valida no commit a quantidade, a competência, o valor previsto e o cancelamento conjunto. Na ausência de previsão usa o realizado. Só a interseção com o intervalo é exigida nas simulações. Para testar, executar `SET CONSTRAINTS ALL IMMEDIATE` depois da última gravação. Tratar também erros do commit.
- **Concorrência.** Usar version como `@Version` e atualizar updated_at na persistência de entidades mutáveis. A transição de ciclo é a exceção gerenciada pelo trigger. Verificar o saldo após bloquear o ciclo e antes de reservar ou editar aportes.
- **Limites.** A API continua responsável por autenticação, autorização, validação IANA, vencimentos, regras de geração, comparação de valores e cálculo da sobra. A primeira versão não cancela compras parcialmente realizadas.

## Verificação de cada entrega

1. Rodar `mvn verify` com PostgreSQL descartável. Cobrir banco vazio, atualização da etapa anterior com dados e nova inicialização sem alterações.
2. Verificar as FKs compostas com dois titulares e, quando aplicável, dois cenários por titular. Testar erros de integridade em transações isoladas.
3. Separar os testes SQL dos testes do serviço. O banco protege chaves e restrições locais. Regras como saldo disponível, transições e permissões precisam também de testes transacionais e HTTP.
4. Não reescrever versões já aplicadas. Em caso de divergência, interromper a implantação e preparar uma versão corretiva. Antes de usar dados pessoais, validar backup e restauração em ambiente separado.
