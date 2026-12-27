package com.itau.order;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ApiTest {
    private static final String PRODUTO = "{\"nome\":\"Webcam\",\"preco\":200,\"estoque\":5}";

    @Autowired MockMvc mvc;

    private String entrar(String login, String senha) throws Exception {
        var corpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(corpo, "$.token");
    }

    private String admin() throws Exception {
        return entrar("admin", "senha-de-teste-123");
    }

    @Test
    void semTokenNaoEntra() throws Exception {
        mvc.perform(get("/api/pedidos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pedidos").header("Authorization", "Bearer abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void senhaErradaRecebe401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"admin\",\"senha\":\"errada\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void operadorNaoAlteraCatalogo() throws Exception {
        var admin = admin();
        mvc.perform(post("/api/usuarios").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"caixa\",\"senha\":\"senha-do-caixa\",\"papel\":\"OPERADOR\"}"))
                .andExpect(status().isOk());
        var operador = entrar("caixa", "senha-do-caixa");

        mvc.perform(get("/api/produtos").header("Authorization", operador)).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").header("Authorization", operador)).andExpect(status().isForbidden());
        mvc.perform(post("/api/produtos").header("Authorization", operador)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUTO))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/produtos").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUTO))
                .andExpect(status().isOk());
    }

    @Test
    void paginaEFiltraPedidos() throws Exception {
        var admin = admin();
        mvc.perform(get("/api/pedidos?tamanho=3&pagina=1").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.itens.length()").value(1));
        mvc.perform(get("/api/pedidos?busca=maria").header("Authorization", admin))
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/pedidos?status=PENDENTE").header("Authorization", admin))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/pedidos?tamanho=1000").header("Authorization", admin))
                .andExpect(status().isBadRequest());
    }

    private ResultActions login(String login, String senha) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}"));
    }

    private ResultActions pedidos(String token) throws Exception {
        return mvc.perform(get("/api/pedidos").header("Authorization", token));
    }

    private long criarOperador(String admin) throws Exception {
        var corpo = mvc.perform(post("/api/usuarios").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"caixa\",\"senha\":\"senha-do-caixa\",\"papel\":\"OPERADOR\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Integer>read(corpo, "$.id");
    }

    private ResultActions situacao(String token, long id, boolean ativo) throws Exception {
        return mvc.perform(put("/api/usuarios/" + id + "/ativo").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":" + ativo + "}"));
    }

    @Test
    void bloqueiaDepoisDeCincoErros() throws Exception {
        for (int i = 0; i < 5; i++) {
            login("admin", "errada").andExpect(status().isUnauthorized());
        }
        login("admin", "senha-de-teste-123").andExpect(status().isTooManyRequests());
    }

    @Test
    void logoutInvalidaOToken() throws Exception {
        var token = admin();
        mvc.perform(post("/api/auth/logout").header("Authorization", token)).andExpect(status().isNoContent());
        pedidos(token).andExpect(status().isUnauthorized());
        pedidos(admin()).andExpect(status().isOk());
    }

    @Test
    void trocaDeSenhaDerrubaTokensAntigos() throws Exception {
        var antigo = admin();
        mvc.perform(put("/api/auth/senha").header("Authorization", antigo).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senhaAtual\":\"errada\",\"novaSenha\":\"outra-senha-123\"}"))
                .andExpect(status().isBadRequest());
        var corpo = mvc.perform(put("/api/auth/senha").header("Authorization", antigo)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senhaAtual\":\"senha-de-teste-123\",\"novaSenha\":\"outra-senha-123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        pedidos(antigo).andExpect(status().isUnauthorized());
        pedidos("Bearer " + JsonPath.<String>read(corpo, "$.token")).andExpect(status().isOk());
        login("admin", "senha-de-teste-123").andExpect(status().isUnauthorized());
        login("admin", "outra-senha-123").andExpect(status().isOk());
    }

    @Test
    void desativarCortaAcessoEReativarNaoRessuscitaToken() throws Exception {
        var admin = admin();
        long id = criarOperador(admin);
        var operador = entrar("caixa", "senha-do-caixa");

        situacao(operador, id, false).andExpect(status().isForbidden());
        situacao(admin, id, false).andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));
        pedidos(operador).andExpect(status().isUnauthorized());
        login("caixa", "senha-do-caixa").andExpect(status().isUnauthorized());

        situacao(admin, id, true).andExpect(status().isOk());
        pedidos(operador).andExpect(status().isUnauthorized());
        login("caixa", "senha-do-caixa").andExpect(status().isOk());
    }

    @Test
    void adminNaoDesativaASiMesmo() throws Exception {
        situacao(admin(), 1, false).andExpect(status().isConflict());
    }

    @Test
    void painelSomaNoBanco() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPedidos").value(4))
                .andExpect(jsonPath("$.aguardandoPagamento").value(1))
                .andExpect(jsonPath("$.porStatus.CANCELADO").value(0))
                .andExpect(jsonPath("$.ultimosDias.length()").value(7))
                .andExpect(jsonPath("$.ultimosDias[6].pedidos").value(3))
                .andExpect(jsonPath("$.maisVendidos[0].nome").value("Mouse Logitech"))
                .andExpect(jsonPath("$.maisVendidos[0].unidades").value(3))
                .andExpect(jsonPath("$.estoqueBaixo[0].nome").value("Monitor"));
    }

    @Test
    void exportaCsv() throws Exception {
        var csv = mvc.perform(get("/api/relatorios/pedidos.csv").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        var linhas = csv.split("\n");
        assertEquals(5, linhas.length);
        assertTrue(linhas[0].endsWith("id;data;cliente;status;frete;cupom;total"));
        assertTrue(linhas[1].startsWith("4;"));
        assertTrue(linhas[1].contains("\"Maria Souza\";PENDENTE;ECONOMICO;;"));
        assertTrue(linhas[1].matches("4;\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2};.*;\\d+,\\d{2}"));
    }

    private ResultActions enviar(MockHttpServletRequestBuilder pedido, String token, String corpo) throws Exception {
        return mvc.perform(pedido.header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void healthEPublico() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void adminRedefineSenhaELiberaBloqueio() throws Exception {
        var admin = admin();
        long id = criarOperador(admin);
        var antigo = entrar("caixa", "senha-do-caixa");
        for (int i = 0; i < 5; i++) {
            login("caixa", "errada").andExpect(status().isUnauthorized());
        }
        var nova = "{\"novaSenha\":\"senha-nova-123\"}";

        enviar(put("/api/usuarios/" + id + "/senha"), antigo, nova).andExpect(status().isForbidden());
        enviar(put("/api/usuarios/1/senha"), admin, nova).andExpect(status().isConflict());
        enviar(put("/api/usuarios/" + id + "/senha"), admin, nova).andExpect(status().isNoContent());

        pedidos(antigo).andExpect(status().isUnauthorized());
        login("caixa", "senha-nova-123").andExpect(status().isOk());
    }

    @Test
    void auditaCancelamentoECredito() throws Exception {
        var admin = admin();
        mvc.perform(get("/api/auditoria").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(0));

        enviar(post("/api/clientes/1/credito"), admin, "{\"valor\":10}").andExpect(status().isOk());
        enviar(put("/api/pedidos/4/cancelar"), admin, "").andExpect(status().isOk());

        mvc.perform(get("/api/auditoria").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].acao").value("Pedido cancelado"))
                .andExpect(jsonPath("$[0].quem").value("admin"))
                .andExpect(jsonPath("$[1].acao").value("Crédito adicionado"));

        criarOperador(admin);
        mvc.perform(get("/api/auditoria").header("Authorization", entrar("caixa", "senha-do-caixa")))
                .andExpect(status().isForbidden());
    }

    @Test
    void assistenteContaPedidos() throws Exception {
        enviar(post("/api/assistente"), admin(), "{\"texto\":\"pedidos\",\"clienteId\":2}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.startsWith("2 pedido(s)")));
    }

    @Test
    void recusaEdicaoDeProdutoDesatualizado() throws Exception {
        var admin = admin();
        var antigo = "{\"nome\":\"Mouse\",\"preco\":150,\"estoque\":99,\"versao\":-1}";
        enviar(put("/api/produtos/2"), admin, antigo).andExpect(status().isConflict());
    }

    @Test
    void validaOsCampos() throws Exception {
        enviar(post("/api/produtos"), admin(), "{\"nome\":\"\",\"preco\":-1,\"estoque\":1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("preco")));
    }

    @Test
    void datasSaemEmUtc() throws Exception {
        mvc.perform(get("/api/pedidos/1").header("Authorization", admin()))
                .andExpect(jsonPath("$.dataCriacao").value(org.hamcrest.Matchers.endsWith("Z")));
    }
}
