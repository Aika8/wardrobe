# 0004. Let agents see the client: tokens as a check, the catalogue, look diffs and agent-device

- Status: Proposed
- Date: 2026-12-09
- Pattern(s): Design tokens (single source), Snapshot / visual regression testing

## Context
Aika's decision of 9 December 2026: agents should change the front end and the design and see what they did,
without her making pictures by hand. Until now an agent saw the client only through `npm run screenshot` (one PNG of
one route, written into the backlog's report folder). It could not see a component on its own, could not compare
before with after, and could not tap through the app. Agents' screens drifted from «уютный блокнот»: the item list
still had its own colours and font sizes (`#2e7d32`, `fontSize: 24`) next to the tokens.

What already exists and is reused: `docs/design/DESIGN.md` holds the tokens (approved by Aika on 25 November 2026)
and `client/src/ui/tokens.ts` mirrors them (test `ui-tokens.test.mjs`); the UI kit in `client/src/ui/`; the route
`#/sheet` (WR-126) showing one sample per component; `client/scripts/screenshot.mjs` (Expo web export + Playwright
with the local Chrome, no download).

What this Mac has: Node 26, Chrome, no Xcode (Command Line Tools only), no Android SDK. Cloud agents run Linux with
no simulator either. So whatever an agent uses to look must work on the web build first.

«Look is Aika's» (CLAUDE.md) stays: everything here helps an agent see and compare; none of it approves a look.

## Decision
Four parts. Adopted now: (b), (c′) and (d). (a) is adopted for the web build only.

**(b) Tokens are a check, not only a file.** `tokens.ts` stays the one place of values (it mirrors DESIGN.md).
New `client/test/ui-raw-values.test.mjs`: no colour literal (`#…`, `rgb(…)`) and no number for a font size,
padding, margin, gap, radius or border width in `App.tsx`, `src/screens/`, `src/ui/`, `src/avatar/`. Drawing sizes
(width, height, top …) stay free, as DESIGN.md says. The item list (the one screen that broke the rule) moved onto
tokens and the kit; FitNote and MeasureRow had one literal each (a radius, a line width) and now take the same
values from tokens.

**(c′) The catalogue is the `#/sheet` route, not Storybook.** `src/screens/Sheet.tsx` shows every component of the
kit with its variants (all four statuses, round and square thumbs, every garment drawing, the doll, fit notes,
measurements). New `client/test/catalogue.test.mjs` fails when a component in `src/ui/` or `src/avatar/` has no
entry (two exceptions with reasons). Every entry carries `testID="sheet-<name>"`, so the look check shoots it alone.

**(d) Look diffs, local, before and after on one machine.** `npm run look -- shoot <label>` builds the web export,
starts the server if needed (port `$LOOK_API_PORT`, default 8091), and saves every screen of `SCREENS` and every
catalogue entry as a PNG in `client/.look/<label>/` (git-ignored). `npm run look -- diff <from> <to>` compares two sets
pixel by pixel in the same headless Chrome (no new dependency; any channel change counts, no tolerance), writes
red-on-faded diff pictures and `report.md` to `client/.look/_diff/<from>..<to>/`, and exits 1 when anything differs.
Shots are repeatable: Chrome runs with software rasterisation and one colour profile, and each shot waits until two
pictures in a row are identical (without that, two launches drew blurred shadows differently). An agent shoots `before` at the start of a UI task and `after` at the end, and
lists every changed shot in its report as «вид проверяет Aika». No baseline is committed: fonts and anti-aliasing
differ between machines, and a committed baseline would read as an approved look. When Aika approves a design,
its pictures go to `docs/design/approved/` (hers only) and may become a baseline then.

**(a) agent-device for driving the app — web build only, for now.** Installed with Aika's yes of 9 December 2026:
`npm install -g agent-device@0.21.47` (MIT, callstack), plus its managed web backend (`agent-device web setup`:
agent-browser 0.39.0 and a Chrome for Testing in `~/.agent-device`, about 490 MB). It is a machine tool, not a project
dependency: nothing in `package.json`, nothing in CI. `npm run look -- serve` prints the URL of the running web
build; the agent then drives it:

```
agent-device open http://127.0.0.1:<port>/#/list --platform web --session wardrobe
agent-device snapshot -i --platform web --session wardrobe        # roles + labels, refs @e1…
agent-device click 'label="В стирке"' --platform web --session wardrobe
agent-device screenshot ./shot.png --platform web --session wardrobe
agent-device close --platform web --session wardrobe
```

Set `AGENT_DEVICE_NO_UPDATE_NOTIFIER=1` (no background npm checks). Do not use `npx agent-device@latest`.
The snapshot reads the accessibility tree, so every pressable thing needs a label (`pressProps` gives one). iOS and
Android through agent-device need Xcode or the Android SDK on the machine: a separate decision for Aika.

## Why this and not the alternatives
| Alternative | Why not (now) |
|---|---|
| Storybook for React Native (`@storybook/react-native`, has an experimental MCP) | Runs on a device or simulator inside the app (a second entry point, a Metro wrapper); this Mac and the cloud have no simulator, so agents could not open it. Storybook Docs does not support React Native. `#/sheet` already renders the real components in the real bundle on web |
| Storybook for React Native Web (Vite) | A second build of the client with its own bundler and config; risk of drifting from Metro on Expo 58 / RN 0.88; heavy dev dependencies for what `#/sheet` + `look` already give |
| Committed screenshot baselines + CI diff | Fonts differ between this Mac and cloud Linux, so every run would "change"; a baseline would look like an approved design; CI is not ours to touch in this pilot |
| `pixelmatch` / `@playwright/test` `toHaveScreenshot` | A new dependency for a 20-line loop; the browser we already launch decodes PNGs |
| Figma MCP | Figma is not open to us; designs here are code and `mockups.html` |
| Penpot MCP | Open source, but a design server to host and keep in step with the code; DESIGN.md + `mockups.html` are the source today |
| agent-device as a devDependency | Every `npm ci` (CI and each cloud run) would fetch it and its browser backend for nothing |

## Pros
- An agent sees each component alone, each screen, and exactly which pixels its change moved.
- The token rule and the catalogue are tests: `make test` fails on a hard-coded colour or a component nobody can see.
- No new project dependency; agent-device stays outside the repository.

## Risks and costs
- Look diffs are per machine: a set from another machine is noise. Sets live in git-ignored `client/.look/`, so they
  are not passed around.
- `#/sheet` shows what each entry renders, not every prop combination; a variant nobody adds is unseen. Noticed in
  review: a component change with no catalogue change.
- The raw-value check reads text lines; a value split across lines or computed, a fraction (`0.5`), a named colour
  (`'white'`) or `hsl(` escapes it.
- agent-device's web support is "basic" by its own docs, and the tool is young (weekly releases). Pinned version; if
  it breaks, `npm run look` alone still gives eyes.
- Port 8091 may be held by another session's server (seen on 9 December): `LOOK_API_PORT=8093` and friends.

## How to explain it (teaching note)
"Design tokens are only a single source if something enforces them, so a test forbids literal colours and sizes.
Agents get eyes the cheap way: the real components on a catalogue page, screenshots of every screen before and after
a change, a pixel diff, and a device-automation CLI on the web build. No baseline is committed, because a baseline
would quietly become the approved design, and approval is the owner's."
