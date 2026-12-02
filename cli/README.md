# Ratvic CLI

Terminal client for the Ratvic API: streaming chat, grounded search with citations, tool listing and
document export.

```bash
# from this folder
npm install -g .        # installs the `ratvic` command
# or run without installing
node ./bin/ratvic.mjs --help

ratvic --base-url http://localhost:8080 login
ratvic ask "what changed in spring boot 3.4"
ratvic chat --web
ratvic tools
ratvic export <conversationId> --format pdf
```

Sessions live in `~/.ratvic/config.json` (mode 0600) and are refreshed automatically when the access
token expires. Nothing is cached beyond the session; every answer comes from the API.

Tests: `npm test` (Node's built-in runner, no dependencies).
