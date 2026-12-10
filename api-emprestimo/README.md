# API de Empréstimo de Equipamentos — versão corrigida

API REST em **Spring Boot 4.1.1 + Spring Data JPA + MySQL 8**, com autenticação
de administrador e usuário comum, interface web simples em `src/main/resources/static`
e testes de integração automatizados.

---

## 1. O que estava errado e o que foi corrigido

| # | Problema encontrado | Correção aplicada |
|---|---------------------|-------------------|
| 1 | **A API não subia no MySQL**: `ddl-auto=validate` sem o schema criado e sem o script `minha_api.sql` no projeto. | Script `minha_api.sql` criado com todas as tabelas/FKs. Padrão `DB_DDL_AUTO=update` (cria/ajusta sozinho); `validate` funciona depois de rodar o script. |
| 2 | **Autenticação ignorava o banco**: `SecurityConfig` usava `InMemoryUserDetailsManager` com senhas `{noop}`. | `UserDetailsService` agora consulta a tabela `usuarios` e valida **BCrypt**. Usuários iniciais são gravados no banco com hash. |
| 3 | **Senhas em texto puro** na entidade `Usuario`. | `PasswordEncoder` (`DelegatingPasswordEncoder`) + gravação `{bcrypt}$2a$...`. Senhas antigas em texto puro continuam aceitas para migração. |
| 4 | **Repositórios vazios**: controllers carregavam tudo e filtravam em memória; risco de `LazyInitializationException`. | Consultas derivadas/`@Query` com `@EntityGraph` (empréstimos por matrícula, atrasados, busca com relações) e `spring.jpa.open-in-view=false`. |
| 5 | **`Pessoa.id` era enviado pelo cliente** (`Date.now()` no JavaScript), sem geração no servidor. | ID gerado no servidor (UUID) em `@PrePersist`; o front-end não envia mais `id`. |
| 6 | **Empréstimo não encontrava a pessoa**: a tela enviava **matrícula**, mas o controller buscava por `pessoaId`. | O DTO aceita `matricula` **ou** `pessoaId`; a matrícula é o caminho usado pela interface. |
| 7 | **Códigos HTTP errados**: `POST` devolvia `200`, erros de validação viravam `500`, sem `Location`, conflitos sem `409`. | `201 Created` + `Location`, `204` no delete, `400/403/404/409` tratados por `@RestControllerAdvice`, Bean Validation com detalhes por campo. |
| 8 | **Regras de empréstimo incompletas**: data de devolução anterior ao empréstimo era aceita, reabertura de devolução quebrava o estoque, usuário podia emprestar para qualquer pessoa. | Validação de datas, bloqueio de equipamento já emprestado, empréstimo exclusivo do usuário para a própria matrícula, devolução idempotente (`409` na repetição) e liberação do equipamento. |
| 9 | **Exclusões quebravam a integridade**: dava para excluir equipamento/pessoa com histórico. | `409 Conflict` com mensagem clara quando existe empréstimo/usuário vinculado. |
| 10 | **Concorrência**: duas requisições simultâneas podiam emprestar o mesmo equipamento. | `@Lock(PESSIMISTIC_WRITE)` na busca do equipamento durante a criação do empréstimo. |
| 11 | **Front-end frágil**: IDs de pessoa sem aspas no `onclick`, erros silenciosos, `PUT` com corpo incompleto, sem logout. | `script.js` reescrito com helper `api()`, escape de HTML/JS, tratamento de erro do backend, `PATCH .../devolucao`, logout e preenchimento automático da matrícula. |
| 12 | **Sem testes**. | 25 testes de integração (H2 em modo MySQL) cobrindo login, perfis, CRUD e regras de empréstimo — todos passando. |

---

## 2. Requisitos

- Java 17 ou superior (testado com Java 21)
- MySQL 8 (testado com MySQL 8.0.43)
- Maven (use o `mvnw` incluído) ou IDE com suporte a Maven

---

## 3. Como executar

### 3.1. Banco de dados

Opção A — deixar o Hibernate criar/ajustar (padrão):

