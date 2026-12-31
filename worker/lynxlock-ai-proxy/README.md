# lynxlock-ai-proxy

Cloudflare Worker that keeps the Groq API key off the phone. LynxLock sends clean note text to this Worker, and the Worker calls Groq Chat Completions with a strict JSON schema.

- Primary model: `openai/gpt-oss-120b`
- Fallback model on HTTP 429: one retry with `openai/gpt-oss-20b`
- Input limit: `rawText` must be 20 to 14,000 characters
- Endpoint: `POST /` with body `{ "rawText": "..." }`
- Response: the `{ title, chunks, cards, distractors }` deck JSON, or `{ "error": "...", "code": "..." }`

## Deploy

The Worker is live at `https://lynxlock-ai-proxy.zyrusponce02.workers.dev`.

To deploy again, run these commands in a terminal:

```bash
cd worker/lynxlock-ai-proxy
npx wrangler login
npx wrangler secret put GROQ_API_KEY
npx wrangler deploy
```

Paste the Groq API key when `wrangler secret put` asks for it. Do not put the key in `wrangler.toml` or commit it.

After deploy, Wrangler prints the Worker URL:

```text
https://lynxlock-ai-proxy.zyrusponce02.workers.dev
```

Set that URL in the project `gradle.properties`:

```properties
LYNXLOCK_AI_PROXY_URL=https://lynxlock-ai-proxy.zyrusponce02.workers.dev
```

Then rebuild the app:

```bash
./gradlew assembleDebug
```

## Local test

For local development, create `.dev.vars` (ignored by git) with:

```text
GROQ_API_KEY=your_key_here
```

Then run `npx wrangler dev` and POST a sample request:

```bash
curl -X POST "http://127.0.0.1:8787" \
  -H "Content-Type: application/json" \
  -d '{"rawText":"Mitochondria - The organelle that makes ATP. Ribosome - The organelle that builds proteins."}'
```
