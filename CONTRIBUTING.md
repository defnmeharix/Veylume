# Contributing to Veylume

Thank you for helping improve **Veylume** — a privacy-first, self-hosted AI workspace powered by Ollama, Spring Boot, PostgreSQL, and React.

## How to Contribute
1. Fork the repository and create a feature branch (`git checkout -b feat/your-feature`).
2. Keep changes focused, clean, and consistent with the existing architecture.
3. **Never commit secrets or personal data** (`.env`, API keys, database dumps, personal emails, or private hostnames).
4. Run relevant checks before opening a pull request:
   - Backend unit tests: `cd backend && ./mvnw test`
   - Frontend build: `cd frontend && npm run build`
5. Open a pull request explaining **what** changed, **why**, and how you tested it.

## Security Reports
If you find a security issue (auth bypass, data isolation, SSRF, XSS, or secret exposure), please open a private security advisory on GitHub instead of posting exploit details publicly.
