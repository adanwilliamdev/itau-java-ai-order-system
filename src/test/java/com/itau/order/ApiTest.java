package com.itau.order;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
}