```properties
spring.jpa.hibernate.ddl-auto=update
```

O `application.properties` já usa
`jdbc:mysql://localhost:3306/minha_api?createDatabaseIfNotExist=true&...`,
então basta o MySQL estar no ar e o usuário ter permissão de criar o banco.

Opção B — criar o schema manualmente (recomendado para entregar):

```bash
mysql -u root -p < minha_api.sql
```

Depois, se quiser o modo estrito:

```bash
DB_DDL_AUTO=validate
```

### 3.2. Variáveis de ambiente

| Variável | Padrão | Para que serve |
|----------|--------|----------------|
| `DB_URL` | `jdbc:mysql://localhost:3306/minha_api?...` | URL JDBC completa |
| `DB_USERNAME` | `root` | Usuário do MySQL |
| `DB_PASSWORD` | *(vazio)* | Senha do MySQL — **não coloque no Git** |
| `DB_DDL_AUTO` | `update` | `update`, `validate`, `create-drop`, `none` |
| `DB_SHOW_SQL` | `false` | Mostra o SQL gerado |
| `PORT` | `8080` | Porta HTTP |
| `APP_SEED` | `true` | Cria usuários/dados de demonstração |
| `APP_SEED_ADMIN_USER` / `APP_SEED_ADMIN_PASSWORD` | `admin` / `admin123` | Credenciais iniciais do administrador |
| `APP_SEED_USER_USER` / `APP_SEED_USER_PASSWORD` | `usuario` / `usuario123` | Credenciais iniciais do usuário comum |
| `APP_SEED_USER_MATRICULA` | `2024001` | Matrícula vinculada ao usuário comum |

Exemplo (Linux/macOS):

```bash
export DB_PASSWORD='sua_senha'
export DB_DDL_AUTO=validate
./mvnw spring-boot:run
```

Exemplo (Windows PowerShell):

```powershell
$env:DB_PASSWORD="sua_senha"
$env:DB_DDL_AUTO="validate"
.\mvnw.cmd spring-boot:run
```

Acesse **http://localhost:8080** → redireciona para a tela de login.

### 3.3. Usuários criados na primeira execução

| Usuário | Senha | Perfil | Matrícula |
|---------|-------|--------|-----------|
| `admin` | `admin123` | ADMIN | — |
| `usuario` | `usuario123` | USUARIO | `2024001` (pessoa "Aluno Exemplo") |

> Troque essas senhas (variáveis `APP_SEED_*`) e use `APP_SEED=false` em produção.
> Para gerar um novo hash BCrypt, use o `PasswordEncoder` da aplicação ou
> `htpasswd -bnBC 10 "" suaSenha`.

---

## 4. API REST

Base: `http://localhost:8080`. Todas as respostas são JSON (exceto a interface web).

### 4.1. Autenticação e sessão

| Método | Rota | Acesso | Descrição |
|--------|------|--------|-----------|
| `POST` | `/login` | público | Form login (`username`, `password`), cria a sessão |
| `POST` | `/logout` | autenticado | Encerra a sessão |
| `GET` | `/usuario-atual` | autenticado | `{usuario, perfil, matricula}` |

Sem sessão: navegador é redirecionado para `/login.html`; chamadas com
`Accept: application/json` recebem **401** JSON.

### 4.2. Usuários (somente ADMIN)

| Método | Rota | Acesso | Sucesso | Descrição |
|--------|------|--------|---------|-----------|
| `GET` | `/usuarios` | ADMIN | 200 | Lista usuários sem expor senhas |
| `POST` | `/usuarios` | ADMIN | 201 | Cria uma conta de acesso |

Exemplo de cadastro de usuário comum (a matrícula deve pertencer a uma pessoa já cadastrada):

```json
{
  "nomeUsuario": "maria",
  "senha": "senhaSegura123",
  "perfil": "USUARIO",
  "matricula": "2024003"
}
```

Para criar um administrador, use `"perfil": "ADMIN"`; a matrícula pode ser `null` ou omitida. As senhas são armazenadas com BCrypt. Na interface web, entre como administrador e use a seção **Gerenciar usuários**.

