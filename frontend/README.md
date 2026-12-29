# FraudGPT — Frontend

React + Vite frontend for the FraudGPT workspace.

## Requirements
- Node.js 18+
- Java/Spring Boot backend (planned API contract below)
- Ollama running locally on the machine that hosts the backend

## Run
```bash
npm install
cp .env.example .env
npm run dev
```
Open http://localhost:5173.

## Environment
`VITE_API_BASE_URL` defaults to `http://localhost:8080/api`.

## Backend API contract used by this UI
The frontend is wired for these REST routes. They are integration assumptions, not proof that the backend routes already exist.

| Method | Route | Expected purpose |
|---|---|---|
| GET | `/auth/me` | Return current user |
| POST | `/auth/login` | `{ email, password }` |
| POST | `/auth/register` | `{ name, email, password }` |
| POST | `/auth/logout` | End session |
| GET/POST | `/chats` | List/create chats |
| GET/DELETE | `/chats/:id` | Load/delete chat |
| POST | `/chats/:id/messages` | `{ content, model }`; return `messages`, `message`, or `reply` |
| GET/POST | `/projects` | List/create projects |
| DELETE | `/projects/:id` | Delete project |
| GET | `/models` | Optional list of available model names |

Suggested chat response:
```json
{
  "chat": { "id": 1, "title": "New chat" },
  "messages": [
    { "id": 1, "role": "user", "content": "Hello" },
    { "id": 2, "role": "assistant", "content": "Hi!" }
  ]
}
```

## Ollama integration
Keep Ollama behind the Spring Boot backend. The browser should call your backend; the backend should validate the selected model and send generation requests to the local Ollama service. The UI defaults to:
- `qwen3.5:4b`
- `qwen2.5-coder:1.5b`
- `qwen2.5-coder:7b`

The model list can be returned by `GET /models`. Do not expose Ollama or database credentials in frontend environment variables.

## Storage and security notes
- PostgreSQL remains the source of truth for users, projects, chats, and messages.
- The frontend uses the server session via `withCredentials`; configure CORS for `http://localhost:5173` and credentials on the Spring Boot API.
- Local Storage is intentionally not used for chat history or authentication tokens. Use it only for non-sensitive UI preferences or drafts if needed.
- Project selection currently provides a clear UI placeholder; project-specific chat filtering needs a project-chat API route before it can be wired fully.
- Attachments and Settings are visual placeholders in this first frontend pass.
