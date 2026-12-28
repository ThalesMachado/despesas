# 0002 — Identificadores públicos e slugs mensais

2026-12-27 · Proposta em revisão

## Contexto

A API precisa apresentar endereços legíveis para o planejamento mensal sem expor chaves internas, nomes de pessoas ou descrições financeiras. Cada conta pode ter vários cenários para a mesma competência.

## Alternativas

- Snowflake permite ordenação temporal, mas implementações como a do Discord codificam o instante de geração. A API não precisa dessa ordenação.
- UUIDv4 aleatório não codifica o horário da criação. Ocupa mais espaço que um bigint e exige índice próprio.
- Um slug formado pelo nome de um objetivo ou despesa expõe informações no histórico e nos logs, pode colidir e muda quando o nome é editado. O mês do salário já tem uma referência estável.

## Decisão proposta

Manter as chaves bigint e as relações atuais no PostgreSQL. Gerar UUIDv4 com gerador seguro no servidor, imutável e único por tabela, para os recursos endereçáveis sem chave natural pública. Usar o tipo uuid no banco e texto canônico no contrato HTTP. Não derivar o UUID do bigint.

| Recurso | Referência externa |
|---|---|
| Conta | JWT sub = usuario.public_id. GET /api/v1/auth/me identifica a conta atual. Não criar uma rota de consulta de usuários. |
| Cenário, cartão, categoria, objetivo | public_id, inclusive quando o nome mudar |
| Entrada, despesa, parcela agrupada em parcelamento, transferência, provisão, aporte | public_id do recurso solicitado |
| Ciclo | Slug derivado da competência dentro do cenário |
| Janela do cartão | Caminho do ciclo e UUID público do cartão |

### Resolução de ciclos

- `GET /api/v1/ciclos/janeiro-2027/resumo` consulta o cenário PRINCIPAL do titular autenticado.
- `GET /api/v1/cenarios/550e8400-e29b-41d4-a716-446655440000/ciclos/janeiro-2027/resumo` consulta o cenário indicado da mesma conta. Se ele não existir ou pertencer a outra conta, retornar 404 sem recorrer ao principal.
- Usar o mesmo padrão nas demais operações de ciclo. Em transferências, o destino é outro slug no mesmo cenário. Quando uma referência de ciclo for necessária fora desse contexto, enviar o par cenarioPublicId e cicloSlug.
- Traduzir o slug para o primeiro dia da competência, independentemente da virada ou da data de compra. Usar uma lista fixa de janeiro, fevereiro, marco, abril, maio, junho, julho, agosto, setembro, outubro, novembro e dezembro, seguida de hífen e ano de quatro dígitos de 0001 a 9999. Sem acentos ou maiúsculas. Exibir “Março” na interface e usar `marco-2027` na URL.
- Gerar o slug na leitura. A unicidade de (cenario_id, competencia) evita duplicação. Manter a competência imutável após criar o ciclo. Slug ou UUID inválido, inclusive chave numérica, retorna 400. Referência válida sem recurso acessível retorna 404.

### Autorização e privacidade

O filtro valida o JWT e resolve sub como UUID público da conta. Rejeitar conta inexistente com 401. O serviço recebe o titular resolvido pelo servidor. Restringir a busca de ciclos por titular, cenário e competência na própria consulta. Para outros objetos, filtrar por UUID público e titular diretamente ou pelas relações. Verificar também as referências recebidas no corpo.

Usar DTOs explícitos. Nunca expor PKs ou FKs internas no JWT, JSON, URLs, cabeçalho Location ou mensagens de erro. Responder com Cache-Control: no-store em recursos financeiros. A mesma URL pode representar dados diferentes para duas contas. Se houver cache interno, incluir titular, cenário e competência na chave dos resumos.

## Consequências e testes

- Duas contas consultam o mesmo slug e recebem seus próprios resultados. O cenário principal e uma simulação permanecem separados.
- Um UUID válido de outra conta retorna 404, inclusive em um vínculo no corpo. Uma requisição sem token recebe 401 antes da resolução do slug.
- Verificar os doze meses nos dois sentidos e rejeitar `13`, `março-2027` e `janeiro-27`. Renomear um objetivo preserva seu endereço.
- Validar que o JSON de resposta, os erros e o token não incluem identificadores internos. A proposta oculta chaves internas, sem criptografar saldos ou tornar o JWT confidencial.

## Referências

[UUIDv4 no RFC 9562](https://www.rfc-editor.org/rfc/rfc9562.html#section-5.4) · [Estrutura de Snowflake no Discord](https://docs.discord.com/developers/reference#snowflakes) · [OWASP sobre autorização de objetos](https://cheatsheetseries.owasp.org/cheatsheets/Insecure_Direct_Object_Reference_Prevention_Cheat_Sheet.html)