### 4.3. Pessoas

| Método | Rota | Acesso | Sucesso | Erros |
|--------|------|--------|---------|-------|
| `GET` | `/pessoas` | autenticado | 200 | 401 |
| `GET` | `/pessoas/{id}` | autenticado | 200 | 401, 404 |
| `POST` | `/pessoas` | ADMIN | 201 + `Location` | 400, 401, 403, 409 |
| `PUT` | `/pessoas/{id}` | ADMIN | 200 | 400, 401, 403, 404, 409 |
| `DELETE` | `/pessoas/{id}` | ADMIN | 204 | 401, 403, 404, 409 (tem empréstimo/usuário) |

```json
{ "nome": "Maria Silva", "matricula": "2024003", "email": "maria@escola.edu.br" }
```

O `id` é um UUID gerado pelo servidor e **não** deve ser enviado.

### 4.4. Equipamentos

| Método | Rota | Acesso | Sucesso | Erros |
|--------|------|--------|---------|-------|
| `GET` | `/equipamentos` | autenticado | 200 | 401 |
| `GET` | `/equipamentos?disponiveis=true` | autenticado | 200 | 401 |
| `GET` | `/equipamentos/{id}` | autenticado | 200 | 401, 404 |
| `POST` | `/equipamentos` | ADMIN | 201 + `Location` | 400, 401, 403 |
| `PUT` | `/equipamentos/{id}` | ADMIN | 200 | 400, 401, 403, 404, 409 |
| `DELETE` | `/equipamentos/{id}` | ADMIN | 204 | 401, 403, 404, 409 (histórico/ativo) |

```json
{ "nome": "Notebook Dell", "tipo": "Notebook", "disponivel": true }
```

### 4.5. Empréstimos

| Método | Rota | Acesso | Sucesso | Erros |
|--------|------|--------|---------|-------|
| `GET` | `/emprestimos` | ADMIN | 200 | 401, 403 |
| `GET` | `/emprestimos/meus` | autenticado | 200 | 401, 403 (sem matrícula) |
| `GET` | `/emprestimos/atrasados` | autenticado | 200 | 401, 403 |
| `GET` | `/emprestimos/{id}` | autenticado (dono ou ADMIN) | 200 | 401, 403, 404 |
| `POST` | `/emprestimos` | autenticado | 201 + `Location` | 400, 401, 403, 404, 409 |
| `PUT` | `/emprestimos/{id}` | ADMIN | 200 | 400, 401, 403, 404, 409 |
| `PATCH` | `/emprestimos/{id}/devolucao` | dono ou ADMIN | 200 | 401, 403, 404, 409 |
| `DELETE` | `/emprestimos/{id}` | ADMIN | 204 | 401, 403, 404 |

Corpo do `POST` (matrícula **ou** `pessoaId`):

```json
{
  "equipamentoId": 1,
  "matricula": "2024001",
  "dataEmprestimo": "2026-12-01",
  "prazoDevolucao": "2026-12-10"
}
```

Resposta:

```json
{
  "id": 1,
  "equipamentoId": 1,
  "equipamentoNome": "Notebook Dell Latitude",
  "pessoaId": "5e18…",
  "pessoaNome": "Aluno Exemplo",
  "matricula": "2024001",
  "dataEmprestimo": "2026-12-01",
  "prazoDevolucao": "2026-12-10",
  "devolvido": false,
  "atrasado": false
}
```

### 4.6. Formato de erro

```json
{
  "timestamp": "2026-12-01T19:20:00",
  "status": 400,
  "erro": "Bad Request",
  "mensagem": "Dados inválidos.",
  "campos": { "email": "informe um e-mail válido" },
  "caminho": "/pessoas"
}
```

---

## 5. Regras de empréstimo implementadas

