# Angular demo

The existing status page checks the six Spring Boot GET /hello endpoints through the Angular development proxy. Names follow the new architecture. This is an initialization demo; the proposed business screens and Gateway integration remain unimplemented.

With Node.js 24 and npm, run from Frontend:

```powershell
npm ci
npm start
```

Open http://localhost:4200. Each service shows its real hello response or OFFLINE. Keep the six backends running separately. Use npm run build for the production build. The old weather demonstration has been retired on this migration branch; leaf screening is documented as proposed and has no dashboard result to display yet.
