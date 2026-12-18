import "dotenv/config";
import express from "express";
import OpenAI from "openai";
import { fileURLToPath } from "node:url";

const app = express();
const client = process.env.OPENAI_API_KEY ? new OpenAI({ timeout: 180000 }) : null;
const port = process.env.PORT || 3000;
const dailyLimit = Number(process.env.DAILY_LIMIT || 50);
let day = "", used = 0;
const hits = new Map();

app.set("trust proxy", 1);
app.use(express.json({ limit: "10kb" }));
app.use(express.static(fileURLToPath(new URL("./public", import.meta.url))));

const str = { type: "string" };
const list = items => ({ type: "array", items });
const obj = properties => ({ type: "object", properties, required: Object.keys(properties), additionalProperties: false });
const schema = obj({ title: str, unsure: str, sections: list(obj({ heading: str, lines: list(str), key: str, notes: str, flow: list(str) })) });

app.post("/api/generate", async (req, res) => {
  if (!client) return res.status(503).json({ error: "OPENAI_API_KEY is not set on the server." });
  const v = {};
  for (const k of ["department", "course", "year", "subject", "topic", "language", "minutes", "mode"]) v[k] = String(req.body?.[k] || "").trim().slice(0, 200);
  if (!v.topic) return res.status(400).json({ error: "Enter a topic." });

  const now = Date.now(), today = new Date().toISOString().slice(0, 10);
  if (today !== day) { day = today; used = 0; hits.clear(); }
  const recent = (hits.get(req.ip) || []).filter(t => now - t < 600000);
  if (recent.length >= 5 || used >= dailyLimit) return res.status(429).json({ error: "Usage limit reached. Try again later." });
  hits.set(req.ip, [...recent, now]); used++;

  const task = v.mode === "lecture"
    ? "Write only the words a college student says aloud, in short simple sentences. Sections as relevant: opening, author, main explanation, characters, main events in order, theme, conclusion. 'key' is the most important line. Leave flow empty."
    : "Make an academic paper presentation: title, introduction, background, main explanation, concepts, research findings, examples, conclusion. Each section is one slide with at most 4 short lines, plus speaker notes. Add flow (3-4 short steps) only where a diagram helps.";
  try {
    const r = await client.responses.create({
      model: process.env.OPENAI_MODEL || "gpt-6-luna",
      tools: [{ type: "web_search" }],
      tool_choice: "required",
      include: ["web_search_call.action.sources"],
      instructions: `Search the web and verify the exact topic first. ${task} Never invent facts, quotations or references. Do not copy passages from sources. Put no links or citation marks in the text. 'unsure' lists facts you could not verify, else empty.`,
      input: `Request: ${JSON.stringify(v)}`,
      text: { format: { type: "json_schema", name: "material", strict: true, schema } }
    });
    const found = new Map();
    for (const item of r.output) {
      for (const s of item.action?.sources || []) if (s.url) found.set(s.url, { url: s.url, title: s.title });
      for (const c of item.content || []) for (const a of c.annotations || []) if (a.url) found.set(a.url, { url: a.url, title: a.title });
    }
    res.json({ ...JSON.parse(r.output_text), refs: [...found.values()].filter(s => /^https?:\/\//.test(s.url)).slice(0, 8) });
  } catch (e) {
    console.error(e.status, e.message);
    res.status(502).json({ error: e.status === 401 ? "The server's API key was rejected." : e.status === 429 ? "OpenAI limit or billing issue. Check your account." : "Generation failed. Try again." });
  }
});

app.listen(port, () => console.log(`OxCreator: http://localhost:${port}`));
