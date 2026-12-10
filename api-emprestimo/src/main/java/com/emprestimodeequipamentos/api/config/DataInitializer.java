package com.emprestimodeequipamentos.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.emprestimodeequipamentos.api.model.Equipamento;
import com.emprestimodeequipamentos.api.model.Pessoa;
import com.emprestimodeequipamentos.api.model.Usuario;
import com.emprestimodeequipamentos.api.repository.EquipamentoRepository;
import com.emprestimodeequipamentos.api.repository.PessoaRepository;
import com.emprestimodeequipamentos.api.repository.UsuarioRepository;

/**
 * Cria os usuarios de acesso e dados de demonstracao na primeira execucao.
 * Desligue em producao com APP_SEED=false e troque as senhas.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UsuarioRepository usuarios;
    private final PessoaRepository pessoas;
    private final EquipamentoRepository equipamentos;
    private final PasswordEncoder encoder;

    @Value("${app.seed.enabled:true}")
    private boolean enabled;

    @Value("${app.seed.admin.username:admin}")
    private String adminUsername;

    @Value("${app.seed.admin.password:admin123}")
    private String adminPassword;

    @Value("${app.seed.user.username:usuario}")
    private String userUsername;

    @Value("${app.seed.user.password:usuario123}")
    private String userPassword;

    @Value("${app.seed.user.matricula:2024001}")
    private String userMatricula;

    public DataInitializer(UsuarioRepository usuarios, PessoaRepository pessoas,
            EquipamentoRepository equipamentos, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.pessoas = pessoas;
        this.equipamentos = equipamentos;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("Seed desativado (APP_SEED=false).");
            return;
        }

        Pessoa pessoaDemo = pessoas.findByMatricula(userMatricula).orElseGet(() -> {
            Pessoa pessoa = new Pessoa();
            pessoa.setNome("Aluno Exemplo");
            pessoa.setMatricula(userMatricula);
            pessoa.setEmail("aluno.exemplo@escola.edu.br");
            log.info("Criando pessoa de demonstração com matrícula {}", userMatricula);
            return pessoas.save(pessoa);
        });

        criarUsuario(adminUsername, adminPassword, "ADMIN", null);
        criarUsuario(userUsername, userPassword, "USUARIO", pessoaDemo.getMatricula());

        if (equipamentos.count() == 0) {
            Equipamento notebook = new Equipamento();
            notebook.setNome("Notebook Dell Latitude");
            notebook.setTipo("Notebook");
            notebook.setDisponivel(true);
            equipamentos.save(notebook);

            Equipamento projetor = new Equipamento();
            projetor.setNome("Projetor Epson");
            projetor.setTipo("Projetor");
            projetor.setDisponivel(true);
            equipamentos.save(projetor);
            log.info("Equipamentos de demonstração criados.");
        }
    }

    private void criarUsuario(String nomeUsuario, String senha, String perfil, String matricula) {
        if (usuarios.existsByNomeUsuario(nomeUsuario)) {
            return;
        }
        Usuario usuario = new Usuario();
        usuario.setNomeUsuario(nomeUsuario);
        usuario.setSenha(encoder.encode(senha));
        usuario.setPerfil(perfil);
        usuario.setMatricula(matricula);
        usuarios.save(usuario);
        log.info("Usuário '{}' criado com perfil {}.", nomeUsuario, perfil);
    }
}
