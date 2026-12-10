"use strict";

let perfilUsuario = "";
let nomeUsuario = "";
let matriculaUsuario = null;

// ---------------------------------------------------------------- utilidades

function escapar(valor) {
    return String(valor ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

function escaparJs(valor) {
    return String(valor ?? "").replaceAll("\\", "\\\\").replaceAll("'", "\\'");
}

async function api(caminho, opcoes = {}) {
    const config = { ...opcoes, headers: { ...(opcoes.headers || {}) } };

    if (config.body !== undefined) {
        config.headers["Content-Type"] = "application/json";
    }

    const resposta = await fetch(caminho, config);

    if (resposta.status === 204) {
        return null;
    }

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
        } else if (typeof dados === "string" && dados.trim() !== "") {
            mensagem = dados;
        }

        throw new Error(mensagem);
    }

    return dados;
}

function mensagemDeErro(erro) {
    return erro instanceof Error ? erro.message : String(erro);
}

// ------------------------------------------------------------------- sessao

async function carregarPerfil() {
    try {
        const dados = await api("/usuario-atual");

        perfilUsuario = dados.perfil;
        nomeUsuario = dados.usuario;
        matriculaUsuario = dados.matricula;

        document.querySelectorAll(".somente-admin").forEach(elemento => {
            elemento.style.display = perfilUsuario === "ADMIN" ? "" : "none";
        });

        const rotulo = document.getElementById("usuarioLogado");
        if (rotulo) {
            rotulo.textContent = `${nomeUsuario} (${perfilUsuario})`;
        }

        const campoMatricula = document.getElementById("matriculaEmprestimo");
        if (campoMatricula && perfilUsuario !== "ADMIN" && matriculaUsuario) {
            campoMatricula.value = matriculaUsuario;
            campoMatricula.readOnly = true;
        }
    } catch (erro) {
        console.error("Erro ao carregar perfil:", erro);
        alert(mensagemDeErro(erro));
    }
}

document.addEventListener("DOMContentLoaded", () => {
    carregarPerfil();
    atualizarCampoMatriculaUsuario();
});

// ------------------------------------------------------------- gerenciamento de usuarios

function atualizarCampoMatriculaUsuario() {
    const perfil = document.getElementById("perfilNovoUsuario").value;
    const campo = document.getElementById("matriculaNovoUsuario");
    campo.required = perfil === "USUARIO";
    campo.placeholder = perfil === "USUARIO" ? "Matrícula já cadastrada em Pessoas" : "Matrícula (opcional)";
}

