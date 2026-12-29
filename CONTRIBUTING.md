# Contributing to Veylume

Thank you for helping improve **Veylume** — a privacy-first, self-hosted AI workspace powered by Ollama, Spring Boot, PostgreSQL, and React.

## Option 1: Contribute Manually (Pull Request)
1. Fork the repository and create a feature branch:
   ```bash
   git checkout -b feat/your-feature
   ```
2. Keep changes focused, clean, and consistent with the existing architecture.
3. Run relevant checks before opening a pull request:
   - Backend unit tests: `cd backend && ./mvnw test`
   - Frontend build: `cd frontend && npm run build`
4. Open a pull request explaining **what** changed, **why**, and how you tested it.

## Option 2: Improve Veylume Using AI Coding Tools
You're welcome to use AI coding assistants — including **Antigravity**, Claude Code, Codex, Cursor, GitHub Copilot, or your own local **Ollama** model inside Veylume — to build features, fix bugs, translate UI text, or improve documentation.

When contributing AI-assisted updates:
1. **Point the AI to this repo** and describe the exact improvement you want (e.g., *"Add a Markdown export button to chats without changing auth or database schemas"*).
2. **Review every change yourself** before opening a PR — understand what the AI edited and keep changes minimal (avoid unnecessary rewrites).
3. **Never paste secrets or personal data** (`.env`, API keys, passwords, database dumps, or private URLs) into cloud AI tools.
4. **Test before submitting:** run `cd backend && ./mvnw test` and `cd frontend && npm run build`, and note in your PR description which AI tool assisted and what you verified manually.

## Security Reports
If you find a security issue (auth bypass, data isolation, SSRF, XSS, or secret exposure), please open a private security advisory on GitHub instead of posting exploit details publicly.
