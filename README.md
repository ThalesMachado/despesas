# despesas

Backend base built with Kotlin, Spring Boot, and PostgreSQL.

## Requirements

- Java 17
- Maven 3.6.3 or later
- PostgreSQL 16 for local development
- Docker running for integration tests

Create a PostgreSQL database named `despesas` and configure the connection using
environment variables. The defaults are shown below; set `DB_PASSWORD` to the
password for your PostgreSQL user.

```sh
export DB_URL=jdbc:postgresql://localhost:5432/despesas
export DB_USERNAME=postgres
export DB_PASSWORD='your-password'
mvn spring-boot:run
```

The application listens on port 8080. Flyway runs versioned SQL from
`src/main/resources/db/migration` before Hibernate validates the schema.
Use an empty development database on first startup. Migration V6 uses
PostgreSQL’s btree_gist extension. Allow the migration role to create it
or have it installed in the public schema before running Flyway. Automatic baselining
is disabled. PostgreSQL connections and Hibernate use UTC.

## Integration tests

Start Docker Desktop (or a compatible Docker engine) and run:

```sh
mvn clean verify
```

Testcontainers starts PostgreSQL 16 on a random port. Spring Boot supplies
the connection through `@ServiceConnection`. No local database or DB_*
variables are required for tests. The first run may download container images.

The script in `src/test/resources/flyway-smoke` runs only in a separate
test schema. Integration tests also exercise upgrades through V14, rollback,
account constraints and cross-account scenario references.

## Documentation

The architecture decisions describe the planned API. Flyway is configured. V1–V14 cover accounts, scenarios, monthly planning, financial movements, goals and contributions. API endpoints are still pending.

- [Contrato OpenAPI 3.1](docs/openapi.yaml)
- [Modelo de dados](docs/banco-de-dados.md)
- [Plano do projeto](docs/plano.md)
- [Decisões de arquitetura](docs/adr/README.md)
- [Regras da planilha de 2027](docs/regras-planilha.md)
- [Planejamento mensal e objetivos de investimento](docs/objetivos.md)
- [Autenticação e rotas protegidas](docs/autenticacao.md)
