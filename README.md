# jmail

A small **JavaMail / Tomcat-based webmail system**. It exposes a clean
single-page UI backed by Jakarta Servlet endpoints that talk to your real
mail provider over **SMTP** (send) and **IMAP** (read/list/delete).

- Built on **Jakarta Mail 2.1** (Eclipse Angus Mail provider)
- Servlets target the **Jakarta Servlet 6 / Tomcat 10.1** API
- Java 17+, Maven build, packages as a standard `WAR`
- Optional embedded Tomcat runner for local development

## Features

- Sign in to any IMAP/SMTP mailbox (Gmail, Outlook, Yahoo, iCloud, Zoho,
  Fastmail, AOL — or any custom server)
- Auto-detected server settings for known providers; fully overridable
- Browse folders, list inbox messages with unread state, sender, subject, date
- Read individual messages (text + HTML, sandboxed iframe rendering, attachments listed)
- Compose, reply, reply-all, forward (HTML or plain-text)
- Delete (flag + expunge) messages
- Session-based authentication; credentials never leave the server

## Project layout

```
src/main/java/com/example/jmail/
  model/                  — DTOs (MailAccount, EmailSummary, EmailContent, OutgoingMessage)
  service/MailService.java — Jakarta Mail wrapper (SMTP send, IMAP list/fetch/delete)
  service/ProviderHints.java — Default SMTP/IMAP servers per provider domain
  web/                     — Servlets: login, whoami, hints, folders, inbox, message, send
  dev/EmbeddedServer.java — Local-dev runner that boots Tomcat in-process
src/main/webapp/
  index.html, css/, js/   — Vanilla-JS single-page UI
  WEB-INF/web.xml         — Session/welcome-file/error config
src/test/java/             — JUnit 5 tests
```

## Build

```bash
mvn clean package
```

This produces `target/jmail.war`.

## Run — local development (embedded Tomcat)

The `dev` profile pulls in `tomcat-embed-core` and `tomcat-embed-jasper` and
runs `com.example.jmail.dev.EmbeddedServer`, which serves the webapp directly
from `src/main/webapp/`:

```bash
mvn -Pdev compile exec:java
```

Then open <http://localhost:8080>. Override the port with
`-Djmail.port=9090`.

## Run — deploy on a real Tomcat

`jmail.war` is a plain Servlet 6 / Jakarta EE 9+ web app, so deploy it on
**Tomcat 10.1+** (Tomcat 9 won't work because of the `jakarta.*` package
move):

```bash
cp target/jmail.war $CATALINA_HOME/webapps/
$CATALINA_HOME/bin/catalina.sh run
```

Open <http://localhost:8080/jmail>.

## Using it with common providers

When you sign in, the server fields (IMAP/SMTP host, port, TLS) auto-fill
from the email's domain for known providers. You can also expand
**Server settings** to override anything.

| Provider   | IMAP host                | IMAP | SMTP host                | SMTP | Notes                                  |
| ---------- | ------------------------ | ---- | ------------------------ | ---- | -------------------------------------- |
| Gmail      | `imap.gmail.com`         | 993  | `smtp.gmail.com`         | 587  | Use a Google **App Password** (2FA on) |
| Outlook    | `outlook.office365.com`  | 993  | `smtp-mail.outlook.com`  | 587  | App password if 2FA is enabled         |
| Yahoo      | `imap.mail.yahoo.com`    | 993  | `smtp.mail.yahoo.com`    | 587  | App password required                  |
| iCloud     | `imap.mail.me.com`       | 993  | `smtp.mail.me.com`       | 587  | App-specific password required         |
| Zoho       | `imap.zoho.com`          | 993  | `smtp.zoho.com`          | 587  |                                        |
| Fastmail   | `imap.fastmail.com`      | 993  | `smtp.fastmail.com`      | 587  | App password recommended               |

> Most major providers require **app-specific passwords** when 2FA is on.
> Generate one in the provider's account security UI and use it as the
> sign-in password.

## REST API

All endpoints expect/return JSON. The session is tracked via the standard
`JSESSIONID` cookie set on successful login.

| Method   | Path                                              | Description                         |
| -------- | ------------------------------------------------- | ----------------------------------- |
| `GET`    | `/api/hints?email=<addr>`                         | Default SMTP/IMAP servers           |
| `POST`   | `/api/login`                                      | `{email,password,...}` → 200 / 401  |
| `POST`   | `/api/logout`                                     | Invalidate session                  |
| `GET`    | `/api/whoami`                                     | Current sign-in info                |
| `GET`    | `/api/folders`                                    | All IMAP folders                    |
| `GET`    | `/api/inbox?folder=INBOX&offset=0&limit=25`       | Newest-first message list           |
| `GET`    | `/api/message?folder=INBOX&uid=<uid>`             | Full message body + attachments     |
| `DELETE` | `/api/message?folder=INBOX&uid=<uid>`             | Flag deleted + expunge              |
| `POST`   | `/api/send`                                       | `{to[],cc[],bcc[],subject,body,html}` |

### Login example

```bash
curl -c jar -X POST http://localhost:8080/api/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"me@gmail.com","password":"app-password-here"}'
```

### Send example

```bash
curl -b jar -X POST http://localhost:8080/api/send \
  -H 'Content-Type: application/json' \
  -d '{"to":["someone@example.com"],"subject":"Hi","body":"Hello from jmail"}'
```

## Security notes

- Credentials are kept only in server-side `HttpSession` memory. The HTTP
  session cookie is configured as `HttpOnly`. **Run jmail behind HTTPS** in
  any non-local deployment so the cookie and credentials are not sent over
  plaintext.
- Sessions expire after 30 minutes of inactivity (see `web.xml`).
- Inbound HTML email is rendered in a sandboxed `<iframe srcdoc>` to prevent
  the message from running scripts or navigating the host page.
- The server hits the upstream IMAP/SMTP host on each request rather than
  caching mail bodies on disk.

## Testing

```bash
mvn test
```

There's a small unit test for the provider-hint lookup. The IMAP/SMTP code
paths are best exercised end-to-end against a real account via the embedded
runner.

## License

MIT (or any license you prefer — adjust as needed for your project).
