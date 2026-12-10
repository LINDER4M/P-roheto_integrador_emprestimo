"use strict";

let perfilUsuario = "";
let nomeUsuario = "";
let matriculaUsuario = null;
let equipamentosCache = [];

// ---------------------------------------------------------------- UTILIDADES

function escapar(valor) {
    return String(valor ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

function escaparJs(valor) {
    return String(valor ?? "")
        .replaceAll("\\", "\\\\")
        .replaceAll("'", "\\'");
}

function mensagemDeErro(erro) {
    return erro instanceof Error ? erro.message : String(erro);
}

async function api(caminho, opcoes = {}) {
    const config = {
        ...opcoes,
        headers: { ...(opcoes.headers || {}) }
    };

    if (config.body !== undefined) {
        config.headers["Content-Type"] = "application/json";
    }

    const resposta = await fetch(caminho, config);

    if (resposta.status === 204) return null;

    const texto = await resposta.text();
    let dados = null;

    if (texto) {
        try {
            dados = JSON.parse(texto);
        } catch {
            dados = texto;
        }
    }

    if (!resposta.ok) {
        if (resposta.status === 401) {
            window.location.href = "/login.html";
            throw new Error("Sessão expirada. Faça login novamente.");
        }

        let mensagem = `Erro ${resposta.status}.`;

        if (dados && typeof dados === "object") {
            mensagem = dados.mensagem || mensagem;
            if (dados.campos) {
                mensagem += " " + Object.entries(dados.campos)
                    .map(([campo, erro]) => `${campo}: ${erro}`)
                    .join(" | ");
            }
        } else if (typeof dados === "string" && dados.trim()) {
            mensagem = dados;
        }

        throw new Error(mensagem);
    }

    return dados;
}

function mostrarErro(erro) {
    console.error(erro);
    alert(mensagemDeErro(erro));
}

function elemento(id) {
    return document.getElementById(id);
}

function definirTexto(id, valor) {
    const alvo = elemento(id);
    if (alvo) alvo.textContent = String(valor);
}

function formatarData(data) {
    if (!data) return "Não informada";
    const partes = String(data).split("-");
    return partes.length === 3 ? `${partes[2]}/${partes[1]}/${partes[0]}` : escapar(data);
}

// ---------------------------------------------------------------- SESSÃO E INICIALIZAÇÃO

async function carregarPerfil() {
    try {
        const dados = await api("/usuario-atual");

        perfilUsuario = dados.perfil || "";
        nomeUsuario = dados.usuario || "";
        matriculaUsuario = dados.matricula ?? null;

        document.querySelectorAll(".somente-admin").forEach(item => {
            item.style.display = perfilUsuario === "ADMIN" ? "" : "none";
        });

        const rotulo = elemento("usuarioLogado");
        if (rotulo) {
            rotulo.textContent = `${nomeUsuario}${perfilUsuario ? ` (${perfilUsuario})` : ""}`;
        }

        const rotuloPerfil = elemento("perfilUsuario");
        if (rotuloPerfil) {
            rotuloPerfil.textContent = `${nomeUsuario}${perfilUsuario ? ` • ${perfilUsuario}` : ""}`;
        }

        const campoMatricula = elemento("matriculaEmprestimo");
        if (campoMatricula && perfilUsuario !== "ADMIN") {
            if (matriculaUsuario) campoMatricula.value = matriculaUsuario;
            campoMatricula.readOnly = true;
        }

        const formularioPessoa = elemento("formPessoa");
        if (formularioPessoa && perfilUsuario !== "ADMIN") {
            formularioPessoa.style.display = "none";
        }

        atualizarCampoMatriculaUsuario();
        return true;
    } catch (erro) {
        console.error("Erro ao carregar perfil:", erro);
        alert(mensagemDeErro(erro));
        return false;
    }
}

document.addEventListener("DOMContentLoaded", async () => {
    const autenticado = await carregarPerfil();
    if (!autenticado) return;

    if (elemento("listaEquipamentos")) await listarEquipamentos();
    if (elemento("listaPessoas") && perfilUsuario === "ADMIN") await listarPessoas();
    if (elemento("listaUsuarios") && perfilUsuario === "ADMIN") await listarUsuarios();
    if (elemento("listaEmprestimos")) await listarEmprestimos();
    if (elemento("listaEmprestimosAtrasados")) await listarEmprestimosAtrasados();

    const pesquisa = elemento("pesquisarEquipamento");
    if (pesquisa) {
        pesquisa.addEventListener("input", filtrarEquipamentos);
    }
});

// ---------------------------------------------------------------- SAIR

// O logout é realizado pelo formulário POST para /logout.

// ------------------------------------------------------------- USUÁRIOS

function atualizarCampoMatriculaUsuario() {
    const perfil = elemento("perfilNovoUsuario");
    const campo = elemento("matriculaNovoUsuario");
    if (!perfil || !campo) return;

    const precisaMatricula = perfil.value === "USUARIO";
    campo.required = precisaMatricula;
    campo.placeholder = precisaMatricula
        ? "Matrícula já cadastrada em Pessoas"
        : "Matrícula (opcional)";
}

async function listarUsuarios() {
    const lista = elemento("listaUsuarios");
    if (!lista) return;

    try {
        const usuarios = await api("/usuarios");
        if (!Array.isArray(usuarios) || usuarios.length === 0) {
            lista.innerHTML = "<p>Nenhum usuário cadastrado.</p>";
            return;
        }

        lista.innerHTML = usuarios.map(usuario => `
            <div class="item">
                <strong>${escapar(usuario.nomeUsuario)}</strong>
                <p>Perfil: ${escapar(usuario.perfil)}</p>
                <p>Matrícula: ${usuario.matricula ? escapar(usuario.matricula) : "Não vinculada"}</p>
            </div>
        `).join("");
    } catch (erro) {
        lista.innerHTML = `<p class="mensagem-erro">${escapar(mensagemDeErro(erro))}</p>`;
    }
}

async function adicionarUsuario() {
    const campoNome = elemento("nomeNovoUsuario");
    const campoSenha = elemento("senhaNovoUsuario");
    const campoPerfil = elemento("perfilNovoUsuario");
    const campoMatricula = elemento("matriculaNovoUsuario");
    if (!campoNome || !campoSenha || !campoPerfil || !campoMatricula) return;

    const nomeUsuarioNovo = campoNome.value.trim();
    const senha = campoSenha.value;
    const perfil = campoPerfil.value;
    const matricula = campoMatricula.value.trim();

    if (!nomeUsuarioNovo || !senha) {
        alert("Informe o nome de usuário e a senha.");
        return;
    }
    if (senha.length < 6) {
        alert("A senha deve ter pelo menos 6 caracteres.");
        return;
    }
    if (perfil === "USUARIO" && !matricula) {
        alert("Informe a matrícula da pessoa que utilizará esta conta.");
        return;
    }

    try {
        await api("/usuarios", {
            method: "POST",
            body: JSON.stringify({
                nomeUsuario: nomeUsuarioNovo,
                senha,
                perfil,
                matricula: matricula || null
            })
        });

        alert("Usuário cadastrado com sucesso!");
        campoNome.value = "";
        campoSenha.value = "";
        campoMatricula.value = "";
        await listarUsuarios();
    } catch (erro) {
        mostrarErro(erro);
    }
}
// -------------------------------------------------------------- EQUIPAMENTOS

async function listarEquipamentos() {
    const lista = elemento("listaEquipamentos");
    if (!lista) return;

    try {
        const equipamentos = await api("/equipamentos");
        equipamentosCache = Array.isArray(equipamentos) ? equipamentos : [];

        atualizarResumoEquipamentos(equipamentosCache);

        if (equipamentosCache.length === 0) {
            lista.innerHTML = lista.tagName === "TBODY"
                ? '<tr><td colspan="5">Nenhum equipamento cadastrado.</td></tr>'
                : "<p>Nenhum equipamento cadastrado.</p>";
            return;
        }

        if (lista.tagName === "TBODY") {
            lista.innerHTML = equipamentosCache.map(equipamento => `
                <tr>
                    <td>${escapar(equipamento.id)}</td>
                    <td>${escapar(equipamento.nome)}</td>
                    <td>${escapar(equipamento.tipo)}</td>
                    <td>
                        <span class="status ${equipamento.disponivel ? "disponivel" : "indisponivel"}">
                            ${equipamento.disponivel ? "Disponível" : "Indisponível"}
                        </span>
                    </td>
                    <td class="acoes">
                        ${perfilUsuario === "ADMIN" ? `
                            <button type="button" onclick="editarEquipamento(${Number(equipamento.id)})">Editar</button>
                            <button type="button" class="perigo" onclick="excluirEquipamento(${Number(equipamento.id)})">Excluir</button>
                        ` : '<span class="texto-secundario">Sem ações</span>'}
                    </td>
                </tr>
            `).join("");
        } else {
            lista.innerHTML = equipamentosCache.map(equipamento => `
                <div class="item">
                    <strong>${escapar(equipamento.nome)}</strong>
                    <p>ID: ${escapar(equipamento.id)}</p>
                    <p>Tipo: ${escapar(equipamento.tipo)}</p>
                    <p>Status: ${equipamento.disponivel ? "Disponível" : "Indisponível"}</p>
                    ${perfilUsuario === "ADMIN" ? `
                        <button type="button" onclick="editarEquipamento(${Number(equipamento.id)})">Editar</button>
                        <button type="button" class="perigo" onclick="excluirEquipamento(${Number(equipamento.id)})">Excluir</button>
                    ` : ""}
                </div>
            `).join("");
        }

        filtrarEquipamentos();
    } catch (erro) {
        lista.innerHTML = lista.tagName === "TBODY"
            ? `<tr><td colspan="5">${escapar(mensagemDeErro(erro))}</td></tr>`
            : `<p class="mensagem-erro">${escapar(mensagemDeErro(erro))}</p>`;
    }
}

function atualizarResumoEquipamentos(equipamentos) {
    const total = equipamentos.length;
    const disponiveis = equipamentos.filter(item => item.disponivel === true).length;
    definirTexto("totalEquipamentos", total);
    definirTexto("disponiveisEquipamentos", disponiveis);
    definirTexto("emprestadosEquipamentos", total - disponiveis);
}

function filtrarEquipamentos() {
    const campo = elemento("pesquisarEquipamento");
    const lista = elemento("listaEquipamentos");
    if (!campo || !lista || lista.tagName !== "TBODY") return;

    const termo = campo.value.trim().toLocaleLowerCase("pt-BR");
    const linhas = lista.querySelectorAll("tr");

    linhas.forEach(linha => {
        const corresponde = linha.textContent.toLocaleLowerCase("pt-BR").includes(termo);
        linha.style.display = corresponde ? "" : "none";
    });
}

async function adicionarEquipamento() {
    if (perfilUsuario !== "ADMIN") {
        alert("Apenas administradores podem cadastrar equipamentos.");
        return;
    }

    const campoNome = elemento("nomeEquipamento");
    const campoTipo = elemento("tipoEquipamento");
    const campoDisponivel = elemento("disponivelEquipamento");
    if (!campoNome || !campoTipo || !campoDisponivel) return;

    const nome = campoNome.value.trim();
    const tipo = campoTipo.value.trim();
    const disponivel = campoDisponivel.value === "true";

    if (!nome || !tipo) {
        alert("Preencha o nome e o tipo do equipamento.");
        return;
    }

    try {
        await api("/equipamentos", {
            method: "POST",
            body: JSON.stringify({ nome, tipo, disponivel })
        });
        alert("Equipamento cadastrado com sucesso!");
        campoNome.value = "";
        campoTipo.value = "";
        campoDisponivel.value = "true";
        await listarEquipamentos();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function editarEquipamento(id) {
    if (perfilUsuario !== "ADMIN") return;

    const atual = equipamentosCache.find(item => Number(item.id) === Number(id));
    const nome = prompt("Digite o novo nome do equipamento:", atual?.nome || "");
    if (nome === null || !nome.trim()) return;

    const tipo = prompt("Digite o novo tipo do equipamento:", atual?.tipo || "");
    if (tipo === null || !tipo.trim()) return;

    const disponivel = confirm("O equipamento está disponível?");
    try {
        await api(`/equipamentos/${id}`, {
            method: "PUT",
            body: JSON.stringify({ nome: nome.trim(), tipo: tipo.trim(), disponivel })
        });
        alert("Equipamento atualizado com sucesso!");
        await listarEquipamentos();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function excluirEquipamento(id) {
    if (perfilUsuario !== "ADMIN") return;
    if (!confirm("Tem certeza que deseja excluir este equipamento?")) return;

    try {
        await api(`/equipamentos/${id}`, { method: "DELETE" });
        alert("Equipamento excluído com sucesso!");
        await listarEquipamentos();
    } catch (erro) {
        mostrarErro(erro);
    }
}

// ------------------------------------------------------------------- PESSOAS

async function listarPessoas() {
    const lista = elemento("listaPessoas");
    if (!lista) return;
    if (perfilUsuario !== "ADMIN") {
        lista.innerHTML = "<p>Acesso permitido apenas para administradores.</p>";
        return;
    }

    try {
        const pessoas = await api("/pessoas");
        if (!Array.isArray(pessoas) || pessoas.length === 0) {
            lista.innerHTML = "<p>Nenhuma pessoa cadastrada.</p>";
            return;
        }

        lista.innerHTML = pessoas.map(pessoa => `
            <div class="item">
                <strong>${escapar(pessoa.nome)}</strong>
                <p>Matrícula: ${escapar(pessoa.matricula)}</p>
                <p>E-mail: ${escapar(pessoa.email)}</p>
                <div class="acoes">
                    <button type="button" onclick="editarPessoa('${escaparJs(pessoa.id)}')">Editar</button>
                    <button type="button" class="perigo" onclick="excluirPessoa('${escaparJs(pessoa.id)}')">Excluir</button>
                </div>
            </div>
        `).join("");
    } catch (erro) {
        lista.innerHTML = `<p class="mensagem-erro">${escapar(mensagemDeErro(erro))}</p>`;
    }
}

async function adicionarPessoa() {
    if (perfilUsuario !== "ADMIN") {
        alert("Apenas administradores podem cadastrar pessoas.");
        return;
    }

    const ids = ["nomePessoa", "matriculaPessoa", "emailPessoa", "nomeUsuarioPessoa", "senhaPessoa"];
    const campos = ids.map(elemento);
    if (campos.some(campo => !campo)) return;

    const [campoNome, campoMatricula, campoEmail, campoUsuario, campoSenha] = campos;
    const nome = campoNome.value.trim();
    const matricula = campoMatricula.value.trim();
    const email = campoEmail.value.trim();
    const nomeUsuarioNovo = campoUsuario.value.trim();
    const senha = campoSenha.value;

    if (!nome || !matricula || !email || !nomeUsuarioNovo || !senha) {
        alert("Preencha todos os dados da pessoa e de acesso.");
        return;
    }
    if (nomeUsuarioNovo.length < 3 || nomeUsuarioNovo.length > 50) {
        alert("O nome de usuário deve ter entre 3 e 50 caracteres.");
        return;
    }
    if (senha.length < 6 || senha.length > 72) {
        alert("A senha deve ter entre 6 e 72 caracteres.");
        return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        alert("Digite um e-mail válido.");
        return;
    }

    try {
        await api("/pessoas/com-acesso", {
            method: "POST",
            body: JSON.stringify({ nome, matricula, email, nomeUsuario: nomeUsuarioNovo, senha })
        });

        alert("Pessoa e conta de acesso cadastradas com sucesso!");
        campos.forEach(campo => campo.value = "");
        await listarPessoas();
        await listarUsuarios();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function editarPessoa(id) {
    if (perfilUsuario !== "ADMIN") return;

    const nome = prompt("Digite o novo nome:");
    if (nome === null || !nome.trim()) return;
    const matricula = prompt("Digite a nova matrícula:");
    if (matricula === null || !matricula.trim()) return;
    const email = prompt("Digite o novo e-mail:");
    if (email === null || !email.trim()) return;

    try {
        await api(`/pessoas/${encodeURIComponent(id)}`, {
            method: "PUT",
            body: JSON.stringify({ nome: nome.trim(), matricula: matricula.trim(), email: email.trim() })
        });
        alert("Pessoa atualizada com sucesso!");
        await listarPessoas();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function excluirPessoa(id) {
    if (perfilUsuario !== "ADMIN") return;
    if (!confirm("Tem certeza que deseja excluir esta pessoa?")) return;

    try {
        await api(`/pessoas/${encodeURIComponent(id)}`, { method: "DELETE" });
        alert("Pessoa excluída com sucesso!");
        await listarPessoas();
    } catch (erro) {
        mostrarErro(erro);
    }
}
// -------------------------------------------------------------- EQUIPAMENTOS

async function listarEquipamentos() {
    const lista = elemento("listaEquipamentos");
    if (!lista) return;

    try {
        const equipamentos = await api("/equipamentos");
        equipamentosCache = Array.isArray(equipamentos) ? equipamentos : [];

        atualizarResumoEquipamentos(equipamentosCache);

        if (equipamentosCache.length === 0) {
            lista.innerHTML = lista.tagName === "TBODY"
                ? '<tr><td colspan="5">Nenhum equipamento cadastrado.</td></tr>'
                : "<p>Nenhum equipamento cadastrado.</p>";
            return;
        }

        if (lista.tagName === "TBODY") {
            lista.innerHTML = equipamentosCache.map(equipamento => `
                <tr>
                    <td>${escapar(equipamento.id)}</td>
                    <td>${escapar(equipamento.nome)}</td>
                    <td>${escapar(equipamento.tipo)}</td>
                    <td>
                        <span class="status ${equipamento.disponivel ? "disponivel" : "indisponivel"}">
                            ${equipamento.disponivel ? "Disponível" : "Indisponível"}
                        </span>
                    </td>
                    <td class="acoes">
                        ${perfilUsuario === "ADMIN" ? `
                            <button type="button" onclick="editarEquipamento(${Number(equipamento.id)})">Editar</button>
                            <button type="button" class="perigo" onclick="excluirEquipamento(${Number(equipamento.id)})">Excluir</button>
                        ` : '<span class="texto-secundario">Sem ações</span>'}
                    </td>
                </tr>
            `).join("");
        } else {
            lista.innerHTML = equipamentosCache.map(equipamento => `
                <div class="item">
                    <strong>${escapar(equipamento.nome)}</strong>
                    <p>ID: ${escapar(equipamento.id)}</p>
                    <p>Tipo: ${escapar(equipamento.tipo)}</p>
                    <p>Status: ${equipamento.disponivel ? "Disponível" : "Indisponível"}</p>
                    ${perfilUsuario === "ADMIN" ? `
                        <button type="button" onclick="editarEquipamento(${Number(equipamento.id)})">Editar</button>
                        <button type="button" class="perigo" onclick="excluirEquipamento(${Number(equipamento.id)})">Excluir</button>
                    ` : ""}
                </div>
            `).join("");
        }

        filtrarEquipamentos();
    } catch (erro) {
        lista.innerHTML = lista.tagName === "TBODY"
            ? `<tr><td colspan="5">${escapar(mensagemDeErro(erro))}</td></tr>`
            : `<p class="mensagem-erro">${escapar(mensagemDeErro(erro))}</p>`;
    }
}

function atualizarResumoEquipamentos(equipamentos) {
    const total = equipamentos.length;
    const disponiveis = equipamentos.filter(item => item.disponivel === true).length;
    definirTexto("totalEquipamentos", total);
    definirTexto("disponiveisEquipamentos", disponiveis);
    definirTexto("emprestadosEquipamentos", total - disponiveis);
}

function filtrarEquipamentos() {
    const campo = elemento("pesquisarEquipamento");
    const lista = elemento("listaEquipamentos");
    if (!campo || !lista || lista.tagName !== "TBODY") return;

    const termo = campo.value.trim().toLocaleLowerCase("pt-BR");
    const linhas = lista.querySelectorAll("tr");

    linhas.forEach(linha => {
        const corresponde = linha.textContent.toLocaleLowerCase("pt-BR").includes(termo);
        linha.style.display = corresponde ? "" : "none";
    });
}

async function adicionarEquipamento() {
    if (perfilUsuario !== "ADMIN") {
        alert("Apenas administradores podem cadastrar equipamentos.");
        return;
    }

    const campoNome = elemento("nomeEquipamento");
    const campoTipo = elemento("tipoEquipamento");
    const campoDisponivel = elemento("disponivelEquipamento");
    if (!campoNome || !campoTipo || !campoDisponivel) return;

    const nome = campoNome.value.trim();
    const tipo = campoTipo.value.trim();
    const disponivel = campoDisponivel.value === "true";

    if (!nome || !tipo) {
        alert("Preencha o nome e o tipo do equipamento.");
        return;
    }

    try {
        await api("/equipamentos", {
            method: "POST",
            body: JSON.stringify({ nome, tipo, disponivel })
        });
        alert("Equipamento cadastrado com sucesso!");
        campoNome.value = "";
        campoTipo.value = "";
        campoDisponivel.value = "true";
        await listarEquipamentos();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function editarEquipamento(id) {
    if (perfilUsuario !== "ADMIN") return;

    const atual = equipamentosCache.find(item => Number(item.id) === Number(id));
    const nome = prompt("Digite o novo nome do equipamento:", atual?.nome || "");
    if (nome === null || !nome.trim()) return;

    const tipo = prompt("Digite o novo tipo do equipamento:", atual?.tipo || "");
    if (tipo === null || !tipo.trim()) return;

    const disponivel = confirm("O equipamento está disponível?");
    try {
        await api(`/equipamentos/${id}`, {
            method: "PUT",
            body: JSON.stringify({ nome: nome.trim(), tipo: tipo.trim(), disponivel })
        });
        alert("Equipamento atualizado com sucesso!");
        await listarEquipamentos();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function excluirEquipamento(id) {
    if (perfilUsuario !== "ADMIN") return;
    if (!confirm("Tem certeza que deseja excluir este equipamento?")) return;

    try {
        await api(`/equipamentos/${id}`, { method: "DELETE" });
        alert("Equipamento excluído com sucesso!");
        await listarEquipamentos();
    } catch (erro) {
        mostrarErro(erro);
    }
}

// ------------------------------------------------------------------- PESSOAS

async function listarPessoas() {
    const lista = elemento("listaPessoas");
    if (!lista) return;
    if (perfilUsuario !== "ADMIN") {
        lista.innerHTML = "<p>Acesso permitido apenas para administradores.</p>";
        return;
    }

    try {
        const pessoas = await api("/pessoas");
        if (!Array.isArray(pessoas) || pessoas.length === 0) {
            lista.innerHTML = "<p>Nenhuma pessoa cadastrada.</p>";
            return;
        }

        lista.innerHTML = pessoas.map(pessoa => `
            <div class="item">
                <strong>${escapar(pessoa.nome)}</strong>
                <p>Matrícula: ${escapar(pessoa.matricula)}</p>
                <p>E-mail: ${escapar(pessoa.email)}</p>
                <div class="acoes">
                    <button type="button" onclick="editarPessoa('${escaparJs(pessoa.id)}')">Editar</button>
                    <button type="button" class="perigo" onclick="excluirPessoa('${escaparJs(pessoa.id)}')">Excluir</button>
                </div>
            </div>
        `).join("");
    } catch (erro) {
        lista.innerHTML = `<p class="mensagem-erro">${escapar(mensagemDeErro(erro))}</p>`;
    }
}

async function adicionarPessoa() {
    if (perfilUsuario !== "ADMIN") {
        alert("Apenas administradores podem cadastrar pessoas.");
        return;
    }

    const ids = ["nomePessoa", "matriculaPessoa", "emailPessoa", "nomeUsuarioPessoa", "senhaPessoa"];
    const campos = ids.map(elemento);
    if (campos.some(campo => !campo)) return;

    const [campoNome, campoMatricula, campoEmail, campoUsuario, campoSenha] = campos;
    const nome = campoNome.value.trim();
    const matricula = campoMatricula.value.trim();
    const email = campoEmail.value.trim();
    const nomeUsuarioNovo = campoUsuario.value.trim();
    const senha = campoSenha.value;

    if (!nome || !matricula || !email || !nomeUsuarioNovo || !senha) {
        alert("Preencha todos os dados da pessoa e de acesso.");
        return;
    }
    if (nomeUsuarioNovo.length < 3 || nomeUsuarioNovo.length > 50) {
        alert("O nome de usuário deve ter entre 3 e 50 caracteres.");
        return;
    }
    if (senha.length < 6 || senha.length > 72) {
        alert("A senha deve ter entre 6 e 72 caracteres.");
        return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        alert("Digite um e-mail válido.");
        return;
    }

    try {
        await api("/pessoas/com-acesso", {
            method: "POST",
            body: JSON.stringify({ nome, matricula, email, nomeUsuario: nomeUsuarioNovo, senha })
        });

        alert("Pessoa e conta de acesso cadastradas com sucesso!");
        campos.forEach(campo => campo.value = "");
        await listarPessoas();
        await listarUsuarios();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function editarPessoa(id) {
    if (perfilUsuario !== "ADMIN") return;

    const nome = prompt("Digite o novo nome:");
    if (nome === null || !nome.trim()) return;
    const matricula = prompt("Digite a nova matrícula:");
    if (matricula === null || !matricula.trim()) return;
    const email = prompt("Digite o novo e-mail:");
    if (email === null || !email.trim()) return;

    try {
        await api(`/pessoas/${encodeURIComponent(id)}`, {
            method: "PUT",
            body: JSON.stringify({ nome: nome.trim(), matricula: matricula.trim(), email: email.trim() })
        });
        alert("Pessoa atualizada com sucesso!");
        await listarPessoas();
    } catch (erro) {
        mostrarErro(erro);
    }
}

async function excluirPessoa(id) {
    if (perfilUsuario !== "ADMIN") return;
    if (!confirm("Tem certeza que deseja excluir esta pessoa?")) return;

    try {
        await api(`/pessoas/${encodeURIComponent(id)}`, { method: "DELETE" });
        alert("Pessoa excluída com sucesso!");
        await listarPessoas();
    } catch (erro) {
        mostrarErro(erro);
    }
}
