[![Atlas Assist. Ask about a payment by phone and get an answer from real data. Spring Boot and voice AI.](docs/images/banner.png)](#run-it)

<div align="center">

**A Spring Boot backend that looks into payments and opens support cases.**<br>
Use the REST API, or call it on the phone and just ask. Runs on your machine with demo data.

### [Run it →](#run-it)

[How it works](#how-it-works) · [API guide](docs/api.md) · [Voice demo](docs/voice.md) · [Design](docs/design.md)

</div>

## How it works

![A phone call goes through Asterisk, and an API client comes in over REST. Both reach the Atlas Assist Spring Boot app, which uses DeepSeek for speech and chat, and stores accounts and cases in PostgreSQL, with one case per request key.](docs/images/architecture.png)

Four things it's careful about:

- **The AI never makes up a result.** The model picks which lookup to run, but answers come from checked data in the backend.
- **Customers stay separate.** Who you are comes from your token, never from the request. Someone else's account looks exactly like one that doesn't exist.
- **Sending a request twice is safe.** The same request key gives you the same case, even if two arrive at once.
- **"Provider down" isn't "payment missing".** If the provider can't answer, nothing is recorded.

[Why it's built this way](docs/design.md)

## Run it

You need Docker with Docker Compose.

```bash
docker compose up --build -d
```

Open http://localhost:8080/swagger-ui.html, choose **Authorize**, and enter `atlas-assist-tenant-a`. Or use the terminal:

```bash
curl -X POST http://localhost:8080/api/payment-investigations \
  -H "Authorization: Bearer atlas-assist-tenant-a" \
  -H "Content-Type: application/json" \
  -d '{"accountNumber": "ACC-1001", "paymentReference": "PAY-APPLIED-NO-TOKEN"}'
```

That payment went through without a token, so it can become a support case. [Try the other outcomes](docs/api.md), or [run it with Maven](docs/running.md).

## Call it

Set `DEEPSEEK_API_KEY` before you start, connect the Zoiper phone app, and dial **7000**. Say the account and payment reference, then say yes to open a case. Speech and chat calls are billed by DeepSeek.

[Set up the phone](docs/voice.md)

## Tests

```bash
./mvnw clean verify
```

They need Docker, and run against a real PostgreSQL. [What they cover](docs/running.md#tests-and-verification)

**Built with** Java 17 · Spring Boot 3.5 · Spring AI 1.1 · DeepSeek · Asterisk · PostgreSQL 17 · Flyway · Testcontainers

## Good to know

This is a local demo, not a production phone system. The payment provider and notifications are predictable stand-ins, and the demo tokens are public on purpose. Replace them before using any of this for real.

## Who made this

**Ian Dancan** ([@your_javaguy](https://www.youtube.com/@your_javaguy)), a backend engineer in Nairobi who teaches Java and Spring Boot.
