# Veylume

**Your private AI assistant. Your computer. Zero cloud. Free forever.**

> *100% open-source, self-hosted AI workspace — licensed under the [MIT License](LICENSE).*

Veylume is a self-hosted, full-stack AI chat and workspace interface powered by **[Ollama](https://ollama.com)**. Run open-weight AI models directly on your own laptop or desktop with private user accounts, saved chat history in your own local PostgreSQL database, drag-and-drop document/ZIP analysis, Tamil/Tanglish & English voice, safe web search tools, temporary Guest Mode, and a Chrome Side Panel extension.

---

## Privacy First — 100% Yours

When you run Veylume locally:

- **No cloud AI servers:** Your prompts, answers, code, and uploaded files are processed **strictly on your own hardware** via Ollama — never sent to OpenAI, NVIDIA, Meta, Anthropic, or any third-party inference API.
- **No subscriptions or usage caps:** Completely free after downloading a model.
- **Local database storage:** Accounts, conversations, projects, and document metadata live inside **your own PostgreSQL 17 database** on `127.0.0.1:5432` (never shared externally).
- **Private document storage:** Uploaded files are saved under `~/.veylume/documents/user-<id>/` with owner-only permissions (`0700`/`0600`), and secrets inside ZIP files (`.env`, `*.pem`, `*.key`, etc.) are automatically skipped.
- **Guest Mode option:** Try chatting instantly with **no account** — guest chats stay strictly in browser memory and disappear when the tab closes.
- **Security built in:** BCrypt passwords, `HttpOnly` + `SameSite=Strict` JWT cookies with token-version revocation, XOR-masked CSRF protection, rate limiting, per-user query isolation, and SSRF-hardened web agent tools.

> **One transparent caveat:** Optional browser *voice recognition* (`SpeechRecognition`) uses your browser vendor's speech engine if you click **Speak**. If you want 100% offline-only use, type your prompts instead of using browser dictation.

---

## Hardware & Ollama Model Requirements

`setup.sh` / `setup.ps1` automatically detects your RAM and recommends a compatible model — or you can pick any model supported by [Ollama](https://ollama.com/library):

| System RAM | Recommended Model | Download Size | Free Disk Needed | What It's Best For |
|---|---|---|---|---|
| **4 GB** | `qwen2.5:0.5b` *(or `qwen2.5-coder:1.5b`)* | ~0.4–1 GB | 5 GB | Lightweight Q&A, basic summaries, ultra-low-RAM laptops |
| **8 GB** | `qwen2.5:3b` *(or `llama3.2:3b`)* | ~2.0 GB | 8 GB | Fast everyday chat, emails, notes, light coding |
| **16 GB** | `qwen3.5:4b` + optional `qwen2.5-coder:7b` | ~3–5 GB | 15 GB | Best balance: reasoning, coding, Tamil/English/Tanglish |
| **32 GB** | `qwen2.5:14b` *(or `qwen2.5-coder:14b`)* | ~9 GB | 25 GB | Strong coding, long document analysis, complex tasks |
| **64 GB** | `qwen2.5:32b` | ~20 GB | 50 GB | High-capability local reasoning & multi-file code review |
| **125 GB+** | `llama3.3:70b` *(or any flagship model on Ollama)* | ~43 GB+ | 80 GB+ | Near-cloud-grade flagship open-weight models running 100% locally |

*Tip: GPU / Apple Silicon (M1–M4) runs models dramatically faster than CPU-only systems, though Intel/AMD CPUs still work fine for smaller models (0.5B–7B).*

---

## Quick Start (One-Command Local Setup)

### One-Line Terminal Install (Easiest!)
**macOS & Linux:**
```bash
curl -fsSL https://raw.githubusercontent.com/defnmeharix/Veylume/main/install.sh | bash
```
**Or download the ZIP & double-click:**
- **macOS:** double-click **`Start-Veylume.command`**
- **Windows:** double-click **`Start-Veylume.bat`**

### Manual Quick Start
### Prerequisites
- **Java 21** — https://adoptium.net/
- **Node.js 18+** (includes `npm`) — https://nodejs.org/
- **Docker Desktop** *(recommended — automatically runs your local PostgreSQL 17 database)* — https://www.docker.com/
  - *No Docker?* You can install PostgreSQL 17 natively and create database `veylume` with user `veylume_app` matching `DB_PASSWORD` in `.env`.

### macOS & Linux
```bash
git clone https://github.com/defnmeharix/Veylume.git
cd Veylume
chmod +x setup.sh start.sh
./setup.sh
```
Once setup completes, start Veylume anytime with:
```bash
./start.sh
```
Open **http://localhost:8080** in your browser!

### Windows (PowerShell)
```powershell
git clone https://github.com/defnmeharix/Veylume.git
cd Veylume
.\setup.ps1
```
Start Veylume anytime with:
```powershell
.\start.ps1
```
Open **http://localhost:8080** in your browser!

---

## What `./setup.sh` / `.\setup.ps1` Does Automatically
1. Detects your **system RAM** and suggests the right Ollama model (you can press Enter or type any other Ollama model).
2. Installs **Ollama** if it isn't already installed (with your confirmation).
3. Downloads your chosen model locally.
4. Generates a fresh `.env` file with unique random `DB_PASSWORD` and `VEYLUME_JWT_SECRET` (`chmod 600 .env`, ignored by Git).
5. Starts your local **PostgreSQL 17** database via `docker-compose.yml` (persistent volume `veylume_pgdata` bound strictly to `127.0.0.1:5432`).
6. Builds the **React + Vite frontend** and **Spring Boot backend** so everything runs together from a single local URL (`http://localhost:8080`).

---

## Features
- **Local chat & streaming:** Real-time SSE streaming with a **Stop** button so you can interrupt and ask follow-ups instantly.
- **Persistent local history:** Register your own local account to save chats, organize them into **Projects**, and switch models per chat (all stored in your local PostgreSQL DB).
- **Try now — no account:** Temporary Guest Mode with zero database writes (chats vanish when the tab closes).
- **Drag-and-drop files & ZIPs (up to 50 MB):** PDF, DOCX (including safe XML fallback for large media-heavy docs), TXT, MD, CSV, JSON, XML, HTML, YAML, code files, and in-memory ZIP extraction (automatically skips `.env`, `*.pem`, `*.key`, `node_modules/`, and `.git/`).
- **Tamil, Tanglish & English voice:** One-tap `தமிழ் (ta-IN)` / `Tanglish (en-IN)` / `EN-US` voice recognition with first-use mic permission guide, labeled **Speak / Copy / Listen** controls, and smart TTS fallback.
- **Agent Mode (opt-in, approval required):** Every tool is disabled by default per user and pauses for explicit **Approve** before executing. Includes SSRF-safe read-only `web.search` and `web.read_page` tools (local host tools are disabled in `prod` profile).
- **Chrome Side Panel extension (`chrome-extension/`):** Manifest V3 side panel with one-tap *Summarize page*, *Key points*, *Explain in Tamil*, and right-click text explanations. See [chrome-extension/README.md](chrome-extension/README.md).
- **Mobile-ready UI:** Dynamic viewport (`100dvh`), safe-area insets, no iOS auto-zoom, responsive drawer & bottom-sheet Settings.

---

## Customize or "Train" Your Own AI

You don't need an expensive GPU cluster to tailor Veylume to your workflow:

1. **Edit system instructions:** Customize [`backend/src/main/resources/ai/system-prompt.txt`](backend/src/main/resources/ai/system-prompt.txt) to give your AI a role, tone, or rules.
2. **Add your own knowledge (RAG):** Drop SOPs, PDFs, notes, codebases, or ZIPs directly into a chat/project — no retraining needed.
3. **Create a custom Ollama `Modelfile`:** Bake your own system prompt and parameters straight into a custom local model:
   ```dockerfile
   FROM qwen3.5:4b
   SYSTEM "You are my personal coding and study tutor. Keep answers concise."
   ```
   ```bash
   ollama create my-assistant -f Modelfile
   ```
   Your new `my-assistant` model immediately appears in Veylume's model dropdown!
4. **Full fine-tuning (advanced):** Power users with GPUs can fine-tune open weights (e.g., Unsloth / LoRA), convert to GGUF, import into Ollama with `ollama create`, and select it directly inside Veylume.

---

## Managing Your Local Data
- **Where chats live:** Inside the Docker volume `veylume_pgdata` (or your native PostgreSQL `veylume` database).
- **Where uploaded files live:** `~/.veylume/documents/user-<id>/`.
- **Stop PostgreSQL:** `docker compose down` *(keeps your saved chats)*.
- **Reset all local chats (destructive):** `docker compose down -v`.

---

## Repository Structure
```text
.
├── backend/              # Java 21 + Spring Boot 4.2.0 API, Security, Ollama & Agent tools
├── frontend/             # React + Vite mobile-friendly UI
├── chrome-extension/     # Manifest V3 Chrome Side Panel extension
├── docker-compose.yml    # Local PostgreSQL 17 container (127.0.0.1:5432)
├── setup.sh / setup.ps1  # Auto-RAM installer (Ollama + model + .env + DB + build)
├── start.sh / start.ps1  # Daily 1-command launcher (http://localhost:8080)
├── CONTRIBUTING.md
└── LICENSE               # MIT
```

> **Note for developers:** See [`backend/.env.example`](backend/.env.example) for all configuration options.

---

## License & Contributing
Released under the [MIT License](LICENSE). Contributions are welcome — whether you write them manually or build them using AI coding tools (Antigravity, Codex, Claude Code, Copilot, or your own local Ollama model). See [CONTRIBUTING.md](CONTRIBUTING.md) for the quick workflow and review checklist.
