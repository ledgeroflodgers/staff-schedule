# Frontend Baseline

Mobile-first shell for Wave 1.

## Commands

```bash
npm ci
npm run build
```

Build output is written to `frontend/dist/` and includes:
- `index.html`
- `main.js`
- `styles.css`

## Backend URL

The shell calls `GET {API_BASE_URL}/health`.
- Default `API_BASE_URL`: `http://localhost:3000`
- Override with global: `window.__STAFF_SCHEDULE_API_BASE__`
- Any trailing `/` in the configured base URL is removed before the request is built.

Example override (place before loading `main.js`):

```html
<script>
  window.__STAFF_SCHEDULE_API_BASE__ = "https://api.example.com/dev";
</script>
```
