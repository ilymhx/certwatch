# CertWatch

A small Java tool that checks how many days are left before the TLS/SSL
certificates of your websites expire. It checks all hosts in parallel and
tells you which ones are healthy, expired, or unreachable.

## Why

An expired certificate takes a website down without warning. CertWatch reads
the list of your domains from a file and reports the status of each one, so
you can renew certificates before your visitors see an error.

## Features

- Reads the expiry date of the certificate each host actually serves
- Checks many hosts at the same time (thread pool), so total time is about
  as long as the slowest host
- Clear status for each host: `OK`, `WARNING`, `INVALID`, `ERROR`
- 5-second connect and read timeouts, so one dead server can't block the run
- No external dependencies, only the JDK

## Requirements

- JDK 21 or newer

## Usage

1. Clone the repository:

   ```bash
   git clone https://github.com/ilymhx/certwatch.git
   cd certwatch
   ```

2. Create your host list (one domain per line, `#` starts a comment):

   ```bash
   cp hosts.example.txt hosts.txt
   ```

3. Run it:

   ```bash
   java CertCheck.java
   ```

   Or use a different list file:

   ```bash
   java CertCheck.java my-hosts.txt
   ```

### Run on a schedule

Pass the interval in minutes as a second argument:

```bash
java CertCheck.java hosts.txt 60   # check every 60 minutes
```

### Telegram alerts

1. Create a bot with [@BotFather](https://t.me/BotFather) and copy its token.
2. Send any message to your bot, then find your chat id via
   `https://api.telegram.org/bot<TOKEN>/getUpdates`.
3. Export both values before running (never put them in code or commit them):

```bash
export TELEGRAM_BOT_TOKEN=<your-token>
export TELEGRAM_CHAT_ID=<your-chat-id>
```

An alert is sent only when a host's status **changes**, so you won't get the
same message every hour. If a host goes back to `OK`, you get a `RECOVERED`
message. Status is kept in memory, so a restart sends current problems once again.

## Example output

```
OK      github.com -> 48 days left
WARNING example.com -> expires in 9 days!
INVALID expired.badssl.com -> TLS handshake failed: (certificate_expired) ...
ERROR   doesnotexist12345.ir -> domain not found
Total: 2060 ms
```

| Status    | Meaning                                                  |
|-----------|----------------------------------------------------------|
| `OK`      | Certificate is valid and has more than 14 days left      |
| `WARNING` | Certificate is valid but expires in less than 14 days    |
| `INVALID` | TLS handshake failed; the message says why (e.g. expired) |
| `TIMEOUT` | No response within 5 seconds |
| `ERROR`   | Domain not found or connection failed |

## Roadmap

- [x] Run checks on a schedule
- [x] Telegram alerts (only on status change)
- [ ] YAML configuration
- [ ] Docker image
- [ ] Unit tests and CI

## License

Not yet chosen.
