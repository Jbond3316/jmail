<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>JMail</title>
    <style>
        body {
            font-family: Arial, sans-serif;
            margin: 2rem;
            max-width: 900px;
        }
        h1, h2 {
            margin-bottom: 0.6rem;
        }
        form, .panel {
            border: 1px solid #ddd;
            border-radius: 8px;
            padding: 1rem;
            margin-bottom: 1rem;
        }
        label {
            display: block;
            margin-top: 0.6rem;
            font-weight: 600;
        }
        input, textarea, button {
            width: 100%;
            padding: 0.6rem;
            margin-top: 0.3rem;
            box-sizing: border-box;
        }
        button {
            cursor: pointer;
            margin-top: 1rem;
        }
        pre {
            background: #f7f7f7;
            padding: 0.8rem;
            white-space: pre-wrap;
            border-radius: 6px;
            border: 1px solid #eee;
        }
        .message {
            border-bottom: 1px solid #ececec;
            padding: 0.8rem 0;
        }
        .meta {
            color: #666;
            font-size: 0.9rem;
        }
    </style>
</head>
<body>
<h1>JMail (JavaMail + Tomcat)</h1>

<form id="sendForm">
    <h2>Send mail</h2>
    <label for="to">To</label>
    <input id="to" name="to" type="email" required />

    <label for="subject">Subject</label>
    <input id="subject" name="subject" type="text" required />

    <label for="body">Body</label>
    <textarea id="body" name="body" rows="8" required></textarea>

    <button type="submit">Send</button>
    <pre id="sendResult">Waiting...</pre>
</form>

<div class="panel">
    <h2>Inbox preview</h2>
    <label for="limit">Messages to fetch</label>
    <input id="limit" type="number" min="1" max="100" value="20" />
    <button id="refreshInbox" type="button">Refresh inbox</button>
    <div id="inboxResult"></div>
</div>

<script>
    const sendForm = document.getElementById("sendForm");
    const sendResult = document.getElementById("sendResult");
    const refreshBtn = document.getElementById("refreshInbox");
    const inboxResult = document.getElementById("inboxResult");

    sendForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const formData = new FormData(sendForm);
        const body = new URLSearchParams(formData);

        const response = await fetch("api/send", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });

        const payload = await response.text();
        sendResult.textContent = payload;
    });

    refreshBtn.addEventListener("click", loadInbox);

    async function loadInbox() {
        const limit = document.getElementById("limit").value || "20";
        const response = await fetch("api/inbox?limit=" + encodeURIComponent(limit));
        const payload = await response.json();

        if (payload.status !== "ok") {
            inboxResult.innerHTML = "<pre>" + JSON.stringify(payload, null, 2) + "</pre>";
            return;
        }

        if (!payload.messages.length) {
            inboxResult.innerHTML = "<p>No messages found.</p>";
            return;
        }

        inboxResult.innerHTML = payload.messages.map((message) => `
            <div class="message">
                <div><strong>${escapeHtml(message.subject)}</strong></div>
                <div class="meta">From: ${escapeHtml(message.from)} | ${escapeHtml(message.sentAt)}</div>
                <div>${escapeHtml(message.preview)}</div>
            </div>
        `).join("");
    }

    function escapeHtml(raw) {
        return String(raw)
            .replaceAll("&", "&amp;")
            .replaceAll("<", "&lt;")
            .replaceAll(">", "&gt;")
            .replaceAll("\"", "&quot;")
            .replaceAll("'", "&#39;");
    }
</script>
</body>
</html>