1. Só é possível emprestar equipamento **disponível** (`409` se não estiver).
2. O equipamento fica **indisponível** ao criar o empréstimo e **volta a ficar disponível** na devolução ou exclusão do empréstimo.
3. A **data do empréstimo não pode estar no futuro** e o **prazo não pode ser anterior** à data do empréstimo (`400`).
4. Usuário comum só empresta para a **própria matrícula** (`403` para outra pessoa).
5. Usuário comum vê apenas os **próprios** empréstimos; o administrador vê todos.
6. **Não pode haver dois empréstimos ativos** do mesmo equipamento para a mesma pessoa (`409`) nem para pessoas diferentes (equipamento fica indisponível).
7. Registrar devolução duas vezes retorna `409`; o empréstimo não pode ser reaberto se o equipamento já estiver emprestado em outro empréstimo ativo.
8. Não é permitido **trocar o equipamento** de um empréstimo existente (`400`).
9. Não é possível excluir equipamento com **empréstimo ativo** ou **histórico**, nem pessoa com empréstimos/usuário vinculado (`409`).

---

## 6. Estrutura do projeto

```
src/main/java/com/emprestimodeequipamentos/api/
├── ApiApplication.java
├── config/
│   ├── SecurityConfig.java            # autenticação no MySQL + regras por perfil
│   ├── DataInitializer.java           # usuários/dados iniciais (BCrypt)
│   ├── RestAuthenticationEntryPoint.java
│   └── RestAccessDeniedHandler.java
├── controller/                        # Emprestimo, Equipamento, Pessoa, Usuario
├── dto/                               # requests validados + responses
├── exception/                         # exceções de domínio + handler global
├── model/                             # entidades JPA
├── repository/                        # Spring Data JPA
└── service/                           # regras de negócio e transações

src/main/resources/
├── application.properties
└── static/                            # index.html, login.html, script.js, style.css

src/test/java/...                      # 25 testes de integração
minha_api.sql                          # schema MySQL
```

---

## 7. Testes

```bash
./mvnw test
```

Os testes usam **H2 em modo MySQL** (`src/test/resources/application-test.properties`),
então **não precisam de um MySQL rodando**. Resultado esperado:

```
Tests run: 25, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Validação manual também executada contra **MySQL 8.0.43 real** com
`DB_DDL_AUTO=validate`: criação, empréstimo, devolução, perfis e persistência
após reiniciar a aplicação.

---

## 8. Problemas comuns

**`Communications link failure` / `Access denied for user`**
→ MySQL desligado, porta errada, senha errada ou `DB_PASSWORD` não definida.

**`Table 'minha_api.pessoas' doesn't exist`**
→ Rode `minha_api.sql` ou use `DB_DDL_AUTO=update` na primeira execução.

**`Schema-validation: missing column/table`**
→ O banco tem um schema antigo. Use `DB_DDL_AUTO=update` uma vez ou recrie o banco com `minha_api.sql`.

**Login sempre inválido**
→ Confirme que `APP_SEED=true` na primeira execução e que o usuário existe:
`SELECT nome_usuario, perfil FROM usuarios;`
Se a senha foi trocada no banco sem hash, ela será tratada como texto puro;
gere um hash BCrypt para produção.

**Porta 8080 ocupada**
→ `PORT=8090 ./mvnw spring-boot:run`.

---

## 9. Segurança — antes de publicar

- Troque as senhas padrão e use `APP_SEED=false`.
- Nunca versione `DB_PASSWORD`; use variáveis de ambiente/segredos da IDE.
- CSRF está desabilitado porque o front-end usa `fetch` na mesma sessão.
  Se a API for consumida por terceiros, habilite CSRF ou migre para token (JWT).
- Sirva em HTTPS e restrinja o usuário do MySQL ao necessário.


### Cadastro de pessoa com acesso ao sistema

Na tela administrativa, o formulário **Adicionar pessoa** agora recebe também nome de usuário e senha. Ao enviar, a API usa `POST /pessoas/com-acesso` para criar a pessoa e sua conta de perfil `USUARIO`, vinculadas pela matrícula, na mesma transação. A senha é armazenada com `PasswordEncoder` (BCrypt/DelegatingPasswordEncoder), nunca em texto puro. O cadastro é exclusivo de administrador.
