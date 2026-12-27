# Central de Pedidos

Sistema de pedidos em Java 25 e Spring Boot 4.2 com painel web, criado para estudar padrões de projeto
(desafio DIO / Itaú Java AI). Projeto de estudo, sem vínculo oficial com o banco.

![Painel](docs/prints/painel.png)

## Telas
| Login | Pedidos |
|---|---|
| ![Login](docs/prints/login.png) | ![Pedidos](docs/prints/pedidos.png) |

| Novo pedido | Usuários |
|---|---|
| ![Novo pedido](docs/prints/novo-pedido.png) | ![Usuários](docs/prints/usuarios.png) |

Os prints são gerados pelo workflow `Prints do README`, com a aplicação rodando em PostgreSQL.

## Funcionalidades
- Login com JWT e dois perfis (administrador e operador)
- Auditoria de cancelamentos, créditos e mudanças em usuários; redefinição de senha pelo administrador
- Health check em `/actuator/health`
- Bloqueio após 5 tentativas de login, troca de senha, desativação de usuário e logout que invalida o token
- PostgreSQL ou H2, com esquema versionado pelo Flyway
- Painel com receita, ticket médio, gráfico de 7 dias, mais vendidos e estoque baixo, somados no banco
- Carrinho com preço calculado no servidor, frete e cupons
- Fluxo `PENDENTE → PAGO → ENVIADO → ENTREGUE`, com cancelamento, estorno e histórico
- Cadastro de produtos (com reposição) e de clientes (com recarga de crédito)
- Notificações simuladas por e-mail, SMS e push
- Assistente com IA local (Spring AI + Ollama) que consulta pedidos, estoque e saldo; sem IA, responde por regras
- Exportação CSV, tema claro/escuro e layout para celular

## Como executar
**Local (H2, sem instalar banco):**
```bash
mvn verify           # com Docker ligado, também testa em PostgreSQL
mvn spring-boot:run -Dspring-boot.run.profiles=demo   # http://localhost:8080, com dados de exemplo
```
No primeiro início o usuário `admin` é criado, e a senha gerada aparece no log. Para escolher a senha,
defina `ADMIN_PASSWORD`. Sem `JWT_SECRET`, os logins caem a cada reinício.

**Docker (PostgreSQL):**
```bash
cp .env.example .env    # troque os três valores
docker compose up --build
```
O compose usa o perfil `prod`: sem dados de exemplo e sem Swagger. Veja as opções em `.env.example`.

**Com o assistente de IA:**

Local: instale o [Ollama](https://ollama.com/download) e rode:
```bash
ollama pull qwen2.5:7b
IA_PROVEDOR=ollama mvn spring-boot:run -Dspring-boot.run.profiles=demo
```
No PowerShell: `$env:IA_PROVEDOR="ollama"` antes do `mvn`.

No Docker:
```bash
docker compose -f docker-compose.yml -f docker-compose.ia.yml up -d --build
```

O modelo só tem ferramentas de leitura. E-mail, telefone e observações não são enviados pelas ferramentas.
Se o Ollama estiver fora do ar, o assistente volta para as regras.

**Com HTTPS (servidor com domínio):**
```bash
DOMINIO=pedidos.exemplo.com docker compose -f docker-compose.yml -f docker-compose.https.yml up -d --build
```
O Caddy obtém o certificado sozinho. O domínio precisa apontar para o servidor, com as portas 80 e 443 abertas.

> Vinha da versão 2.0? Apague a pasta `data/`: o banco antigo não foi criado pelo Flyway.

- Swagger: `/swagger-ui.html` (no Docker, só com `SWAGGER=true`)
- Console H2: `H2_CONSOLE=true mvn spring-boot:run`, depois `/h2-console` (URL `jdbc:h2:file:./data/orderdb`, usuário `sa`)

Cupons de exemplo: `BEMVINDO10`, `MENOS50`, `FRETEGRATIS`.

## Padrões de projeto
| Padrão | Onde |
|---|---|
| State | `state/`: transições permitidas em cada status |
| Strategy | `strategy/`: um cálculo por tipo de frete |
| Chain of Responsibility | `chain/`: estoque → pagamento → frete |
| Observer | `observer/`: eventos do Spring e um canal de notificação por classe |

## Segurança
| Ação | Operador | Administrador |
|---|---|---|
| Consultar; criar, avançar e cancelar pedidos | sim | sim |
| Alterar produtos, clientes, crédito e cupons | não | sim |
| Gerenciar e desativar usuários | não | sim |
| Trocar a própria senha e sair | sim | sim |

`POST /api/auth/login` com `{"login","senha"}` devolve um token válido por 2 horas.
Envie `Authorization: Bearer <token>`. No Swagger, use o botão **Authorize**.

- O token deixa de valer antes das 2 horas em caso de logout, troca de senha ou desativação. Cada um
  desses encerra **todas** as sessões do usuário.
- Após 5 tentativas sem acerto, o par login e endereço fica bloqueado por 15 minutos (resposta `429`). Um mesmo
  endereço também é bloqueado após 30 erros.

## API
| Método | Rota |
|---|---|
| GET, POST | `/api/pedidos` (`status`, `clienteId`, `busca`, `pagina`, `tamanho`) |
| POST | `/api/pedidos/simular` |
| GET | `/api/pedidos/{id}`, `/api/pedidos/{id}/historico` |
| PUT | `/api/pedidos/{id}/proximo-estado`, `/api/pedidos/{id}/cancelar` |
| GET, POST, PUT | `/api/produtos`, `/api/clientes` |
| POST | `/api/produtos/{id}/repor`, `/api/clientes/{id}/credito` |
| GET, POST | `/api/cupons` |
| GET | `/api/dashboard`, `/api/notificacoes`, `/api/relatorios/pedidos.csv` |
| POST | `/api/assistente`, `/api/auth/login` |
| GET, POST | `/api/usuarios` |
| PUT | `/api/usuarios/{id}/ativo`, `/api/auth/senha` |
| POST | `/api/auth/logout` |
| PUT | `/api/usuarios/{id}/senha` |
| GET | `/api/auditoria`, `/actuator/health` |

## Mudanças da versão 2.0
- O crédito é debitado no pagamento, não na criação do pedido
- `/api/voz` (comando pelo nome do arquivo) foi substituído por `/api/assistente`

## Limitações e próximos passos
- O bloqueio de login fica em memória: zera ao reiniciar e não vale entre várias instâncias
- Esqueceu a senha: outro administrador redefine. Com um único administrador, não há recuperação pela tela
- A auditoria cobre cancelamentos, créditos e usuários; alterações de produtos e cupons não são registradas