async function listarUsuarios() {
    try {
        const usuarios = await api("/usuarios");
        const lista = document.getElementById("listaUsuarios");
        if (usuarios.length === 0) {
            lista.innerHTML = "<p>Nenhum usuário cadastrado.</p>";
            return;
        }
        lista.innerHTML = usuarios.map(usuario => `
            <div class="item">
                <strong>${escapar(usuario.nomeUsuario)}</strong><br>
                Perfil: ${escapar(usuario.perfil)}<br>
                Matrícula: ${usuario.matricula ? escapar(usuario.matricula) : "Não vinculada"}
            </div>
        `).join("");
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function adicionarUsuario() {
    const nomeUsuario = document.getElementById("nomeNovoUsuario").value.trim();
    const senha = document.getElementById("senhaNovoUsuario").value;
    const perfil = document.getElementById("perfilNovoUsuario").value;
    const matricula = document.getElementById("matriculaNovoUsuario").value.trim();

    if (!nomeUsuario || !senha) {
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
            body: JSON.stringify({ nomeUsuario, senha, perfil, matricula: matricula || null })
        });
        alert("Usuário cadastrado com sucesso! Ele já pode entrar na tela de login.");
        document.getElementById("nomeNovoUsuario").value = "";
        document.getElementById("senhaNovoUsuario").value = "";
        document.getElementById("matriculaNovoUsuario").value = "";
        await listarUsuarios();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

// -------------------------------------------------------------- equipamentos

async function listarEquipamentos() {
    try {
        const equipamentos = await api("/equipamentos");
        const lista = document.getElementById("listaEquipamentos");

        if (equipamentos.length === 0) {
            lista.innerHTML = "<p>Nenhum equipamento cadastrado.</p>";
            return;
        }

        lista.innerHTML = equipamentos.map(equipamento => `
            <div class="item">
                <strong>${escapar(equipamento.nome)}</strong><br>
                ID: ${equipamento.id}<br>
                Tipo: ${escapar(equipamento.tipo)}<br>
                Disponível: ${equipamento.disponivel ? "Sim" : "Não"}<br>

                ${perfilUsuario === "ADMIN" ? `
                    <button onclick="editarEquipamento(${equipamento.id})">Editar</button>
                    <button class="perigo" onclick="excluirEquipamento(${equipamento.id})">Excluir</button>
                ` : ""}
            </div>
        `).join("");
    } catch (erro) {
        console.error("Erro ao listar equipamentos:", erro);
        alert(mensagemDeErro(erro));
    }
}

async function adicionarEquipamento() {
    const nome = document.getElementById("nomeEquipamento").value.trim();
    const tipo = document.getElementById("tipoEquipamento").value.trim();
    const disponivel = document.getElementById("disponivelEquipamento").value === "true";

    if (nome === "" || tipo === "") {
        alert("Preencha o nome e o tipo do equipamento.");
        return;
    }

    try {
        await api("/equipamentos", {
            method: "POST",
            body: JSON.stringify({ nome, tipo, disponivel })
        });

        alert("Equipamento adicionado com sucesso!");

        document.getElementById("nomeEquipamento").value = "";
        document.getElementById("tipoEquipamento").value = "";

        await listarEquipamentos();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function editarEquipamento(id) {
    const nome = prompt("Digite o novo nome do equipamento:");
    if (!nome) return;

    const tipo = prompt("Digite o novo tipo do equipamento:");
    if (!tipo) return;

    try {
        await api(`/equipamentos/${id}`, {
            method: "PUT",
            body: JSON.stringify({ nome, tipo, disponivel: true })
        });

        alert("Equipamento atualizado com sucesso!");
        await listarEquipamentos();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function excluirEquipamento(id) {
    if (!confirm("Tem certeza que deseja excluir este equipamento?")) {
        return;
    }

    try {
        await api(`/equipamentos/${id}`, { method: "DELETE" });
        alert("Equipamento excluído com sucesso!");
        await listarEquipamentos();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

// -------------------------------------------------------------------- pessoas

async function listarPessoas() {
    try {
        const pessoas = await api("/pessoas");
        const lista = document.getElementById("listaPessoas");

        if (pessoas.length === 0) {
            lista.innerHTML = "<p>Nenhuma pessoa cadastrada.</p>";
            return;
        }

        lista.innerHTML = pessoas.map(pessoa => `
            <div class="item">
                <strong>${escapar(pessoa.nome)}</strong><br>
                Matrícula: ${escapar(pessoa.matricula)}<br>
                E-mail: ${escapar(pessoa.email)}<br>

                <button onclick="editarPessoa('${escaparJs(pessoa.id)}')">Editar</button>
                <button class="perigo" onclick="excluirPessoa('${escaparJs(pessoa.id)}')">Excluir</button>
            </div>
        `).join("");
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function adicionarPessoa() {
    const nome = document.getElementById("nomePessoa").value.trim();
    const matricula = document.getElementById("matriculaPessoa").value.trim();
    const email = document.getElementById("emailPessoa").value.trim();
    const nomeUsuario = document.getElementById("nomeUsuarioPessoa").value.trim();
    const senha = document.getElementById("senhaPessoa").value;

    if (nome === "" || matricula === "" || email === "" || nomeUsuario === "" || senha === "") {
        alert("Preencha os dados pessoais, o nome de usuário e a senha.");
        return;
    }
    if (nomeUsuario.length < 3 || nomeUsuario.length > 50) {
        alert("O nome de usuário deve ter entre 3 e 50 caracteres.");
        return;
    }
    if (senha.length < 6 || senha.length > 72) {
        alert("A senha deve ter entre 6 e 72 caracteres.");
        return;
    }

    const formatoEmail = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!formatoEmail.test(email)) {
        alert("Digite um e-mail válido, como exemplo@email.com.");
        return;
    }

    try {
        await api("/pessoas/com-acesso", {
            method: "POST",
            body: JSON.stringify({ nome, matricula, email, nomeUsuario, senha })
        });

        alert("Pessoa e conta de acesso cadastradas com sucesso! Ela já pode entrar com o nome de usuário e a senha informados.");

        document.getElementById("nomePessoa").value = "";
        document.getElementById("matriculaPessoa").value = "";
        document.getElementById("emailPessoa").value = "";
        document.getElementById("nomeUsuarioPessoa").value = "";
        document.getElementById("senhaPessoa").value = "";
        await listarUsuarios();

        await listarPessoas();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function editarPessoa(id) {
    const nome = prompt("Digite o novo nome:");
    if (!nome) return;

    const matricula = prompt("Digite a nova matrícula:");
    if (!matricula) return;

    const email = prompt("Digite o novo e-mail:");
    if (!email) return;

    try {
        await api(`/pessoas/${encodeURIComponent(id)}`, {
            method: "PUT",
            body: JSON.stringify({ nome, matricula, email })
        });

        alert("Pessoa atualizada com sucesso!");
        await listarPessoas();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function excluirPessoa(id) {
    if (!confirm("Tem certeza que deseja excluir esta pessoa?")) {
        return;
    }

    try {
        await api(`/pessoas/${encodeURIComponent(id)}`, { method: "DELETE" });
        alert("Pessoa excluída com sucesso!");
        await listarPessoas();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

// ----------------------------------------------------------------- empretimos

async function listarEmprestimos() {
    const rota = perfilUsuario === "ADMIN" ? "/emprestimos" : "/emprestimos/meus";

    try {
        const emprestimos = await api(rota);
        const lista = document.getElementById("listaEmprestimos");

        if (emprestimos.length === 0) {
            lista.innerHTML = "<p>Não há empréstimos para exibir.</p>";
            return;
        }

        lista.innerHTML = emprestimos.map(emprestimo => `
            <div class="item">
                <strong>Empréstimo #${emprestimo.id}</strong><br>
                Equipamento: ${escapar(emprestimo.equipamentoNome)} (ID ${emprestimo.equipamentoId})<br>
                Pessoa: ${escapar(emprestimo.pessoaNome)} — matrícula ${escapar(emprestimo.matricula)}<br>
                Data do empréstimo: ${escapar(emprestimo.dataEmprestimo)}<br>
                Prazo de devolução: ${escapar(emprestimo.prazoDevolucao)}<br>
                Devolvido: ${emprestimo.devolvido ? "Sim" : "Não"}
                ${emprestimo.atrasado ? " — <strong>atrasado</strong>" : ""}<br>

                ${perfilUsuario === "ADMIN" && !emprestimo.devolvido
                    ? `<button onclick="registrarDevolucao(${emprestimo.id})">Registrar devolução</button>`
                    : ""}
            </div>
        `).join("");
    } catch (erro) {
        console.error("Erro ao listar empréstimos:", erro);
        document.getElementById("listaEmprestimos").innerHTML =
            `<p>${escapar(mensagemDeErro(erro))}</p>`;
    }
}

async function registrarDevolucao(id) {
    if (!confirm("Deseja registrar a devolução deste equipamento?")) {
        return;
    }

    try {
        await api(`/emprestimos/${id}/devolucao`, { method: "PATCH" });
        alert("Devolução registrada com sucesso!");
        await listarEmprestimos();
        await listarEquipamentos();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function adicionarEmprestimo() {
    const equipamentoId = document.getElementById("equipamentoEmprestimo").value;
    const matricula = document.getElementById("matriculaEmprestimo").value.trim();
    const dataEmprestimo = document.getElementById("dataEmprestimo").value;
    const prazoDevolucao = document.getElementById("prazoDevolucao").value;

    if (equipamentoId === "" || matricula === "" || dataEmprestimo === "" || prazoDevolucao === "") {
        alert("Preencha todas as informações do empréstimo.");
        return;
    }

    try {
        await api("/emprestimos", {
            method: "POST",
            body: JSON.stringify({
                equipamentoId: Number(equipamentoId),
                matricula,
                dataEmprestimo,
                prazoDevolucao
            })
        });

        alert("Empréstimo realizado com sucesso!");

        document.getElementById("equipamentoEmprestimo").value = "";
        document.getElementById("dataEmprestimo").value = "";
        document.getElementById("prazoDevolucao").value = "";

        if (perfilUsuario === "ADMIN") {
            document.getElementById("matriculaEmprestimo").value = "";
        }

        await listarEmprestimos();
        await listarEquipamentos();
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

async function listarEmprestimosAtrasados() {
    const lista = document.getElementById("listaEmprestimosAtrasados");

    try {
        const emprestimos = await api("/emprestimos/atrasados");

        if (emprestimos.length === 0) {
            lista.innerHTML = "<p>Não há empréstimos atrasados.</p>";
            return;
        }

        lista.innerHTML = emprestimos.map(emprestimo => `
            <div class="item">
                <strong>Empréstimo #${emprestimo.id}</strong><br>
                Equipamento: ${escapar(emprestimo.equipamentoNome)}<br>
                Pessoa: ${escapar(emprestimo.pessoaNome)} — matrícula ${escapar(emprestimo.matricula)}<br>
                Data do empréstimo: ${escapar(emprestimo.dataEmprestimo)}<br>
                Prazo de devolução: ${escapar(emprestimo.prazoDevolucao)}
            </div>
        `).join("");
    } catch (erro) {
        alert(mensagemDeErro(erro));
    }
}

function abrirFechar(idLista, funcaoListar) {
    const lista = document.getElementById(idLista);
    const estaFechada = getComputedStyle(lista).display === "none";

    if (estaFechada) {
        lista.style.display = "block";
        funcaoListar();
    } else {
        lista.style.display = "none";
    }
}
