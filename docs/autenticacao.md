# Login e autorização da API

Contrato definido no [ADR 0001](adr/0001-autenticacao-jwt.md). As rotas abaixo ainda não estão implementadas.

## Contrato com o frontend

```mermaid
sequenceDiagram
    participant F as Frontend
    participant S as Spring Security
    participant A as API
    F->>S: POST /api/v1/auth/login com email e senha
    S->>A: Encaminhar ao serviço de login
    A->>S: Autenticar credenciais
    S-->>A: Titular autenticado
    A->>A: Registrar login e atualizar último acesso
    A-->>F: 200 com access_token e expires_in
    F->>S: GET /api/v1/ciclos com Bearer JWT
    alt JWT válido e rota permitida
        S->>A: Identidade autenticada
        A-->>F: 200 com ciclos do titular
    else Token ausente, inválido ou expirado
        S-->>F: 401
    end
```

1. Em HTTPS, enviar JSON com `email` e `senha` para o login, sem Bearer. Responder com `Cache-Control: no-store` e JSON contendo `access_token`, `token_type` igual a `Bearer` e `expires_in` em segundos (900 inicialmente). Erros de credenciais retornam 401 genérico. Limitar tentativas por conta e IP, com 429 quando excedido.
2. Guardar o token apenas em memória e enviar `Authorization: Bearer <token>` nas chamadas à origem da API. Nunca colocar em URL, logs ou armazenamento persistente do navegador.
3. Ao expirar ou receber 401 em chamada protegida, limpar token e dados financeiros em cache, preservar apenas a rota de retorno e solicitar login. Não repetir gravações automaticamente. Em 403, manter a sessão e informar acesso negado.
4. Sair limpa o estado local. Sem refresh token ou endpoint de logout na primeira versão. Nenhuma dessas ações invalida uma cópia já emitida.

## Middleware no Spring

Adicionar os starters Spring Boot Security e OAuth2 Resource Server e a dependência de teste spring-security-test. Configurar uma SecurityFilterChain que cubra toda a aplicação.

1. **Origem.** Preferir mesma origem. Se o frontend estiver separado, processar CORS antes da autenticação. Permitir apenas origens explícitas por ambiente, métodos mapeados e cabeçalhos Authorization, Content-Type e Idempotency-Key. Responder ao preflight permitido sem JWT. CORS não concede acesso aos dados.
2. **Login.** Usar AuthenticationManager com DaoAuthenticationProvider, UserDetailsService e PasswordEncoder adaptativo. Persistir apenas o hash da senha. Provisionar a conta inicial fora da API pública, sem senha padrão no repositório.
3. **Emissão.** Assinar com JwtEncoder usando RS256 e chave privada externa ao código. Exigir emissor (iss), audiência da API (aud), UUID público da conta (sub), emissão (iat) e expiração (exp). Não incluir informações financeiras. Separar chaves por ambiente.
4. **Validação.** Usar oauth2ResourceServer com JWT, BearerTokenAuthenticationFilter e JwtDecoder. Fixar algoritmo e chave pública confiável. Configurar validadores para exigir as claims acima, conferir emissor, audiência, validade temporal e nbf quando presente. Rejeitar exp ausente ou atingida, com relógios sincronizados e tolerância configurada explicitamente. Extrair o titular do sub validado no SecurityContext.
5. **Política HTTP.** Usar STATELESS, sem formLogin, HTTP Basic ou sessão de navegador. Desabilitar CSRF somente na API que aceita exclusivamente Bearer explícito e não usa credenciais automáticas. Reavaliar antes de introduzir cookies. Aplicar regras por método e caminho, terminando em anyRequest().denyAll(). Retornar JSON, sem redirecionar ao login.
6. **Titularidade.** No serviço e no repositório, restringir pelo titular em toda leitura e gravação, inclusive somas, projeções e cópia de cenários. Nunca aceitar usuario_id do cliente. Recurso inexistente ou de terceiro retorna 404. Em operações com vários IDs, validar todos na mesma transação antes de gravar.

## Contrato do frontend

O [OpenAPI 3.1](openapi.yaml) descreve a API planejada. Para visualizar o contrato, abra o YAML em um editor compatível com OpenAPI 3.1. O arquivo não publica um servidor.

Os exemplos usam JSON com campos em camelCase, exceto a resposta de login. Enviar valores em reais como strings decimais com duas casas, por exemplo `"85.50"`. Usar `version` nas alterações para detectar edições concorrentes. O contrato ainda precisa ser confrontado com os controllers quando forem implementados.

## Matriz de rotas

