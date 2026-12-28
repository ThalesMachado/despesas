# Plano do projeto Despesas

## Ponto de partida

O backend usa Kotlin, Spring Boot e Spring Data JPA. A conexão com PostgreSQL está configurada e há um teste de inicialização com H2. Ainda não há endpoints de despesas.

## Próximos passos propostos

- [ ] Definir quem vai usar o sistema e qual problema a primeira versão deve resolver.
- [ ] Descrever um exemplo real de uso e o resultado esperado.
- [ ] Definir os dados obrigatórios e as regras de validação para esse exemplo.
- [ ] Planejar como criar e atualizar as tabelas. Hoje o Hibernate apenas valida o esquema.
- [ ] Implementar o primeiro fluxo e testar o caso de sucesso e os erros de validação.
- [ ] Documentar como reproduzir o fluxo localmente.

Uma possibilidade para o primeiro fluxo é cadastrar uma despesa e consultá-la depois. O escopo ainda está em aberto.

## Acompanhamento

Atualize a lista conforme o escopo evoluir. Quando uma decisão de arquitetura afetar o plano, inclua no item correspondente um link para o [registro da decisão](adr/README.md).

## Banco de dados

- [Modelo proposto a partir da planilha de 2027](banco-de-dados.md)
- [ ] Resolver as questões do modelo e validar os cálculos antes das migrações.

- [Regras observadas na planilha e conferências para a migração](regras-planilha.md)
