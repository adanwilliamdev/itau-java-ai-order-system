# Sistema de Processamento de Pedidos

API REST em Java 17 e Spring Boot 3.2 para estudo de padrões de projeto (desafio DIO / Itaú Java AI).

## Padrões
- **State:** `PENDENTE → PAGO → ENVIADO → ENTREGUE`; cancelamento só em PENDENTE ou PAGO.
- **Strategy:** frete expresso (teto R$ 100), econômico (teto R$ 50) ou retirada na loja (grátis).
- **Chain of Responsibility:** estoque → pagamento → frete.
- **Observer:** notificações simuladas no console (e-mail e SMS ativos).

## Como executar
Requer JDK 17+ e Maven.

```bash
mvn test
mvn spring-boot:run
```

- Swagger: http://localhost:8080/swagger-ui.html
- Console H2: http://localhost:8080/h2-console

Ao iniciar, um pedido de demonstração é criado para o cliente 1.

## Endpoints
| Método | Rota | Ação |
|---|---|---|
| POST | `/api/pedidos` | Criar |
| GET | `/api/pedidos` e `/api/pedidos/{id}` | Consultar |
| PUT | `/api/pedidos/{id}/proximo-estado` | Avançar estado |
| PUT | `/api/pedidos/{id}/cancelar` | Cancelar, com estorno e devolução ao estoque |
| POST | `/api/voz/processar` | Comando simulado (`audio`, `clienteId`) |
| GET | `/api/voz/status` | Status |

```bash
curl -X POST http://localhost:8080/api/pedidos -H "Content-Type: application/json" \
  -d '{"cliente":{"id":1},"tipoFrete":"EXPRESSO","itens":[{"produtoId":2,"quantidade":2}]}'
```

Nome e preço vêm do catálogo. Erros: 400 (dados ou regra), 404 (não encontrado), 409 (transição inválida).

## Limitações
- A "voz" é **simulada**: o comando é o nome do arquivo (ex.: `listar_pedidos.wav`). Não há IA integrada.
- Dados ficam em memória; o H2 está configurado, mas ainda não é usado.
- Sem autenticação: não use em produção.

## Próximos passos
Persistência com JPA, `BigDecimal`, Spring Security e integração real de IA.
