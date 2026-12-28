# 0003 — Migrações com Flyway

2026-12-27 · Aceita

## Contexto

O Hibernate já valida o esquema. Precisamos reproduzir o banco em desenvolvimento, testes e produção.

## Alternativas

A geração automática pelo ORM dificulta revisar mudanças. Liquibase também permite versionamento, mas preferimos SQL PostgreSQL direto.

## Decisão

Usar Flyway com SQL versionado em `src/main/resources/db/migration`. Incluir o suporte PostgreSQL compatível com a versão gerenciada pelo Spring Boot. Manter ddl-auto=validate. Executar Flyway antes da validação JPA. Nunca editar versão aplicada. Corrigir por nova versão.

## Consequências

Testar banco vazio, atualização da versão anterior e segunda inicialização sem mudanças em PostgreSQL via Testcontainers. Adaptar o teste H2 antes da primeira migração específica do PostgreSQL. Validar constraints com casos negativos. Ver [ordem planejada](../plano.md).
