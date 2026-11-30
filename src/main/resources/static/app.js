// SPA do Jogadores (View do MVC): consome a API REST deste mesmo serviço.
// O token fica no sessionStorage: some ao fechar a aba.

const CHAVE_SESSAO = "jogadores.sessao";

const $ = (id) => document.getElementById(id);

// Ações sobre um jogador específico: o AutorizacaoService exige o jogador-alvo nelas.
const ACOES_COM_ALVO = ["CONSULTAR_DADOS", "ATUALIZAR_DADOS", "REDEFINIR_SENHA"];

function lerSessao() {
    try {
        return JSON.parse(sessionStorage.getItem(CHAVE_SESSAO));
    } catch {
        return null;
    }
}

function salvarSessao(sessao) {
    sessionStorage.setItem(CHAVE_SESSAO, JSON.stringify(sessao));
}

function limparSessao() {
    sessionStorage.removeItem(CHAVE_SESSAO);
    limparPainel();
}

function mostrarMensagem(texto, tipo = "sucesso") {
    const caixa = $("mensagem");
    caixa.textContent = texto;
    caixa.className = "mensagem " + tipo;
    caixa.hidden = false;
}

function esconderMensagem() {
    $("mensagem").hidden = true;
}

// Chamada à API: devolve o JSON (ou null em 204) e lança Error com a mensagem do ErroResponse.
async function api(metodo, caminho, corpo) {
    const headers = {};
    const sessao = lerSessao();
    if (sessao) headers["Authorization"] = "Bearer " + sessao.token;
    if (corpo !== undefined) headers["Content-Type"] = "application/json";

    const resposta = await fetch(caminho, {
        method: metodo,
        headers,
        body: corpo !== undefined ? JSON.stringify(corpo) : undefined,
    });

    const texto = await resposta.text();
    const dados = texto ? JSON.parse(texto) : null;

    if (!resposta.ok) {
        // 401 sem corpo vem do filtro de segurança: token inválido, expirado ou revogado.
        // 401 com mensagem (ex.: "Senha atual incorreta") é erro da operação, e a sessão continua.
        if (resposta.status === 401 && sessao && !dados) {
            limparSessao();
            mostrarTela();
            throw new Error("Sessão expirada ou inválida. Entre novamente.");
        }
        throw new Error((dados && dados.mensagem) || "Erro " + resposta.status);
    }
    return dados;
}

function dadosDoFormulario(form) {
    return Object.fromEntries(new FormData(form).entries());
}

// ---------- Telas ----------

function mostrarTela() {
    const sessao = lerSessao();
    $("tela-entrada").hidden = !!sessao;
    $("tela-painel").hidden = !sessao;
    if (sessao) carregarPainel();
}

function trocarAba(aba) {
    document.querySelectorAll(".aba").forEach((b) => b.classList.toggle("ativa", b.dataset.aba === aba));
    $("form-login").hidden = aba !== "login";
    $("form-cadastro").hidden = aba !== "cadastro";
    esconderMensagem();
}

async function carregarPainel() {
    const sessao = lerSessao();
    try {
        const jogador = await api("GET", "/jogadores/" + sessao.jogadorId);
        const dl = $("dados-jogador");
        dl.replaceChildren();
        const campos = [
            ["ID", jogador.id],
            ["Nome", jogador.nome],
            ["E-mail", jogador.email],
            ["Papel", jogador.papel],
            ["Cadastro", new Date(jogador.dataCriacao).toLocaleString("pt-BR")],
        ];
        for (const [rotulo, valor] of campos) {
            const dt = document.createElement("dt");
            dt.textContent = rotulo;
            const dd = document.createElement("dd");
            dd.textContent = valor;
            dl.append(dt, dd);
        }

        $("form-preferencias").preferencias.value = jogador.preferencias || "";

        const ehAdmin = jogador.papel === "ADMIN";
        $("painel-admin").hidden = !ehAdmin;
        if (ehAdmin) listarJogadores();
    } catch (erro) {
        mostrarMensagem(erro.message, "erro");
    }
}

