# Integração com o MySQL `minha_api`

## Configuração atual

`src/main/resources/application.properties`:

```properties
spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/minha_api?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Sao_Paulo&characterEncoding=UTF-8}
spring.datasource.username=${DB_USERNAME:root}
spring.datasource.password=${DB_PASSWORD:}
spring.jpa.hibernate.ddl-auto=${DB_DDL_AUTO:update}
spring.jpa.open-in-view=false
```

A senha **não** fica no Git: informe `DB_PASSWORD` (e, se precisar,
`DB_USERNAME` e `DB_URL`) nas variáveis de ambiente ou na configuração de
execução da IDE.

## Schema

O arquivo `minha_api.sql` cria o banco e as quatro tabelas com as chaves
estrangeiras:

- `pessoas` (id UUID em `VARCHAR(50)`, matrícula única)
- `equipamentos`
- `usuarios` (FK opcional para `pessoas.matricula`)
- `emprestimos` (FK para `equipamentos` e `pessoas`, mais índices)

Para o modo estrito, rode o script e use:

```bash
DB_DDL_AUTO=validate ./mvnw spring-boot:run
```

## Entidades e repositórios

- `Pessoa`, `Equipamento`, `Usuario` e `Emprestimo` são entidades JPA mapeadas
  nas tabelas acima; `Pessoa.id` é gerado no servidor (UUID).
- `PessoaRepository`: busca por matrícula e verificação de duplicidade.
- `EquipamentoRepository`: listagem de disponíveis e busca com
  `PESSIMISTIC_WRITE` para evitar empréstimo duplicado em concorrência.
- `UsuarioRepository`: busca por nome de usuário (usada na autenticação).
- `EmprestimoRepository`: listagens por matrícula/atrasados com `@EntityGraph`,
  contagens de vínculo e verificação de empréstimo ativo.

## Autenticação

Os usuários `admin` (ADMIN) e `usuario` (USUARIO, matrícula `2024001`) são
criados na primeira execução com senha **BCrypt** (`APP_SEED=true`). A
autenticação do Spring Security consulta a tabela `usuarios` — não há mais
usuários fixos em memória.

## Migração de dados antigos

- IDs numéricos antigos em `pessoas` continuam válidos (a coluna é texto).
- Senhas antigas em texto puro continuam funcionando no login; ao redefinir,
  grave sempre o hash BCrypt gerado pela aplicação.
- Empréstimos antigos com `devolvido = 1` não bloqueiam a exclusão do
  equipamento? **Bloqueiam**, pois o histórico é preservado por integridade
  referencial. Marque o equipamento como indisponível em vez de excluí-lo.
