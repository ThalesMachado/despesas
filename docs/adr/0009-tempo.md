# 0009 — UTC, fuso da conta e datas financeiras

2026-12-27 · Aceita

## Contexto

Uma compra tem data civil. Um login tem um instante preciso. Perto da meia-noite, o dia no servidor pode diferir do dia do titular.

## Alternativas

Um deslocamento fixo perde as regras regionais de horário. Converter toda data em meia-noite UTC pode deslocar compras para o dia anterior na interface.

## Decisão

- Configurar backend e sessões PostgreSQL em UTC. Para auditoria, login, troca de senha e eventos, usar Instant, TIMESTAMPTZ e ISO 8601 com Z na API.
- Salvar o identificador IANA em preferencia_usuario.fuso_horario. Validar contra os identificadores disponíveis no Java. Usar um relógio injetável e o ZoneId da conta para determinar hoje, a competência corrente e os meses restantes para objetivos.
- Compra, vencimento, realização, confirmação de aporte e data alvo usam LocalDate e DATE. A competência usa YearMonth, DATE no primeiro dia e YYYY-MM no contrato. Não aplicar conversão de fuso a esses valores.

## Consequências

Trocar de fuso altera a apresentação dos instantes e o cálculo de hoje. Preservar as datas e competências já gravadas. Testar 2027-02-01T01:00:00Z em America/Sao_Paulo, quando a data local ainda é 31 de janeiro. A validade do JWT continua baseada no instante UTC.
