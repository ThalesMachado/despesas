# 0010 — Identidade, credencial e preferências

2026-12-27 · Aceita

## Contexto

O frontend precisa editar o perfil e personalizar o orçamento sem receber dados internos da autenticação.

## Alternativas

Uma tabela única simplifica a leitura inicial, mas mistura dados com permissões e ritmos de atualização diferentes. Três tabelas permitem consultar o perfil sem carregar o hash da senha.

## Decisão

Usar as três tabelas do [modelo](../banco-de-dados.md). USUARIO mantém a identidade. CREDENCIAL e PREFERENCIA_USUARIO usam usuario_id como chave primária e estrangeira, sem UUID próprio. Criar as três linhas e o cenário principal na mesma transação de provisionamento. Bloquear remoção independente das linhas filhas. A chave compartilhada limita cada relação a uma linha. A transação garante a criação de ambas.

- Exigir nome preenchido. Sobrenome, nome de exibição, slug e avatar são opcionais. Na ausência de nome de exibição, usar o nome. Aceitar apenas URL HTTPS para o avatar.
- O slug pode mudar. Normalizar para minúsculas e aceitar até 50 caracteres no formato `^[a-z0-9]+(-[a-z0-9]+)*$`. Converter vazio em NULL. Exigir unicidade global quando preenchido. Manter o UUID como sub e o acesso pelo [perfil autenticado](../autenticacao.md). Nenhum perfil é público.
- Manter o e-mail informado e uma versão única normalizada por remoção de espaços externos e conversão para minúsculas sem dependência de idioma. Usar o mesmo procedimento no login. Guardar apenas o hash da senha. Registrar a última autenticação bem-sucedida, a verificação de e-mail quando ocorrer e a última definição de senha.
- Status inicial ATIVO. Conta BLOQUEADA ou INATIVA não pode entrar nem usar a API. Conferir o estado ao resolver o titular. As preferências seguem os ADRs [0009](0009-tempo.md) e [0011](0011-localizacao.md).

## Consequências

Usar DTOs separados e autorizar somente os campos editáveis de cada operação. Testar rollback integral em conflito de e-mail ou slug, duas contas sem slug, alteração do slug sem mudar o UUID e rejeição de tentativas de editar status ou titular.
