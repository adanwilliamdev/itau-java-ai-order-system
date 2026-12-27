# Central de Pedidos

Sistema de pedidos em Java 17 e Spring Boot 3.2 com painel web, criado para estudar padrões de projeto
(desafio DIO / Itaú Java AI). Projeto de estudo, sem vínculo oficial com o banco.

## Funcionalidades
- Painel com receita, ticket médio, gráfico de 7 dias, mais vendidos e estoque baixo
- Carrinho com preço calculado no servidor, frete e cupons
- Fluxo `PENDENTE → PAGO → ENVIADO → ENTREGUE`, com cancelamento, estorno e histórico
- Cadastro de produtos (com reposição) e de clientes (com recarga de crédito)
- Notificações simuladas por e-mail, SMS e push
- Assistente por regras (texto ou voz do navegador)
- Exportação CSV, tema claro/escuro e layout para celular

## Como executar
```bash
mvn test
mvn spring-boot:run     # http://localhost:8080
# ou
docker compose up --build
```
Os dados ficam em `./data` (no Docker, em um volume). Para zerar, apague a pasta.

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

## API
| Método | Rota |
|---|---|
| GET, POST | `/api/pedidos` (filtros `status`, `clienteId`) |
| POST | `/api/pedidos/simular` |
| GET | `/api/pedidos/{id}`, `/api/pedidos/{id}/historico` |
| PUT | `/api/pedidos/{id}/proximo-estado`, `/api/pedidos/{id}/cancelar` |
| GET, POST, PUT | `/api/produtos`, `/api/clientes` |
| POST | `/api/produtos/{id}/repor`, `/api/clientes/{id}/credito` |
| GET, POST | `/api/cupons` |
| GET | `/api/dashboard`, `/api/notificacoes`, `/api/relatorios/pedidos.csv` |
| POST | `/api/assistente` |

## Mudanças da versão 2.0
- O crédito é debitado no pagamento, não na criação do pedido
- `/api/voz` (comando pelo nome do arquivo) foi substituído por `/api/assistente`

## Limitações e próximos passos
- **Sem autenticação**: não publique na internet
- Spring Security com JWT, PostgreSQL com Flyway, paginação e testes dos controllers com MockMvc
