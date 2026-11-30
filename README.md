# Jogadores
Cadastrar os jogadores no sistema e fornecer uma interface para que as demais aplicações possam verificar as suas credenciais e autorizações

## Diagrama de classes

![Diagrama de classes v3](Diagrama%20Jogadores%20V3.webp)

[Versão em PDF](Diagrama_Jogadores_v3.pdf)

## Como executar

Local, perfil `dev` (precisa de Java 21; já traz uma chave JWT de desenvolvimento e cria o admin `admin@jogadores.local` / `admin123`):

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Sem o perfil `dev`, defina `JWT_SECRET` (obrigatória) e, se quiser um administrador inicial, `ADMIN_EMAIL` e `ADMIN_SENHA`. `BROKER_URL` é opcional.

Docker:

```
cp .env.example .env   # preencha JWT_SECRET
docker compose up --build
```

A documentação Swagger fica em `http://localhost:8080/swagger-ui.html`. A configuração de segurança deve liberar `/swagger-ui.html`, `/swagger-ui/**` e `/v3/api-docs/**`.

## Eventos publicados

| Tópico | Quando | Campos | Consumidor |
|---|---|---|---|
| `jogador.criado` | Após cadastrar um jogador | `jogadorId`, `nome`, `email`, `dataCriacao` | Distribuição de Cartas |

O evento vai ao Broker por `POST /publicar` (`{"topico": ..., "dados": {...}}`). Se o Broker estiver fora do ar, o erro é registrado em log e o cadastro não é bloqueado.

## Autenticação e autorização

A aplicação utiliza JWT (JSON Web Token) para autenticação
e controle de acesso aos recursos protegidos. As senhas são
armazenadas utilizando BCrypt.

A autenticação é stateless, ou seja, o servidor não mantém
uma sessão HTTP para cada jogador.

### Componentes de segurança

| Componente | Responsabilidade |
|---|---|
| TokenProvider | Define o contrato para manipulação de tokens. |
| JwtTokenProvider | Gera, valida e extrai informações do JWT. |
| DadosToken | Representa os dados extraídos de um token validado. |
| FiltroAutenticacao | Intercepta requisições e identifica o jogador autenticado. |
| AutenticacaoService | Gerencia autenticação, validação e revogação de tokens. |
| AutorizacaoService | Verifica permissões por papel, ação e jogador-alvo. |
| SecurityConfig | Configura as rotas públicas e protegidas. |

### Fluxo de autenticação

1. O jogador informa seu e-mail e senha.
2. A aplicação verifica as credenciais utilizando BCrypt.
3. Um JWT é gerado com o ID, papel, data de emissão e expiração.
4. O cliente envia o token no cabeçalho Authorization.
5. A aplicação valida o token e verifica se a credencial permanece ativa.
6. O papel atual do jogador é consultado no banco de dados.
7. A requisição é encaminhada para o recurso solicitado.

O tempo padrão de expiração do token é de 60 minutos.

### Endpoints de segurança

| Método | Endpoint | Autenticação | Finalidade |
|---|---|---|---|
| POST | /auth/login | Pública | Autenticar e gerar token. |
| GET | /auth/validar | Pública | Verificar a validade do token. |
| PUT | /auth/senha | JWT | Alterar a própria senha. |
| POST | /autorizacoes/verificar | JWT | Verificar uma autorização. |

### Matriz de permissões

| Ação | JOGADOR | ADMIN |
|---|---|---|
| CONSULTAR_DADOS | Próprios dados | Qualquer jogador |
| ATUALIZAR_DADOS | Próprios dados | Qualquer jogador |
| REDEFINIR_SENHA | Própria senha | Própria senha |
| CONSULTAR_CARTAS | Permitido | Permitido |
| PROPOR_TROCA | Permitido | Permitido |
| SOLICITAR_PARTIDA | Permitido | Permitido |
| ACESSAR_PAINEL_ADMIN | Negado | Permitido |

A autorização considera o papel do jogador, a ação solicitada
e, quando informado, o jogador-alvo.

As ações CONSULTAR_DADOS, ATUALIZAR_DADOS e REDEFINIR_SENHA
exigem o ID do jogador-alvo.

As permissões são inicializadas pela classe CargaPermissoes.

### Exemplos de utilização

#### Login

POST /auth/login

```json
{
    "email": "jogador@email.com",
    "senha": "senha123"
}
```

O token retornado deve ser enviado nas requisições protegidas
através do cabeçalho:

```http
Authorization: Bearer <token>
```

#### Validação do token

GET /auth/validar

Exemplo de resposta para um token válido:

```json
{
    "valido": true,
    "jogadorId": 1,
    "papel": "JOGADOR"
}
```

#### Verificação de autorização

POST /autorizacoes/verificar

```json
{
    "acao": "CONSULTAR_DADOS",
    "jogadorIdAlvo": 1
}
```

Exemplo de resposta:

```json
{
    "jogadorId": 1,
    "acao": "CONSULTAR_DADOS",
    "permitida": true
}
```

Uma autorização negada retorna HTTP 200 com o campo
permitida igual a false, pois a verificação foi realizada
com sucesso.

### Revogação de tokens

Após a alteração da senha, os tokens emitidos antes da
atualização da credencial deixam de ser aceitos.

A aplicação compara a data de emissão do JWT com a data
da última atualização da credencial.

Após a troca de senha, o jogador deve realizar um novo
login para obter outro token.

### Códigos de resposta

| Código | Significado |
|---|---|
| 200 | Requisição realizada com sucesso. |
| 204 | Operação realizada sem conteúdo de resposta. |
| 400 | Parâmetros ou dados inválidos. |
| 401 | Credenciais ou token inválidos. |
| 403 | Acesso negado ao recurso solicitado. |

### Testes de segurança

A aplicação possui testes unitários e de integração
para verificar:

- Geração, assinatura e expiração de tokens.
- Validação de tokens inválidos.
- Autenticação de jogadores.
- Autorização por papel e ação.
- Restrições de acesso entre jogadores.
- Permissões administrativas.
- Revogação de tokens após alteração de senha.
- Proteção das rotas HTTP.

Para executar todos os testes:

```bash
./mvnw test
```

Para executar somente os testes de integração de segurança:

```bash
./mvnw test -Dtest=SegurancaIntegrationTest
```
