# 0012 — Histórico de logins por conta

2026-12-27 · Aceita

## Contexto

O titular precisa reconhecer acessos anteriores mesmo depois de trocar de dispositivo ou de fuso. O campo ultimo_login_em preserva apenas o instante mais recente.

## Alternativas

Sobrescrever o último acesso perde o histórico. Registrar cada requisição autenticada confundiria uso do JWT com novos logins e multiplicaria a coleta de dados.

## Decisão

Criar um evento em HISTORICO_LOGIN por autenticação bem-sucedida em POST /api/v1/auth/login. Após validar conta e senha, preparar o token, gravar o evento e atualizar credencial.ultimo_login_em na mesma transação, conservando o maior instante em acessos concorrentes. Entregar o token somente após o commit. Falha de gravação impede a entrega. Tentativas recusadas e chamadas com Bearer não geram eventos nesta tabela.

| Campo | Origem e tratamento |
|---|---|
| login_em | Relógio do servidor, Instant em UTC, emitido em ISO 8601 com Z |
| dispositivo | Resumo de navegador e sistema a partir de User-Agent, limitado a 160 caracteres. Usar “Desconhecido” se ausente ou ilegível. Não guardar o cabeçalho bruto. |
| ip | Endereço IPv4 ou IPv6 observado pelo servidor, armazenado como INET de host, sem porta |
| fuso_horario | Identificador IANA do dispositivo enviado pelo frontend em fusoHorario no JSON do login. Se ausente ou inválido, copiar o fuso da conta. |
| origem_fuso | DISPOSITIVO ou CONTA conforme a fonte usada. Preservar o valor histórico mesmo se a preferência mudar. |

O IP vem da conexão direta por padrão. Ignorar X-Forwarded-For de pares não confiáveis. Atrás de proxy configurado, exigir que a borda saneie o cabeçalho e percorrer a cadeia da direita para a esquerda, pulando somente proxies confiáveis. Se a cadeia não permitir resolução válida, usar o endereço da conexão. Registrar apenas um endereço. IP, dispositivo e fuso são pistas para reconhecimento, sem valor de prova de identidade ou localização.

## Consequências

Expor leitura paginada em GET /api/v1/me/logins somente para a conta autenticada. Não incluir senha, token, cookies, e-mail, identificadores internos ou cabeçalhos brutos. Sem edição pelo cliente. Definir o prazo de retenção e a rotina de expurgo antes de habilitar a coleta em produção.

## Referências

[MDN sobre proxies confiáveis](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/X-Forwarded-For) · [User-Agent](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/User-Agent) · [Tipos de rede do PostgreSQL](https://www.postgresql.org/docs/current/datatype-net-types.html)

## Retenção proposta para a implantação

Revisar os prazos antes de ativar o expurgo. Como ponto de partida, manter 90 dias de histórico de acesso e 24 horas de respostas de idempotência após a conclusão. São parâmetros operacionais sugeridos, sem exclusão automática nas migrations. Executar a limpeza diária por lotes, sem remover operações em andamento. Após o vencimento, conferir o resultado antes de reenviar um comando financeiro. O histórico de transições e os lançamentos financeiros ficam fora dessa limpeza.
