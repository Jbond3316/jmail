# jmail

JavaMail + Tomcat mail system that can:
- send outbound email through SMTP
- fetch inbox previews through IMAP
- expose HTTP endpoints and a simple JSP dashboard

## Stack

- Java 17
- Maven (WAR packaging)
- Jakarta Servlet API 6 (Tomcat 10+)
- Jakarta Mail API + Angus Mail implementation

## Endpoints

- `GET /api/health` -> service health
- `POST /api/send` -> send email (`to`, `subject`, `body`)
- `GET /api/inbox?limit=20` -> fetch latest inbox previews

## Required environment variables

Set these before starting Tomcat:

```bash
export SMTP_HOST="smtp.example.com"
export SMTP_PORT="587"
export SMTP_USERNAME="mailer@example.com"
export SMTP_PASSWORD="secret"
export SMTP_STARTTLS="true"
export SMTP_SSL="false"

export IMAP_HOST="imap.example.com"
export IMAP_PORT="993"
export IMAP_USERNAME="mailer@example.com"
export IMAP_PASSWORD="secret"
export IMAP_SSL="true"
```

Optional:

```bash
export MAIL_FROM="mailer@example.com"
export IMAP_FOLDER="INBOX"
export DEFAULT_FETCH_LIMIT="20"
```

## Build

```bash
mvn clean package
```

Build output:
- `target/jmail.war`

## Run with Tomcat 10 (example)

1. Build the WAR:
   ```bash
   mvn clean package
   ```
2. Copy `target/jmail.war` to your Tomcat `webapps/` directory.
3. Start Tomcat.
4. Open:
   - `http://localhost:8080/jmail/`

## Notes

- This project expects authenticated SMTP and IMAP connections.
- Use app-specific passwords when your mail provider requires them.
- For production deliverability, configure SPF, DKIM, and DMARC on your sending domain.
