# Registros de decisões de arquitetura (ADRs)

As migrations implementam parte destas decisões. Os endpoints permanecem planejados.

- [0001 — Autenticação do frontend com JWT](0001-autenticacao-jwt.md)
- [0002 — Identificadores públicos e competência YYYY-MM](0002-identificadores-publicos.md)
- [0003 — Migrações com Flyway](0003-migracoes.md)
- [0004 — Previsão e realização financeira](0004-planejado-realizado.md)
- [0005 — Recorrências e geração de ciclos](0005-recorrencias.md)
- [0006 — Fechamento e histórico mensal](0006-fechamento.md)
- [0007 — Simulações com base congelada](0007-simulacoes.md)
- [0008 — Integridade e isolamento por titular](0008-isolamento.md)
- [0009 — UTC, fuso da conta e datas financeiras](0009-tempo.md)
- [0010 — Identidade, credencial e preferências](0010-conta.md)
- [0011 — Idioma, moeda e preferências de apresentação](0011-localizacao.md)
- [0012 — Histórico de logins por conta](0012-historico-login.md)
- [0013 — Integridade transacional do orçamento](0013-integridade-orcamento.md)

Crie um ADR quando uma escolha técnica tiver consequências duradouras ou for difícil de reverter. Registre o motivo enquanto as alternativas ainda estiverem claras.

Use nomes como `0001-titulo-da-decisao.md` e adicione aqui um link para cada registro. Se uma decisão mudar, preserve o registro anterior e indique qual ADR o substituiu.

## Modelo

```markdown
# NNNN — Título da decisão

Data em formato AAAA-MM-DD
Estado — Proposta, aceita, rejeitada ou substituída

## Contexto
Qual problema precisamos resolver? Quais restrições importam?

## Alternativas
Quais opções consideramos e quais são suas vantagens e limitações?

## Decisão
O que escolhemos e por quê?

## Consequências
O que fica mais simples? Quais custos, riscos ou tarefas assumimos?
```