async function listarJogadores() {
    try {
        const jogadores = await api("GET", "/jogadores");
        const corpo = $("lista-jogadores");
        corpo.replaceChildren();
        for (const j of jogadores) {
            const tr = document.createElement("tr");
            for (const valor of [j.id, j.nome, j.email, j.papel]) {
                const td = document.createElement("td");
                td.textContent = valor;
                tr.append(td);
            }
            corpo.append(tr);
        }
    } catch (erro) {
        mostrarMensagem(erro.message, "erro");
    }
}

// ---------- Ações ----------

async function entrar(email, senha) {
    const token = await api("POST", "/auth/login", { email, senha });
    salvarSessao({ token: token.token, jogadorId: token.jogadorId });
    mostrarTela();
}

$("form-login").addEventListener("submit", async (e) => {
    e.preventDefault();
    const { email, senha } = dadosDoFormulario(e.target);
    try {
        await entrar(email, senha);
        e.target.reset();
        esconderMensagem();
    } catch (erro) {
        mostrarMensagem(erro.message, "erro");
    }
});

$("form-cadastro").addEventListener("submit", async (e) => {
    e.preventDefault();
    const dados = dadosDoFormulario(e.target);
    try {
        await api("POST", "/jogadores", dados);
        await entrar(dados.email, dados.senha);
        e.target.reset();
        mostrarMensagem("Cadastro realizado. Bem-vindo, " + dados.nome + "!");
    } catch (erro) {
        mostrarMensagem(erro.message, "erro");
    }
});

$("form-preferencias").addEventListener("submit", async (e) => {
    e.preventDefault();
    const { preferencias } = dadosDoFormulario(e.target);
    try {
        await api("PUT", "/jogadores/" + lerSessao().jogadorId, { preferencias });
        mostrarMensagem("Preferências salvas.");
    } catch (erro) {
        mostrarMensagem(erro.message, "erro");
    }
});

$("form-senha").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        await api("PUT", "/auth/senha", dadosDoFormulario(e.target));
        e.target.reset();
        limparSessao();
        trocarAba("login");
        mostrarTela();
        mostrarMensagem("Senha alterada. Entre novamente com a nova senha.");
    } catch (erro) {
        mostrarMensagem(erro.message, "erro");
    }
});

$("form-autorizacao").addEventListener("submit", async (e) => {
    e.preventDefault();
    const { acao, jogadorIdAlvo } = dadosDoFormulario(e.target);
    const corpo = { acao };
    if (jogadorIdAlvo) corpo.jogadorIdAlvo = Number(jogadorIdAlvo);
    const resultado = $("resultado-autorizacao");
    try {
        const r = await api("POST", "/autorizacoes/verificar", corpo);
        resultado.textContent = r.permitida ? "✔ Permitida" : "✖ Negada";
        resultado.className = "resultado " + (r.permitida ? "sucesso" : "erro");
        resultado.hidden = false;
        esconderMensagem();
    } catch (erro) {
        resultado.hidden = true;
        mostrarMensagem(erro.message, "erro");
    }
});

// Remove da tela tudo o que veio da sessão, para não aparecer ao entrar com outro usuário.
function limparPainel() {
    $("dados-jogador").replaceChildren();
    $("lista-jogadores").replaceChildren();
    $("painel-admin").hidden = true;
    $("resultado-autorizacao").hidden = true;
    $("form-preferencias").reset();
    $("form-senha").reset();
    $("form-autorizacao").reset();
    atualizarCampoAlvo();
}

function atualizarCampoAlvo() {
    const form = $("form-autorizacao");
    const exige = ACOES_COM_ALVO.includes(form.acao.value);
    form.jogadorIdAlvo.required = exige;
    $("rotulo-alvo").textContent = exige ? "Jogador-alvo (obrigatório)" : "Jogador-alvo (opcional)";
}

$("form-autorizacao").acao.addEventListener("change", atualizarCampoAlvo);

$("botao-sair").addEventListener("click", () => {
    limparSessao();
    trocarAba("login");
    mostrarTela();
});

$("botao-listar").addEventListener("click", listarJogadores);

document.querySelectorAll(".aba").forEach((b) => b.addEventListener("click", () => trocarAba(b.dataset.aba)));

atualizarCampoAlvo();
mostrarTela();
