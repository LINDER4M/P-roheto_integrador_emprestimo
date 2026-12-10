package com.emprestimodeequipamentos.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.emprestimodeequipamentos.api.model.Usuario;
import com.emprestimodeequipamentos.api.repository.UsuarioRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTests {

    private static final String MATRICULA_DEMO = "2024001";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // -------------------------------------------------------------- autenticação

    @Test
    void senhasSaoGravadasComBCryptNoBanco() {
        Usuario admin = usuarios.findByNomeUsuario("admin").orElseThrow();
        assertThat(admin.getSenha()).startsWith("{bcrypt}");
        assertThat(admin.getPerfil()).isEqualTo("ADMIN");
    }

    @Test
    void loginAdminUsaUsuarioDoBanco() throws Exception {
        MvcResult resultado = mvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "admin123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        assertThat(resultado.getRequest().getSession(false)).isNotNull();
    }

    @Test
    void loginDeUsuarioComumFunciona() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "usuario")
                        .param("password", "usuario123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void loginComSenhaErradaVoltaParaTelaDeLogin() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "senha-errada"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.html?erro=true"));
    }

    @Test
    void userDetailsServiceConfereSenhaDoBanco() {
        UserDetails detalhes = userDetailsService.loadUserByUsername("usuario");
        Usuario usuario = usuarios.findByNomeUsuario("usuario").orElseThrow();

        assertThat(passwordEncoder.matches("usuario123", usuario.getSenha())).isTrue();
        assertThat(detalhes.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_USUARIO");
    }

    // ------------------------------------------------------------------ segurança

    @Test
    void visitanteRecebe401EmJsonNaApi() throws Exception {
        mvc.perform(get("/equipamentos").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void usuarioComumNaoAcessaHistoricoCompleto() throws Exception {
        mvc.perform(get("/emprestimos").with(user("usuario").roles("USUARIO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioComumAcessaApenasOsPropriosEmprestimos() throws Exception {
        mvc.perform(get("/emprestimos/meus").with(user("usuario").roles("USUARIO")))
                .andExpect(status().isOk());
    }

    @Test
    void usuarioComumNaoPodeAlterarEquipamentos() throws Exception {
        mvc.perform(post("/equipamentos")
                        .with(user("usuario").roles("USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Item proibido","tipo":"Teste","disponivel":true}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAcessaHistoricoCompleto() throws Exception {
        mvc.perform(get("/emprestimos").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void adminPodeCadastrarEquipamento() throws Exception {
        mvc.perform(post("/equipamentos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Câmera Canon","tipo":"Câmera","disponivel":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nome").value("Câmera Canon"));
    }

    // ---------------------------------------------------------- regras de empréstimo

    @Test
    void usuarioEmprestaParaPropriaMatriculaEEquipamentoFicaIndisponivel() throws Exception {
        long equipamentoId = criarEquipamento("Tablet Samsung");

        String corpo = corpoEmprestimo(equipamentoId, MATRICULA_DEMO, LocalDate.now(),
                LocalDate.now().plusDays(7));

        mvc.perform(post("/emprestimos")
                        .with(user("usuario").roles("USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.matricula").value(MATRICULA_DEMO))
                .andExpect(jsonPath("$.devolvido").value(false))
                .andExpect(jsonPath("$.atrasado").value(false));

        mvc.perform(get("/equipamentos/" + equipamentoId).with(user("usuario").roles("USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(false));
    }

    @Test
    void usuarioNaoPodeEmprestarParaOutraPessoa() throws Exception {
        long equipamentoId = criarEquipamento("Projetor Portátil");
        criarPessoa("Outra Pessoa", "9999999", "outra.pessoa@escola.edu.br");

        String corpo = corpoEmprestimo(equipamentoId, "9999999", LocalDate.now(),
                LocalDate.now().plusDays(3));

        mvc.perform(post("/emprestimos")
                        .with(user("usuario").roles("USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo))
                .andExpect(status().isForbidden());
    }

    @Test
    void naoPermiteEmprestarEquipamentoJaEmprestado() throws Exception {
        long equipamentoId = criarEquipamento("Notebook Acer");

        mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(5))))
                .andExpect(status().isCreated());

        mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(5))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void prazoAnteriorADataDoEmprestimoRetorna400() throws Exception {
        long equipamentoId = criarEquipamento("Mesa Digitalizadora");

        mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "O prazo de devolução não pode ser anterior à data do empréstimo."));
    }

    @Test
    void dataFuturaDoEmprestimoRetorna400() throws Exception {
        long equipamentoId = criarEquipamento("Impressora 3D");

        mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now().plusDays(2), LocalDate.now().plusDays(9))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.dataEmprestimo").exists());
    }

    @Test
    void devolucaoLiberaOEquipamentoENaoPodeSerRepetida() throws Exception {
        long equipamentoId = criarEquipamento("Scanner de Mesa");

        MvcResult criado = mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(4))))
                .andExpect(status().isCreated())
                .andReturn();

        long emprestimoId = lerId(criado);

        mvc.perform(patch("/emprestimos/" + emprestimoId + "/devolucao")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devolvido").value(true));

        mvc.perform(get("/equipamentos/" + equipamentoId).with(user("admin").roles("ADMIN")))
                .andExpect(jsonPath("$.disponivel").value(true));

        mvc.perform(patch("/emprestimos/" + emprestimoId + "/devolucao")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isConflict());
    }

    @Test
    void usuarioComumPodeDevolverOProprioEmprestimo() throws Exception {
        long equipamentoId = criarEquipamento("Kit de Robótica");

        MvcResult criado = mvc.perform(post("/emprestimos")
                        .with(user("usuario").roles("USUARIO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn();

        long emprestimoId = lerId(criado);

        mvc.perform(patch("/emprestimos/" + emprestimoId + "/devolucao")
                        .with(user("usuario").roles("USUARIO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devolvido").value(true));
    }

    @Test
    void usuarioNaoPodeRegistrarDevolucaoDeEmprestimoAlheio() throws Exception {
        long equipamentoId = criarEquipamento("Drone DJI");
        criarPessoa("Pessoa Alheia", "8888888", "pessoa.alheia@escola.edu.br");

        MvcResult criado = mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, "8888888",
                                LocalDate.now(), LocalDate.now().plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn();

        long emprestimoId = lerId(criado);

        mvc.perform(patch("/emprestimos/" + emprestimoId + "/devolucao")
                        .with(user("usuario").roles("USUARIO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminNaoPodeTrocarEquipamentoDeEmprestimoExistente() throws Exception {
        long equipamentoId = criarEquipamento("Teclado MIDI");
        long outroEquipamentoId = criarEquipamento("Controlador MIDI");

        MvcResult criado = mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(6))))
                .andExpect(status().isCreated())
                .andReturn();

        long emprestimoId = lerId(criado);

        mvc.perform(put("/emprestimos/" + emprestimoId)
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(outroEquipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(6))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void naoExcluiEquipamentoComHistoricoDeEmprestimo() throws Exception {
        long equipamentoId = criarEquipamento("Gravador de Áudio");

        MvcResult criado = mvc.perform(post("/emprestimos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoEmprestimo(equipamentoId, MATRICULA_DEMO,
                                LocalDate.now(), LocalDate.now().plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn();

        mvc.perform(patch("/emprestimos/" + lerId(criado) + "/devolucao")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());

        mvc.perform(delete("/equipamentos/" + equipamentoId).with(user("admin").roles("ADMIN")))
                .andExpect(status().isConflict());
    }

    @Test
    void validacaoDeCamposRetorna400ComDetalhes() throws Exception {
        mvc.perform(post("/pessoas")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"","matricula":"","email":"invalido"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").exists())
                .andExpect(jsonPath("$.campos.matricula").exists())
                .andExpect(jsonPath("$.campos.email").exists());
    }

    @Test
    void naoCadastraDuasPessoasComAMesmaMatricula() throws Exception {
        criarPessoa("Duplicada Um", "7777777", "duplicada.um@escola.edu.br");

        mvc.perform(post("/pessoas")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Duplicada Dois","matricula":"7777777","email":"duplicada.dois@escola.edu.br"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void pessoaCriadaRecebeIdDoServidor() throws Exception {
        mvc.perform(post("/pessoas")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Pessoa Nova","matricula":"6666666","email":"pessoa.nova@escola.edu.br"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.id").isNotEmpty());
    }

    // ------------------------------------------------------------------- helpers

    private long criarEquipamento(String nome) throws Exception {
        MvcResult resultado = mvc.perform(post("/equipamentos")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","tipo":"Equipamento","disponivel":true}
                                """.formatted(nome)))
                .andExpect(status().isCreated())
                .andReturn();
        return lerId(resultado);
    }

    private void criarPessoa(String nome, String matricula, String email) throws Exception {
        mvc.perform(post("/pessoas")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","matricula":"%s","email":"%s"}
                                """.formatted(nome, matricula, email)))
                .andExpect(status().isCreated());
    }

    private long lerId(MvcResult resultado) throws Exception {
        String json = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        int inicio = json.indexOf("\"id\":") + 5;
        int fim = inicio;
        while (fim < json.length() && Character.isDigit(json.charAt(fim))) {
            fim++;
        }
        return Long.parseLong(json.substring(inicio, fim));
    }

    private String corpoEmprestimo(long equipamentoId, String matricula,
            LocalDate dataEmprestimo, LocalDate prazoDevolucao) {
        return """
                {"equipamentoId":%d,"matricula":"%s","dataEmprestimo":"%s","prazoDevolucao":"%s"}
                """.formatted(equipamentoId, matricula, dataEmprestimo, prazoDevolucao);
    }
}
