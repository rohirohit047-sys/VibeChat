// Cloudflare Worker. Set these as encrypted secrets in the dashboard, never in this file:
//   APP_TOKEN  a long random password you also type into the app
//   PROVIDER   "gemini" or "openai"
//   API_KEY    your provider API key
//   MODEL      a current model ID from your provider's documentation
export default {
  async fetch(request, env) {
    const json = (body, status = 200) =>
      new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

    if (request.method !== "POST") return json({ error: "POST only" }, 405);
    if (!env.APP_TOKEN || request.headers.get("Authorization") !== `Bearer ${env.APP_TOKEN}`)
      return json({ error: "Wrong access token" }, 401);

    let input;
    try {
      const raw = await request.text();
      if (raw.length > 100000) return json({ error: "Request too large" }, 413);
      input = JSON.parse(raw);
    } catch {
      return json({ error: "Bad JSON" }, 400);
    }
    const { system = "", messages = [] } = input;

    let url, headers, body, read;
    if (env.PROVIDER === "openai") {
      url = "https://api.openai.com/v1/chat/completions";
      headers = { Authorization: `Bearer ${env.API_KEY}` };
      body = { model: env.MODEL, messages: [{ role: "system", content: system }, ...messages] };
      read = (d) => d.choices?.[0]?.message?.content;
    } else {
      url = `https://generativelanguage.googleapis.com/v1beta/models/${env.MODEL}:generateContent`;
      headers = { "x-goog-api-key": env.API_KEY };
      body = {
        systemInstruction: { parts: [{ text: system }] },
        contents: messages.map((m) => ({
          role: m.role === "assistant" ? "model" : "user",
          parts: [{ text: m.content }],
        })),
      };
      read = (d) => d.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("");
    }

    const response = await fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json", ...headers },
      body: JSON.stringify(body),
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) return json({ error: data.error?.message || "Provider error" }, 502);
    const reply = read(data);
    return reply ? json({ reply }) : json({ error: "Empty reply from provider" }, 502);
  },
};
