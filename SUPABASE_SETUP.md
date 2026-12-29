# Bunch + Supabase backend

The Android app uses Supabase as the single source of truth for authentication,
profiles, contacts, chats, messages, reactions, polls, settings, devices, blocks,
support conversations and file storage. Device-local storage keeps only theme,
app-lock PIN and recently picked files. There is **no demo seed data**.

This page used to hold everything. The facts moved to one home each:

- **Quick start** — local stack, `.env`, running the app: [`docs/quick-start.md`](docs/quick-start.md)
- **Verification** — unit and integration test commands: [`docs/guides/verification.md`](docs/guides/verification.md)
- **Learn** — the domain concepts and why they exist: [`docs/learn.md`](docs/learn.md)
- **Reference** — every `WorkspaceGateway` export, adapter and migration: [`docs/reference.md`](docs/reference.md)
- **Why the seam** — [ADR-0001](docs/adr/0001-domain-workspace-seam.md)
