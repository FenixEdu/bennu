# Domain Browser

The interface of the Domain Browser (Vue 2.7 and Vite), served at `/bennu-admin/domain-browser/index.html`. The API is
`DomainBrowserResource` and `AuditLogResource`, in bennu-core.

The built files are committed in `src/main/webapp/bennu-admin/domain-browser`, so that building Bennu requires neither Node nor npm.
**After changing anything here, build them again:**

    npm install
    npm run package:production

For development, `npm start` serves the interface and sends the API requests to the application at `VITE_BENNU_URL` (see
`.env.development`).
