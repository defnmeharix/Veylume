# Veylume — Chrome Extension (Manifest V3)

Use your private Veylume AI assistant directly in Chrome's **Side Panel** alongside any webpage.

## Features
- **One-tap webpage actions:** Summarize page, Key points, Explain in Tamil (`தமிழ்`)
- **Right-click menu:** Highlight any text on a webpage → right-click → **Ask Veylume: Explain** or **Explain in Tamil**
- **Ask about any tab:** Toggle *"Include current page text"* (reads the page only when you click a button)
- **Live streaming replies + Stop button**
- **Tamil & English read-aloud** (auto-detects Tamil script)
- **Custom Veylume icons** (`16px`, `48px`, `128px`)
- **Privacy-first:** Temporary session only (no database storage), minimal permissions (`sidePanel`, `activeTab`, `scripting`, `contextMenus`, `storage`), no `<all_urls>` access, zero `innerHTML`

## Install in Chrome (3 steps)
1. Open `chrome://extensions` in Chrome and enable **Developer mode** (top right).
2. Click **Load unpacked** and select:
   ```text
   ~/Desktop/Websites/Veylume/fraudgpt/chrome-extension
   ```
3. Copy the **32-letter Extension ID** shown on the extension card and add `chrome-extension://<your-extension-id>` to `FRAUDGPT_CORS_ALLOWED_ORIGINS` (comma-separated with your Tailscale origin), then restart the backend.

Pin the **Veylume** icon in Chrome's toolbar to open the Side Panel anytime.

## Self-Hosting Note (Open-Source Users)
To point this extension at your own local instance instead of the demo host, replace the server URL in `manifest.json` (`host_permissions`), `sidepanel.html` (`open-full` link), and `sidepanel.js` (`API_BASE`) with your own URL (e.g., `http://localhost:8080` or your HTTPS domain), then add `chrome-extension://<your-extension-id>` to `FRAUDGPT_CORS_ALLOWED_ORIGINS`.