Prefixo comum `/api/v1`. Somente a primeira linha é pública. Cada expressão entre chaves com alternativas representa uma rota por recurso. Os parâmetros publicId, cartaoPublicId e cenarioPublicId são UUIDv4. O parâmetro competencia segue YYYY-MM. Toda rota iniciada por `/ciclos` também aceita o prefixo `/cenarios/{cenarioPublicId}` com a mesma política. Sem esse prefixo, usar o cenário principal do titular. Ver [ADR 0002](adr/0002-identificadores-publicos.md).

Exemplo de consulta autenticada do resumo mensal — `GET /api/v1/ciclos/2027-01/resumo`.

| Método | Caminho | Regra |
|---|---|---|
| POST | `/auth/login` | Público, com limite de tentativas |
| GET | `/me/logins` | Histórico paginado do titular autenticado |
| GET, PATCH | `/me` | Perfil próprio. Editar nome, sobrenome, nome_exibicao, slug e avatar_url |
| GET, PATCH | `/me/preferencias` | Preferências da conta autenticada |
| PATCH | `/me/senha` | Exigir senha atual e nova senha |
| GET | `/cenarios` | Listar cenários próprios |
| GET, POST | `/{cartoes,categorias,objetivos}` | Listar ou criar para o titular |
| GET, PATCH | `/{cenarios,cartoes,categorias,objetivos}/{publicId}` | Próprio recurso, preservar cenário principal e cadastros em uso |
| GET, POST | `/recorrencias` | Principal ou cenário explícito, com o mesmo prefixo opcional de ciclos |
| GET, PATCH | `/recorrencias/{publicId}` | Editar ou desativar a regra própria para gerações futuras |
| GET, POST | `/ciclos` | Cenário próprio |
| POST | `/cenarios/{cenarioPublicId}/simulacoes` | Copiar apenas dados próprios |
| GET, PATCH | `/ciclos/{competencia}` | Ciclo próprio |
| GET | `/ciclos/{competencia}/{resumo,semanas,faturas}` | Agregados do ciclo próprio |
| GET, POST | `/ciclos/{competencia}/{entradas,despesas,provisoes,parcelamentos,transferencias,aportes}` | Validar ciclo e cada referência |
| GET, PATCH | `/{entradas,despesas,provisoes,parcelamentos}/{publicId}` | Titular via ciclo ou primeiro ciclo, preservar histórico |
| GET | `/transferencias/{publicId}` | Ambos os ciclos do titular no mesmo cenário |
| GET, PUT | `/ciclos/{competencia}/janelas/{cartaoPublicId}` | Ciclo e cartão do titular |
| GET | `/objetivos/{publicId}/{projecao,aportes}` | Meta própria, incluindo cálculo mensal por prazo |
| GET, PATCH | `/aportes/{publicId}` | Ciclo e objetivo próprios. Editar somente valor e data prevista de um aporte planejado |
| GET | `/ciclos/{competencia}/eventos` | Histórico de transições |
| GET | `/ciclos/{competencia}/transferencias/recebidas` | Recebidas. A coleção original lista somente as enviadas |
| GET | `/ciclos/resumo` | Consolidado por período inclusivo de e ate, antes da rota dinâmica de competência |
| GET | `/parcelamentos/{publicId}/parcelas` | Cronograma do titular |
| GET | `/recorrencias/{publicId}/lancamentos` | Entradas ou despesas geradas, com filtros de e ate |
| GET | `/cenarios/{publicId}/comparacao` | Simulação e fotografia inicial por mês. Principal retorna 409 |
| POST | `/aportes/{publicId}/{confirmar,cancelar}` | Apenas planejados. Confirmar somente no cenário principal |
| POST | `/ciclos/{competencia}/{abrir,fechar,reabrir}` | Aplicar [transições e auditoria](adr/0006-fechamento.md) |
| POST | `/{entradas,despesas}/{publicId}/realizar` | Apenas previsões próprias em ciclo aberto do principal |
| POST | `/{entradas,despesas,provisoes,parcelamentos,transferencias}/{publicId}/cancelar` | Preservar histórico e validar todos os ciclos afetados |

### Histórico de login

O frontend pode acrescentar `fusoHorario` ao JSON de login com o resultado de `Intl.DateTimeFormat().resolvedOptions().timeZone`. O servidor determina IP e dispositivo conforme o [ADR 0012](adr/0012-historico-login.md). A preferência da conta não muda durante o login.

