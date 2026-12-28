# 0001 — Autenticação do frontend com JWT

2026-12-27 · Aceita

## Contexto

O primeiro uso é pessoal. Um frontend web precisa consultar e alterar dados financeiros de uma conta até expirar a autorização. Ainda não há mecanismo de login no código.

## Alternativas

- Sessão no servidor com cookie HttpOnly. Facilita a revogação imediata e mantém a credencial fora do JavaScript. Exige proteção contra CSRF e gestão de sessões. É uma boa alternativa se o único cliente for web na mesma origem.
- JWT de curta duração no cabeçalho Authorization. Permite validar cada chamada sem sessão HTTP e atende ao fluxo solicitado. O navegador precisa proteger o token e a saída local não revoga cópias.
- Provedor externo via OpenID Connect. Pode assumir login, recuperação de conta e segundo fator. Introduz uma integração adicional.

## Decisão

Começar com login local por e-mail e senha, uma conta provisionada de forma privada e JWT de acesso por 15 minutos. Prazo configurável e absoluto. A atividade não prolonga a validade. Pedir novo login ao expirar. Sem renovação automática, cadastro público ou papéis administrativos na primeira versão.

Usar Spring Security para autenticar a senha, emitir o token com JwtEncoder e validar chamadas com OAuth2 Resource Server. Consultar a credencial pelo e-mail normalizado e verificar o status da conta conforme o [ADR 0010](0010-conta.md). Aplicar a [política de rotas e titularidade](../autenticacao.md) também a consultas agregadas.

## Consequências

O frontend mantém o token em memória. Recarregar a página ou sair exige novo login. Um token copiado pode continuar válido até expirar. Se a experiência exigir persistência ou revogação imediata, reavaliar sessões ou renovação com rotação antes de ampliar o prazo. Proteger a aplicação contra XSS continua necessário.
