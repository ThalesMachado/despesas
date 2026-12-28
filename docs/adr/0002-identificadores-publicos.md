# 0002 — Identificadores públicos e competência YYYY-MM

2026-12-27 · Aceita

## Contexto

A API precisa apresentar endereços legíveis para o planejamento mensal sem expor chaves internas, nomes de pessoas ou descrições financeiras. Cada conta pode ter vários cenários para a mesma competência.

## Alternativas

- Snowflake permite ordenação temporal, mas implementações como a do Discord codificam o instante de geração. A API não precisa dessa ordenação.
- UUIDv4 aleatório não codifica o horário da criação. Ocupa mais espaço que um bigint e exige índice próprio.
- Um slug formado pelo nome de um objetivo ou despesa expõe informações no histórico e nos logs, pode colidir e muda quando o nome é editado. O mês do salário já tem uma referência estável.

## Decisão

Manter as chaves bigint e as relações atuais no PostgreSQL. Gerar UUIDv4 com gerador seguro no servidor, imutável e único por tabela, para os recursos endereçáveis sem chave natural pública. Usar o tipo uuid no banco e texto canônico no contrato HTTP. Não derivar o UUID do bigint.

| Recurso | Referência externa |
|---|---|
| Conta | JWT sub = usuario.public_id. GET /api/v1/me identifica a conta atual. O slug de perfil é opcional e mutável. Não criar uma rota de consulta de usuários. |
| Cenário, cartão, categoria, objetivo | public_id, inclusive quando o nome mudar |
| Recorrência, entrada, despesa, parcelamento, transferência, provisão, aporte | public_id do recurso solicitado |
| Ciclo | Competência YYYY-MM dentro do cenário |
| Janela do cartão | Caminho do ciclo e UUID público do cartão |

### Resolução de ciclos

- `GET /api/v1/ciclos/2027-01/resumo` consulta o cenário PRINCIPAL do titular autenticado.
- `GET /api/v1/cenarios/550e8400-e29b-41d4-a716-446655440000/ciclos/2027-01/resumo` consulta o cenário indicado da mesma conta. Se ele não existir ou pertencer a outra conta, retornar 404 sem recorrer ao principal.
- Usar `competencia` em caminhos e JSON. Fora do contexto de um cenário, enviar também `cenarioPublicId`. Transferências usam a competência de destino no mesmo cenário.
- Validar sete caracteres, quatro dígitos para ano de 0001 a 9999, hífen e mês de 01 a 12. Usar YearMonth.parse no Java 17. YYYY-MM é a notação do contrato. No DateTimeFormatter o padrão correto é `uuuu-MM`, pois Y representa o ano da semana.
- Persistir o primeiro dia do mês em DATE, imutável e único por cenário. O mês do salário independe da data de compra. A interface localiza o nome do mês. Um segmento único ordena cronologicamente e dispensa dicionários e hierarquias de ano e mês.
- Para listas, aceitar `GET /api/v1/ciclos?de=2027-01&ate=2027-12` com limites inclusivos. Intervalo invertido, formato inválido ou chave interna em parâmetro público retorna 400. Referência válida sem recurso acessível retorna 404.

### Autorização e privacidade

O filtro valida o JWT e resolve sub como UUID público da conta. Rejeitar conta inexistente com 401. O serviço recebe o titular resolvido pelo servidor. Restringir a busca de ciclos por titular, cenário e competência na própria consulta. Para outros objetos, filtrar por UUID público e titular diretamente ou pelas relações. Verificar também as referências recebidas no corpo.

Usar DTOs explícitos. Nunca expor PKs ou FKs internas no JWT, JSON, URLs, cabeçalho Location ou mensagens de erro. Responder com Cache-Control: no-store em recursos financeiros. A mesma URL pode representar dados diferentes para duas contas. Se houver cache interno, incluir titular, cenário e competência na chave dos resumos.

## Consequências e testes

- Duas contas consultam a mesma competência e recebem seus próprios resultados. O cenário principal e uma simulação permanecem separados.
- Um UUID válido de outra conta retorna 404, inclusive em um vínculo no corpo. Uma requisição sem token recebe 401 antes da resolução da competência.
- Testar os doze meses, dezembro seguido de janeiro e rejeitar `2027-1`, `2027-13`, `0000-01` e nomes de meses.
- Validar que o JSON de resposta, os erros e o token não incluem identificadores internos. O contrato oculta chaves internas, sem criptografar saldos ou tornar o JWT confidencial.

## Referências

[UUIDv4 no RFC 9562](https://www.rfc-editor.org/rfc/rfc9562.html#section-5.4) · [Estrutura de Snowflake no Discord](https://docs.discord.com/developers/reference#snowflakes) · [OWASP sobre autorização de objetos](https://cheatsheetseries.owasp.org/cheatsheets/Insecure_Direct_Object_Reference_Prevention_Cheat_Sheet.html)

## Aplicação no [ADR 0013](0013-integridade-orcamento.md)

V17 bloqueia a alteração de public_id. A rota estática de resumo por período tem precedência sobre o parâmetro de competência.