`GET /api/v1/me/logins?page=0&size=20` retorna os acessos mais recentes primeiro, com `Cache-Control: no-store`. Filtrar pelo titular antes de paginar. Cada item contém `loginEm`, `dispositivo`, `ip`, `fusoHorario` e `origemFuso`. A interface pode exibir a hora local do acesso usando o fuso gravado no evento.

### Perfil e credencial

Resolver a conta ativa pelo UUID do sub, sem receber ID do cliente. GET /me retorna o UUID público e os campos de perfil. Não serializar a entidade de credencial. Validar os campos permitidos de cada PATCH e preservar valores omitidos. Rejeitar campos alheios ao contrato ou preferências inválidas com 400. Slug já utilizado retorna 409. Ver [regras da conta](adr/0010-conta.md) e [preferências](adr/0011-localizacao.md).

Na troca de senha, verificar a senha atual e atualizar hash e senha_alterada_em atomicamente. Retornar 204 sem corpo. Não registrar senhas no log nem no mecanismo de idempotência. Na primeira versão, trocar a senha não revoga JWTs já emitidos de contas ativas. A interface descarta o token local e solicita login novamente.

### Regras dos comandos

- PATCH em aporte exige versão e ao menos um campo de edição. Confirmação e cancelamento preservam valor e previsão. Não aceitar alteração de vínculo.
- Entradas e despesas novas devem omitir valores desconhecidos. Não enviar null no lugar de valor previsto, valor realizado ou data de realização. A resposta pode trazer campos nulos.
- Validar PATCH com o registro persistido. Para recorrência de saída, exigir categoria e meio. Em crédito, exigir cartão. Cada parcela deve representar pelo menos um centavo. Totais agregados podem exceder a precisão de um item individual.
- Mapear dados inválidos para 400, conflitos de estado e versão para 409 e recursos de outro titular para 404. Não devolver mensagens internas do PostgreSQL.

- `GET /api/v1/ciclos?de=2027-01&ate=2027-12` filtra o intervalo inclusivo. Criar o ciclo com competência imutável e gerar previsões das regras ativas. Ao transferir, informar `competenciaDestino` no mesmo formato e cenário.
- Criar cenários simulados exclusivamente por POST de simulação com `de` e `ate`. O cenário principal nasce com a conta. Alterações em um cenário não mudam o tipo ou a origem.
- Na consulta de projeção e aportes por objetivo, aceitar `?cenarioPublicId={uuid}`. Omitir para o principal. Validar titularidade e limitar o resultado à janela da simulação quando selecionada.
- Exigir `Idempotency-Key` nos POST de domínio financeiro, excluindo login. Repetir a mesma operação com a mesma chave e conteúdo devolve o resultado anterior após verificar titularidade. Mudança de conteúdo com a mesma chave retorna 409. Uma nova tentativa de confirmação com outra chave respeita o estado atual. Em edição concorrente, rejeitar versão desatualizada com 409.
- Não expor DELETE financeiro. Permitir apenas ajustes de previsões editáveis. Não alterar recursos de ciclo fechado por rotas indiretas.

Nenhum acesso público implícito a Swagger, Actuator, console H2 ou novas rotas. A interface pode ocultar ações, mas a API valida cada operação. Conflitos de estado em recurso próprio retornam 409.

## Testes de aceitação

- Testar IPv4 e IPv6, proxy confiável, cabeçalho de origem forjado, ausência de User-Agent e fuso inválido. Verificar isolamento entre contas, rollback e ausência de eventos para login recusado ou reutilização de JWT.
- Login correto emite token. Conta inexistente e senha errada produzem a mesma resposta. Nenhum segredo aparece nos logs.
- Testar com token assinado de teste e relógio controlado antes e no instante de expiração. Rejeitar assinatura inválida, emissor ou audiência incorretos e ausência de exp com 401 e desafio Bearer nas rotas protegidas.
- Com duas contas, verificar listagens, totais e acesso direto. Tentar vincular o ciclo de A ao objetivo de B deve retornar 404 sem alterar nenhum saldo.
- Verificar 403 para rota sem autorização com token válido e 409 ao confirmar aporte já confirmado. Bloquear a confirmação em simulação.
- Verificar preflight de origem permitida e recusa de origem desconhecida. Confirmar que o frontend não repete um POST após novo login.

## Referências técnicas

- [Spring Security 6.5 — validação de JWT](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html)
- [Autorização de requisições](https://docs.spring.io/spring-security/reference/6.5/servlet/authorization/authorize-http-requests.html), [CORS](https://docs.spring.io/spring-security/reference/6.5/servlet/integrations/cors.html) e [senhas](https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/passwords/password-encoder.html)
- [OWASP — segurança em APIs REST](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html)
