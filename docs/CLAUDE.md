# Claude integration

Claude connects to Harbor Master through its MCP server at `<PUBLIC_URL>/api/mcp`
(for the shared install: `https://harbormaster.hackspacelabs.com/api/mcp`).

## Claude Desktop, claude.ai and the Claude mobile apps

Add Harbor Master as a custom connector: **Settings → Connectors → Add custom connector**, name
**Harbor Master**, URL `https://harbormaster.hackspacelabs.com/api/mcp`. Click **Connect**; a
Harbor Master page opens where you sign in and click **Allow**. (On a Team or Enterprise plan an
owner adds the connector once under Organization settings → Connectors.)

This uses OAuth with Harbor Master as the provider: the connector registers itself, you approve
it, and it gets its own access token (renewed hourly, connection valid for 90 days from last use).
It acts as you, with your permissions, and shows under Account → Claude → *Your connections and
tokens*, where you can disconnect it. Approvals and connections are in the audit log.

## Claude Code

```bash
claude mcp add --transport http --scope user harbormaster https://harbormaster.hackspacelabs.com/api/mcp
```

Then run `/mcp` in Claude Code, choose **harbormaster** → **Authenticate**, and allow it in the
browser. On a machine without a browser, use a token instead (Account → Claude → Claude Code →
*Use a token instead*), which adds `--header "Authorization: Bearer hsl_…"` to the command.

## Account → Claude

Open **Account** (bottom of the sidebar) → **Claude** tab, or the sparkle button in
the header. It has the steps above for each app, and writes the instructions to paste into a
Claude Project or a repository's `CLAUDE.md`, using that project's real boards and column names.

## OAuth endpoints (for reference)

- Discovery: `/.well-known/oauth-protected-resource` (also `/…/api/mcp`) and
  `/.well-known/oauth-authorization-server`. A 401 from `/api/mcp` carries
  `WWW-Authenticate: Bearer resource_metadata="…"`.
- Registration `POST /api/oauth/register` (RFC 7591), consent page `/oauth/authorize`, token
  `POST /api/oauth/token` (authorization code with PKCE S256, refresh with rotation), revocation
  `POST /api/oauth/revoke`.
- Return addresses must be https, http on localhost, or the Android app's
  `com.encondata.harbormaster:/oauth/callback` (`api/src/oauth-redirect.ts`). The app signs in
  through this same server; see [android/README.md](../android/README.md).
- Redirect URIs must be https, or http on localhost. The web container proxies
  `/.well-known/oauth-*` to the API.

## Wiki access

Everyone signed in can read the wiki; the **wiki.edit** permission (the built-in *Wiki Editor*
role) can edit; **wiki.manage** (Administrators) can delete folders, set access, restore from
the trash and moderate comments. Each project's folder (with Design and Operations inside)
follows the project instead: members who can see the project can read it, and members whose
project role has **wiki.write** (Owner, Editor, Contributor) can edit it. Any folder can set its
own rules (people or global roles, view or edit) for itself and everything below, and a
restricted folder is visible only to the people its rules name.

## The factory's design docs

When every review of a factory job passes, the `factory-design-doc` worker runs beside the
approver. It writes `design.md` in the job folder and publishes it to `<KEY>/Design` in the
wiki (updating the page if it exists), plus a page in `<KEY>/Operations` when the change needs
operator steps. The project key comes from the `## Harbor Master` section of the repo's
`.factory/project.md`, which the factory fills in the first time it runs with Harbor Master
connected. The worker never blocks a merge.

## Skills

Harbor Master is also the home of the team's Claude Code skills (sidebar → **Skills**). A skill
version holds every file it installs under `~/.claude`: `skills/<name>/…` plus any
`agents/*.md` or `commands/*.md` it brings. Any machine signed in to Harbor Master in Claude Code
can install one by asking "install the factory skill from Harbor Master"; Claude uses the
`get_skill` tool and writes the files, plus a `skills/<name>/.harbormaster.json` manifest that
records the version. The factory checks that manifest against `list_skills` on every run and
updates itself.

Publishing needs the **skills.publish** permission (Administrators have it). From Claude:
"publish the factory skill to Harbor Master" (`publish_skill`), or `/factory publish <notes>`.
From the server console, with a JSON bundle `{name, notes, files: [{path, content, executable}]}`
on stdin:

```bash
docker compose exec -T api node dist/cli.js publish-skill you@example.com < bundle.json
```

Publishing identical files keeps the current version. Archiving a skill hides it from the list;
machines that have it keep their copy.

## Shared automation: the Claude service account

