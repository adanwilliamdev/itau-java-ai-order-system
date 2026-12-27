# Central de Pedidos

Sistema de pedidos em Java 17 e Spring Boot 3.2 com painel web, criado para estudar padrões de projeto
(desafio DIO / Itaú Java AI). Projeto de estudo, sem vínculo oficial com o banco.

## Funcionalidades
- Login com JWT e dois perfis (administrador e operador)
- PostgreSQL ou H2, com esquema versionado pelo Flyway
- Painel com receita, ticket médio, gráfico de 7 dias, mais vendidos e estoque baixo
- Carrinho com preço calculado no servidor, frete e cupons
- Fluxo `PENDENTE → PAGO → ENVIADO → ENTREGUE`, com cancelamento, estorno e histórico
- Cadastro de produtos (com reposição) e de clientes (com recarga de crédito)
- Notificações simuladas por e-mail, SMS e push
- Assistente por regras (texto ou voz do navegador)
- Exportação CSV, tema claro/escuro e layout para celular

## Como executar
**Local (H2, sem instalar banco):**
```bash
mvn test
mvn spring-boot:run     # http://localhost:8080
```
No primeiro início o usuário `admin` é criado, e a senha gerada aparece no log. Para escolher a senha,
defina `ADMIN_PASSWORD`. Sem `JWT_SECRET`, os logins caem a cada reinício.

**Docker (PostgreSQL):**
```bash
cp .env.example .env    # troque os três valores
docker compose up --build
```

> Vinha da versão 2.0? Apague a pasta `data/`: o banco antigo não foi criado pelo Flyway.

- Swagger: `/swagger-ui.html`
- Console H2: `H2_CONSOLE=true mvn spring-boot:run`, depois `/h2-console` (URL `jdbc:h2:file:./data/orderdb`, usuário `sa`)

Cupons de exemplo: `BEMVINDO10`, `MENOS50`, `FRETEGRATIS`.

## Padrões de projeto
| Padrão | Onde |
|---|---|
| State | `state/`: transições permitidas em cada status |
| Strategy | `strategy/`: um cálculo por tipo de frete |
| Chain of Responsibility | `chain/`: estoque → pagamento → frete |
| Observer | `observer/`: um canal de notificação por classe |

## Segurança
| Ação | Operador | Administrador |
|---|---|---|
| Consultar; criar, avançar e cancelar pedidos | sim | sim |
| Alterar produtos, clientes, crédito e cupons | não | sim |
| Gerenciar usuários | não | sim |

`POST /api/auth/login` com `{"login","senha"}` devolve um token válido por 2 horas.
Envie `Authorization: Bearer <token>`. No Swagger, use o botão **Authorize**.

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

## Mudanças da versão 2.0
- O crédito é debitado no pagamento, não na criação do pedido
- `/api/voz` (comando pelo nome do arquivo) foi substituído por `/api/assistente`

## Limitações e próximos passos
- Sem limite de tentativas de login e sem HTTPS próprio: não publique na internet assim
- Sem troca de senha, desativação de usuário ou revogação de token antes de expirar
- O painel e o CSV ainda carregam todos os pedidos em memória
