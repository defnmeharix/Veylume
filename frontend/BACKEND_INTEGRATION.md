# FraudGPT frontend — backend integration

This frontend is aligned with the Spring Boot backend supplied for review.

## Backend contract used

- `POST /api/auth/register` creates the account and returns `{ id, name, email }`.
- `POST /api/auth/login` returns `{ token, id, name, email }`.
- `GET /api/users/me` validates the JWT and returns `{ email, authenticated }`.
- `POST /api/chats` creates a conversation and returns one conversation object.
- `GET /api/chats` returns an array of conversation objects.
- `GET /api/chats/{id}/messages` returns an array of message objects.
- `POST /api/chats/{id}/messages/stream` accepts `{ content }` and emits SSE events named `token`, `done`, and `error`.

The frontend stores the JWT in localStorage and sends it as `Authorization: Bearer ...`.
Message roles are normalized because the backend serializes the Java enum as `USER` / `ASSISTANT`.

## Backend features not present in the supplied backend

The supplied backend has no project endpoints and no model-list endpoint. The frontend therefore does not call `/api/projects` or `/api/models`, which previously caused the initial workspace refresh to show Offline when the project request failed. The current backend configures one Ollama model in `application.properties` (`fraudgpt.ollama.model`), so the frontend displays that configured model rather than offering model choices that the backend does not honor.

## Run

Terminal 1:
```bash
cd backend
export FRAUDGPT_JWT_SECRET="$(openssl rand -base64 32)"
./mvnw spring-boot:run
```

Terminal 2:
```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

Keep the JWT secret stable while the backend is running; changing it invalidates existing browser sessions. The backend must also be able to reach Ollama at the URL configured in its `application.properties`.
