/* jmail webmail client - vanilla JS */
(function () {
    "use strict";

    // ----- helpers -----
    const $ = (sel, root) => (root || document).querySelector(sel);
    const $$ = (sel, root) => Array.from((root || document).querySelectorAll(sel));

    function show(el) { if (el) el.hidden = false; }
    function hide(el) { if (el) el.hidden = true; }

    function escapeHtml(s) {
        if (s == null) return "";
        return String(s)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function fmtDate(ts) {
        if (!ts) return "";
        const d = new Date(ts);
        const now = new Date();
        const sameDay = d.toDateString() === now.toDateString();
        if (sameDay) return d.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
        const sameYear = d.getFullYear() === now.getFullYear();
        return d.toLocaleDateString([], sameYear
            ? { month: "short", day: "numeric" }
            : { year: "numeric", month: "short", day: "numeric" });
    }

    async function api(path, opts) {
        opts = opts || {};
        opts.headers = Object.assign({ "Accept": "application/json" }, opts.headers || {});
        if (opts.body && typeof opts.body !== "string") {
            opts.body = JSON.stringify(opts.body);
            opts.headers["Content-Type"] = "application/json";
        }
        const resp = await fetch(path, opts);
        let data;
        try { data = await resp.json(); }
        catch { data = null; }
        if (!resp.ok) {
            const err = new Error((data && data.error) || ("HTTP " + resp.status));
            err.status = resp.status;
            err.body = data;
            throw err;
        }
        return data;
    }

    // ----- state -----
    const state = {
        account: null,
        currentFolder: "INBOX",
        messages: [],
        currentUid: null,
    };

    // ----- views -----
    const loginView = $("#login-view");
    const mailboxView = $("#mailbox-view");
    const composeModal = $("#compose-modal");

    function showLogin() {
        show(loginView);
        hide(mailboxView);
    }
    function showMailbox() {
        hide(loginView);
        show(mailboxView);
    }

    // ----- login -----
    const loginForm = $("#login-form");
    const loginEmail = $("#login-email");
    const loginError = $("#login-error");

    let hintsTimer = null;
    loginEmail.addEventListener("input", () => {
        clearTimeout(hintsTimer);
        hintsTimer = setTimeout(applyHints, 350);
    });
    async function applyHints() {
        const email = loginEmail.value.trim();
        if (!email || !email.includes("@")) return;
        try {
            const h = await api("api/hints?email=" + encodeURIComponent(email));
            if (!h.known) return;
            const f = loginForm;
            if (!f.imapHost.value) f.imapHost.value = h.imapHost;
            if (!f.smtpHost.value) f.smtpHost.value = h.smtpHost;
            f.imapPort.value = h.imapPort;
            f.smtpPort.value = h.smtpPort;
            f.imapSsl.checked = !!h.imapSsl;
            f.smtpStartTls.checked = !!h.smtpStartTls;
        } catch { /* ignore */ }
    }

    loginForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        hide(loginError);
        const fd = new FormData(loginForm);
        const payload = {
            email: fd.get("email"),
            password: fd.get("password"),
            displayName: fd.get("displayName") || "",
            imapHost: fd.get("imapHost") || null,
            imapPort: fd.get("imapPort") ? Number(fd.get("imapPort")) : null,
            imapSsl: !!fd.get("imapSsl"),
            smtpHost: fd.get("smtpHost") || null,
            smtpPort: fd.get("smtpPort") ? Number(fd.get("smtpPort")) : null,
            smtpStartTls: !!fd.get("smtpStartTls"),
        };
        const submit = loginForm.querySelector("button[type=submit]");
        submit.disabled = true;
        submit.textContent = "Signing in...";
        try {
            await api("api/login", { method: "POST", body: payload });
            await bootstrapMailbox();
        } catch (err) {
            loginError.textContent = err.message;
            show(loginError);
        } finally {
            submit.disabled = false;
            submit.textContent = "Sign in";
        }
    });

    // ----- mailbox -----
    const foldersList = $("#folders");
    const messagesList = $("#messages");
    const folderName = $("#folder-name");
    const listStatus = $("#list-status");
    const readerPane = $("#reader-pane");
    const whoEl = $("#who");

    $("#refresh-btn").addEventListener("click", () => loadFolder(state.currentFolder));
    $("#logout-btn").addEventListener("click", async () => {
        try { await api("api/logout", { method: "POST" }); } catch { /* ignore */ }
        state.account = null;
        showLogin();
    });
    $("#compose-btn").addEventListener("click", () => openCompose());

    async function bootstrapMailbox() {
        const me = await api("api/whoami");
        state.account = me;
        whoEl.textContent = me.email;
        showMailbox();
        await loadFolders();
        await loadFolder("INBOX");
    }

    async function loadFolders() {
        try {
            const data = await api("api/folders");
            const folders = data.folders || [];
            // Always include INBOX even if listing fails to surface it.
            if (!folders.includes("INBOX")) folders.unshift("INBOX");
            foldersList.innerHTML = "";
            folders.forEach((name) => {
                const li = document.createElement("li");
                li.textContent = displayFolder(name);
                li.title = name;
                if (name === state.currentFolder) li.classList.add("active");
                li.addEventListener("click", () => loadFolder(name));
                foldersList.appendChild(li);
            });
        } catch (err) {
            foldersList.innerHTML = "<li class='muted small'>" + escapeHtml(err.message) + "</li>";
        }
    }

    function displayFolder(name) {
        if (!name) return "";
        const parts = name.split(/[/.]/);
        return parts[parts.length - 1];
    }

    async function loadFolder(name) {
        state.currentFolder = name;
        $$("#folders li").forEach((li) => li.classList.toggle("active", li.title === name));
        folderName.textContent = displayFolder(name);
        listStatus.textContent = "Loading...";
        messagesList.innerHTML = "";
        readerPane.innerHTML = "<div class='reader-empty muted'>Select a message to read.</div>";
        try {
            const data = await api("api/inbox?folder=" + encodeURIComponent(name) + "&limit=50");
            state.messages = data.messages || [];
            renderMessageList();
            listStatus.textContent = state.messages.length + " message" + (state.messages.length === 1 ? "" : "s");
        } catch (err) {
            listStatus.textContent = "";
            messagesList.innerHTML = "<li><span class='error'>" + escapeHtml(err.message) + "</span></li>";
        }
    }

    function renderMessageList() {
        messagesList.innerHTML = "";
        state.messages.forEach((m) => {
            const li = document.createElement("li");
            if (!m.seen) li.classList.add("unread");
            const fromLabel = m.fromName ? m.fromName : m.fromAddress;
            li.innerHTML =
                "<div class='row'>" +
                    "<span class='from'>" + escapeHtml(fromLabel) + "</span>" +
                    "<span class='date'>" + escapeHtml(fmtDate(m.sentAt || m.receivedAt)) + "</span>" +
                "</div>" +
                "<span class='subject'>" + escapeHtml(m.subject || "(no subject)") + "</span>";
            li.addEventListener("click", () => openMessage(m));
            li.dataset.uid = m.uid;
            messagesList.appendChild(li);
        });
    }

    async function openMessage(summary) {
        $$("#messages li").forEach((li) =>
            li.classList.toggle("active", String(summary.uid) === li.dataset.uid));
        readerPane.innerHTML = "<div class='reader-empty muted'>Loading...</div>";
        try {
            const params = new URLSearchParams({
                folder: state.currentFolder,
                uid: summary.uid,
                num: summary.messageNumber,
            });
            const m = await api("api/message?" + params.toString());
            state.currentUid = summary.uid;
            renderMessage(m);
            // Mark as read locally too
            summary.seen = true;
            renderMessageList();
            $$("#messages li").forEach((li) =>
                li.classList.toggle("active", String(summary.uid) === li.dataset.uid));
        } catch (err) {
            readerPane.innerHTML = "<p class='error'>" + escapeHtml(err.message) + "</p>";
        }
    }

    function renderMessage(m) {
        const fromLabel = m.fromName
            ? m.fromName + " <" + m.fromAddress + ">"
            : m.fromAddress;
        let bodyHtml;
        if (m.htmlBody) {
            // Render HTML inside a sandboxed iframe to prevent script execution.
            bodyHtml = "<div class='reader-body'><iframe sandbox srcdoc=\""
                + escapeHtml(m.htmlBody) + "\"></iframe></div>";
        } else {
            bodyHtml = "<div class='reader-body'><pre>" + escapeHtml(m.textBody || "") + "</pre></div>";
        }
        let attachHtml = "";
        if (m.attachments && m.attachments.length > 0) {
            attachHtml = "<div class='attachments'><h3>Attachments</h3><ul>" +
                m.attachments.map((a) =>
                    "<li><span>" + escapeHtml(a.filename) + "</span>" +
                    "<span class='muted'>" + escapeHtml(a.contentType) + " · " + formatBytes(a.size) + "</span></li>"
                ).join("") +
                "</ul></div>";
        }
        readerPane.innerHTML =
            "<div class='reader-header'>" +
                "<h2>" + escapeHtml(m.subject || "(no subject)") + "</h2>" +
            "</div>" +
            "<div class='reader-meta'>" +
                "<div><strong>From:</strong>" + escapeHtml(fromLabel) + "</div>" +
                (m.to && m.to.length ? "<div><strong>To:</strong>" + escapeHtml(m.to.join(", ")) + "</div>" : "") +
                (m.cc && m.cc.length ? "<div><strong>Cc:</strong>" + escapeHtml(m.cc.join(", ")) + "</div>" : "") +
                "<div><strong>Date:</strong>" +
                    escapeHtml(new Date(m.sentAt || m.receivedAt || Date.now()).toLocaleString()) + "</div>" +
            "</div>" +
            "<div class='reader-actions'>" +
                "<button class='btn' id='reply-btn'>Reply</button>" +
                "<button class='btn' id='reply-all-btn'>Reply all</button>" +
                "<button class='btn' id='forward-btn'>Forward</button>" +
                "<button class='btn' id='delete-btn'>Delete</button>" +
            "</div>" +
            bodyHtml +
            attachHtml;

        $("#reply-btn").addEventListener("click", () => openCompose({ replyTo: m, mode: "reply" }));
        $("#reply-all-btn").addEventListener("click", () => openCompose({ replyTo: m, mode: "replyAll" }));
        $("#forward-btn").addEventListener("click", () => openCompose({ replyTo: m, mode: "forward" }));
        $("#delete-btn").addEventListener("click", () => deleteCurrent(m.uid));
    }

    function formatBytes(n) {
        if (n == null || n < 0) return "?";
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return (n / 1024).toFixed(1) + " KB";
        return (n / (1024 * 1024)).toFixed(1) + " MB";
    }

    async function deleteCurrent(uid) {
        if (!confirm("Delete this message?")) return;
        try {
            const params = new URLSearchParams({ folder: state.currentFolder, uid });
            await api("api/message?" + params.toString(), { method: "DELETE" });
            await loadFolder(state.currentFolder);
        } catch (err) {
            alert("Delete failed: " + err.message);
        }
    }

    // ----- compose -----
    const composeForm = $("#compose-form");
    const composeError = $("#compose-error");

    $$("#compose-modal [data-close]").forEach((el) =>
        el.addEventListener("click", () => closeCompose()));

    function openCompose(opts) {
        opts = opts || {};
        composeForm.reset();
        hide(composeError);
        if (opts.replyTo) {
            const m = opts.replyTo;
            const subj = m.subject || "";
            if (opts.mode === "forward") {
                composeForm.subject.value = /^fwd:/i.test(subj) ? subj : "Fwd: " + subj;
                composeForm.body.value =
                    "\n\n---------- Forwarded message ----------\n" +
                    "From: " + (m.fromName ? m.fromName + " <" + m.fromAddress + ">" : m.fromAddress) + "\n" +
                    "Date: " + new Date(m.sentAt || m.receivedAt || Date.now()).toLocaleString() + "\n" +
                    "Subject: " + (m.subject || "") + "\n" +
                    (m.to && m.to.length ? "To: " + m.to.join(", ") + "\n" : "") +
                    "\n" + (m.textBody || "");
            } else {
                composeForm.to.value = m.fromAddress;
                composeForm.subject.value = /^re:/i.test(subj) ? subj : "Re: " + subj;
                if (opts.mode === "replyAll" && m.to) {
                    const others = (m.to || []).concat(m.cc || []);
                    composeForm.cc.value = others.join(", ");
                }
                composeForm.body.value =
                    "\n\nOn " + new Date(m.sentAt || m.receivedAt || Date.now()).toLocaleString() +
                    ", " + (m.fromName ? m.fromName : m.fromAddress) + " wrote:\n> " +
                    (m.textBody || "").split("\n").join("\n> ");
            }
        }
        show(composeModal);
        setTimeout(() => composeForm.to.focus(), 50);
    }
    function closeCompose() { hide(composeModal); }

    composeForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        hide(composeError);
        const fd = new FormData(composeForm);
        const splitAddrs = (s) => (s || "").split(/[,;]/).map((x) => x.trim()).filter(Boolean);
        const payload = {
            to: splitAddrs(fd.get("to")),
            cc: splitAddrs(fd.get("cc")),
            bcc: splitAddrs(fd.get("bcc")),
            subject: fd.get("subject") || "",
            body: fd.get("body") || "",
            html: !!fd.get("html"),
        };
        const submit = composeForm.querySelector("button[type=submit]");
        submit.disabled = true;
        submit.textContent = "Sending...";
        try {
            await api("api/send", { method: "POST", body: payload });
            closeCompose();
        } catch (err) {
            composeError.textContent = err.message;
            show(composeError);
        } finally {
            submit.disabled = false;
            submit.textContent = "Send";
        }
    });

    // ----- bootstrap -----
    (async function init() {
        try {
            await api("api/whoami");
            await bootstrapMailbox();
        } catch {
            showLogin();
        }
    })();
})();
