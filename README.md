# JMail

JMail is a JavaMail/Jakarta Mail web application packaged as a WAR for Apache
Tomcat. It provides a small browser form and a form-encoded HTTP endpoint for
sending plain-text email through an SMTP server.

## What is included

- Maven WAR project for Tomcat 11+ / Jakarta Servlet 6.1.
- Jakarta Mail implementation through Eclipse Angus Mail.
- Environment- and Tomcat-init-parameter based SMTP configuration.
- Token-gated `/send` endpoint to avoid deploying an unauthenticated open relay.
- Recipient, subject, body, and header-injection validation.
- `/health` endpoint for configuration readiness checks.
- Unit tests for configuration loading and message generation.

## Requirements

- JDK 17 or newer.
- Maven 3.9 or newer.
- Apache Tomcat 11 or newer.
- Access to an SMTP provider with authenticated SMTP credentials.

## Build

```bash
mvn test
mvn package
```

The deployable artifact is created at:

```text
target/jmail.war
```

Copy that WAR into Tomcat's `webapps/` directory, or deploy it with your normal
Tomcat deployment process.

## Configuration

Configuration can be supplied through environment variables or equivalent
Tomcat context init parameters. Environment variables are usually simplest for
containerized deployments.

| Environment variable | Tomcat init parameter | Default | Description |
| --- | --- | --- | --- |
| `MAIL_SMTP_HOST` | `mail.smtp.host` | Required | SMTP server hostname. |
| `MAIL_SMTP_PORT` | `mail.smtp.port` | `587` | SMTP server port. |
| `MAIL_SMTP_USERNAME` / `MAIL_SMTP_USER` | `mail.smtp.username` | Required when auth is enabled | SMTP username. |
| `MAIL_SMTP_PASSWORD` | `mail.smtp.password` | Required when auth is enabled | SMTP password. |
| `MAIL_FROM_ADDRESS` / `MAIL_FROM` | `mail.from.address` | Required | Sender email address. |
| `MAIL_FROM_NAME` | `mail.from.name` | `JMail` | Sender display name. |
| `MAIL_SMTP_AUTH` | `mail.smtp.auth` | `true` when username is set | Enables SMTP authentication. |
| `MAIL_SMTP_STARTTLS` | `mail.smtp.starttls.enable` | `true` | Enables and requires STARTTLS. |
| `MAIL_SMTP_SSL` | `mail.smtp.ssl.enable` | `false` | Enables implicit SMTP-over-SSL. |
| `MAIL_SMTP_TIMEOUT_MS` | `mail.smtp.timeoutMillis` | `10000` | Default read timeout in milliseconds. |
| `MAIL_SMTP_CONNECTION_TIMEOUT_MS` | `mail.smtp.connectionTimeoutMillis` | `10000` | Connection timeout in milliseconds. |
| `MAIL_SMTP_WRITE_TIMEOUT_MS` | `mail.smtp.writeTimeoutMillis` | `10000` | Write timeout in milliseconds. |
| `MAIL_REQUIRE_TOKEN` | `mail.requireToken` | `true` | Require a token for `/send`. |
| `MAIL_ADMIN_TOKEN` | `mail.admin.token` | Required unless token auth is disabled | Shared secret accepted in the form field or `X-Mail-Token` header. |

Example Tomcat `setenv.sh`:

```bash
export MAIL_SMTP_HOST=smtp.example.com
export MAIL_SMTP_PORT=587
export MAIL_SMTP_USERNAME=mailer@example.com
export MAIL_SMTP_PASSWORD='change-me'
export MAIL_FROM_ADDRESS=noreply@example.com
export MAIL_FROM_NAME='Example Mailer'
export MAIL_ADMIN_TOKEN='generate-a-long-random-secret'
```

For local testing with a local SMTP sink such as MailHog, you can explicitly
disable SMTP auth and token checks:

```bash
export MAIL_SMTP_HOST=localhost
export MAIL_SMTP_PORT=1025
export MAIL_SMTP_AUTH=false
export MAIL_REQUIRE_TOKEN=false
export MAIL_FROM_ADDRESS=dev@example.com
```

Only use `MAIL_REQUIRE_TOKEN=false` in isolated development environments.

## Endpoints

### `GET /`

Shows the browser form.

### `POST /send`

Sends a plain-text email. The endpoint accepts
`application/x-www-form-urlencoded` fields:

- `token`
- `to`
- `cc`
- `bcc`
- `replyTo`
- `subject`
- `body`

The token may also be supplied as the `X-Mail-Token` HTTP header.

Example:

```bash
curl -i -X POST 'https://mail.example.com/jmail/send' \
  -H "X-Mail-Token: $MAIL_ADMIN_TOKEN" \
  --data-urlencode 'to=alice@example.com' \
  --data-urlencode 'subject=Hello from JMail' \
  --data-urlencode 'body=This message was sent through Tomcat and Jakarta Mail.'
```

### `GET /health`

Returns `200` when required configuration is present and `503` when the app is
misconfigured.

## Deliverability checklist

Before sending real production mail:

1. Configure SPF for the SMTP provider that sends mail for your domain.
2. Configure DKIM signing with your provider.
3. Publish a DMARC policy, starting with monitoring if this is a new domain.
4. Use a real sender domain that aligns with SPF/DKIM.
5. Handle bounces and complaints through your SMTP/email provider.
6. Do not use this app as a marketing sender without consent management and an
   unsubscribe process.