For automation that shouldn't act as a person (scheduled jobs, the factory later), an administrator
can create a token for the **Claude** service account instead: **Users → Claude → New token**. Add
the Claude account to each project it should touch (Settings → Members, Editor role).

Command with a token:

```bash
claude mcp add --transport http --scope user harbormaster https://harbormaster.hackspacelabs.com/api/mcp --header "Authorization: Bearer hsl_xxxxxxxx_…"
```

Check it with `claude mcp list`. In a session, `/mcp` shows the server and its tools.

## Tools

| Tool | What it does |
|---|---|
| `list_projects` | Projects the token can see. |
| `create_project` | New project (needs **projects.create**); optional boards with columns and custom fields, and areas. Defaults to one Kanban board. |
| `get_project` | Boards, column names, custom card fields and areas. Call this first. |
| `get_summary` | Counts per area and status, parity %, recent activity, latest update. |
| `list_cards` | Search and filter (board, column, area, priority, tag, text). |
| `get_card` | Full card with fields, comments and history. |
| `create_card` | New card on a board (fields must match the board's field keys). |
| `update_card` | Change title, description, area, priority, tags, estimate, due date, fields. |
| `move_card` | Change status by moving to another column, with an optional comment. |
| `add_comment` | Markdown note on a card: what was done, commits, test results. |
| `archive_card` | Archive or restore. |
| `update_area` | Priority, expected date, notes for an area (the *By area* table). |
| `list_updates` | Recent weekly progress updates. |
| `log_progress` | Append bullets (and optionally hours) to this week's update. |
| `save_update` | Write or replace a whole update by title. |
| `list_requests` | Feature requests on a project (open by default), most voted first. |
| `create_request` | File a feature request, optionally naming who asked (`requested_for`). |
| `triage_request` | Review, accept (creates a linked card), decline, mark duplicate or reopen a request. |
| `wiki_tree` | Wiki folders and pages you can see, as paths (optionally under one folder). |
| `wiki_search` | Full-text search; `#tag` words or `tag` narrow to tagged pages. |
| `wiki_tags` | Tags in use, with page counts. |
| `wiki_get_page` | A page's markdown, tags and version (current or older). |
| `wiki_create_page` | New page; the folder path is created if missing. |
| `wiki_update_page` | Save a new version (pass `base_version`; a stale one is refused). |
| `wiki_move_page` / `wiki_delete_page` | Move a page, or move it to the trash. |
| `wiki_history` / `wiki_comments` / `wiki_add_comment` | Versions, comments, and adding a comment or reply. |
| `list_skills` / `get_skill` / `publish_skill` | Claude skills hosted in Harbor Master (see Skills). |

Wiki paths name folders by name, and a project's folder also by its key: `SS/Design/Auth flow`
is the page "Auth flow" in ServerSherpa's Design folder.

Cards are referenced by key, e.g. `SS-42`. Moving a card is how its status changes; on the
Feature Parity board the columns are the V3 statuses (Not built, Partial, Pending Testing,
Complete, Retired…), so moving a card updates the parity score.

## Instructions for a project's repository

Account → Claude generates this for any project with its real boards and columns. For reference,
the shape is:

```markdown
## Progress tracking (Harbor Master)

Development progress lives in Harbor Master (MCP server `harbormaster`, project `SS`).

- Before starting a task, find the matching card with `list_cards` (To-Do board for build
  items, Feature Parity board for V2 features). Mention the card key in your plan.
- When work starts on a To-Do card, `move_card` it to "In progress".
- When work merges, `move_card` it to "Done" (To-Do) or the right V3 status (Feature
  Parity), with a comment that says what shipped, the commit hash, and the screen path.
- Put the details that used to go in the sheet's notes column in the card's `notes` field
  (Feature Parity) or `status_notes` field (To-Do), using `update_card`.
- At the end of each work session, `log_progress` one bullet per item done with an
  estimate in hours, e.g. "Bulk asset update at /bulk/assets (~4 h)".
- Never archive cards or change areas' expected dates unless asked.
```

## REST API

The same token works on the REST API (`Authorization: Bearer …`). Useful endpoints:

- `GET /api/projects/SS` — structure
- `GET /api/projects/SS/cards?board=todo&q=zebra` — cards
- `GET /api/cards/SS-42` — one card with comments and history
- `PATCH /api/cards/SS-42` — edit (`{"fields": {"notes": "…"}}`)
- `POST /api/cards/SS-42/move` — `{"column": "Done"}`
- `POST /api/cards/SS-42/comments` — `{"body": "…"}`
- `POST /api/projects/SS/updates` — new progress update

Errors come back as `{"error": "message", "code": "…"}` with a 4xx status.
