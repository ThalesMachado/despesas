# despesas

Backend base built with Kotlin, Spring Boot, and PostgreSQL.

## Requirements

- Java 17
- Maven 3.6.3 or later
- PostgreSQL

Create a PostgreSQL database named `despesas` and configure the connection using
environment variables. The defaults are shown below; set `DB_PASSWORD` to the
password for your PostgreSQL user.

```sh
export DB_URL=jdbc:postgresql://localhost:5432/despesas
export DB_USERNAME=postgres
export DB_PASSWORD='your-password'
mvn spring-boot:run
```

The application listens on port 8080 by default. Hibernate validates the schema
on startup and does not create or modify database tables.

Run the application context test with:

```sh
mvn test
```

The test uses an in-memory database and does not require PostgreSQL.

## Documentation

The architecture decisions describe the planned API. Flyway and the endpoints have not been implemented yet.

- [Modelo de dados](docs/banco-de-dados.md)
- [Plano do projeto](docs/plano.md)
- [Decisões de arquitetura](docs/adr/README.md)
- [Regras da planilha de 2027](docs/regras-planilha.md)
- [Planejamento mensal e objetivos de investimento](docs/objetivos.md)
- [Autenticação e rotas protegidas](docs/autenticacao.md)
