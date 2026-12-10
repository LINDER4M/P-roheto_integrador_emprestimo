package com.emprestimodeequipamentos.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.emprestimodeequipamentos.api.model.Usuario;
import com.emprestimodeequipamentos.api.repository.UsuarioRepository;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // DelegatingPasswordEncoder: grava BCrypt e ainda aceita hashes antigos
        // no formato {bcrypt}... e senhas legadas em texto puro.
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Autenticacao real na tabela `usuarios` do MySQL (antes era apenas
     * InMemoryUserDetailsManager, o que ignorava o banco).
     */
    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarios) {
        return username -> usuarios.findByNomeUsuario(username)
                .map(this::paraUserDetails)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + username));
    }

    private org.springframework.security.core.userdetails.UserDetails paraUserDetails(Usuario usuario) {
        return User.withUsername(usuario.getNomeUsuario())
                .password(senhaComPrefixo(usuario.getSenha()))
                .roles(roleDoPerfil(usuario.getPerfil()))
                .build();
    }

    private String senhaComPrefixo(String senha) {
        if (senha == null) {
            return "{noop}";
        }
        return senha.startsWith("{") ? senha : "{noop}" + senha;
    }

    private String roleDoPerfil(String perfil) {
        return perfil != null && perfil.trim().equalsIgnoreCase("ADMIN") ? "ADMIN" : "USUARIO";
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            RestAuthenticationEntryPoint entryPoint,
            RestAccessDeniedHandler accessDeniedHandler) throws Exception {

        http
            // API consumida via fetch pelo proprio front-end; sem CSRF por simplicidade.
            .csrf(csrf -> csrf.disable())

            .authorizeHttpRequests(auth -> auth
                // Login e arquivos estaticos
                .requestMatchers("/login.html", "/style.css", "/script.js", "/favicon.ico", "/error")
                    .permitAll()
                .requestMatchers(HttpMethod.POST, "/login").permitAll()

                // Consultas do proprio usuario
                .requestMatchers(HttpMethod.GET,
                        "/usuario-atual", "/emprestimos/meus", "/emprestimos/atrasados")
                    .authenticated()

                // Gerenciamento de contas: somente administrador
                .requestMatchers(HttpMethod.GET, "/usuarios").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/usuarios").hasRole("ADMIN")

                // Historico completo
                .requestMatchers(HttpMethod.GET, "/emprestimos").hasRole("ADMIN")

                // Detalhe de emprestimo (o controller confere a propriedade)
                .requestMatchers(HttpMethod.GET, "/emprestimos/**").authenticated()

                // Novo emprestimo (o controller limita ao proprio usuario)
                .requestMatchers(HttpMethod.POST, "/emprestimos").authenticated()

                // Devolucao (ADMIN ou o dono; checado no controller)
                .requestMatchers(HttpMethod.PATCH, "/emprestimos/*/devolucao").authenticated()

                // Demais operacoes de emprestimo: ADMIN
                .requestMatchers("/emprestimos/**").hasRole("ADMIN")

                // Consulta de equipamentos e pessoas: autenticado
                .requestMatchers(HttpMethod.GET, "/equipamentos", "/equipamentos/**",
                        "/pessoas", "/pessoas/**").authenticated()

                // Alteracao de equipamentos e pessoas: ADMIN
                .requestMatchers("/equipamentos/**", "/pessoas/**").hasRole("ADMIN")

                .requestMatchers("/").authenticated()
                .anyRequest().authenticated())

            .formLogin(form -> form
                .loginPage("/login.html")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/", true)
                .failureUrl("/login.html?erro=true")
                .permitAll())

            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login.html?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll())

            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(entryPoint)
                .accessDeniedHandler(accessDeniedHandler));

        return http.build();
    }
}
