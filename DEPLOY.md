# Deploying the Battlesnake (event playbook)

## The mental model (read this first)
You do **not** upload your snake as a file. Your snake is a **web server** that runs
somewhere with a public URL. You **register that URL** at play.battlesnake.com, and the
game engine sends HTTP requests to it during matches. Change code → restart the server →
the URL stays the same (no need to re-register).

```
[ play.battlesnake.com ]  --HTTP /move-->  [ your server @ https://...repl.co ]
        (knows your URL)   <--{"move"}--          (this repo, running)
```

---

## 0. Prep (before the event — accounts only)
1. GitHub account — https://github.com/signup
2. Replit account — https://replit.com/ (log in **with GitHub**)
3. Battlesnake account — https://play.battlesnake.com/

(Deleting these afterward is part of the challenge — see Cleanup.)

---

## 1. Host on Replit

You have two ways. **Path B (upload the jar) is the simplest and most reliable** if you
build locally; **Path A** is better if you'll edit the code inside Replit.

### Path A — build from source on Replit (edit in the browser)
1. Push this project to a GitHub repo:
   ```bash
   git init && git add . && git commit -m "battlesnake"
   git branch -M main
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin main
   ```
2. On Replit: **Create Repl → Import from GitHub →** pick your repo.
3. Replit reads `.replit` + `replit.nix` (JDK 17 + Maven, build + run already configured).
4. Click **Run**. First run builds with Maven (downloads deps once, ~1–2 min), then starts
   the server. A **webview URL** appears (e.g. `https://<repl>.<user>.repl.co`).

### Path B — upload the prebuilt jar (fastest)
1. Build locally: `./build.sh` → produces `target/royale-snake.jar`.
2. On Replit: create a Repl (any Java/Bash template), **upload `royale-snake.jar`**.
3. Set the Run command to: `java -jar royale-snake.jar`
4. Click **Run** → grab the webview URL.

> Either way the server binds `0.0.0.0:$PORT` (Replit provides `$PORT`; defaults to 8080).

### Make it a stable, always-on URL (recommended for the bracket)
The plain **Run** URL works while the tab is open but **sleeps when idle** (a sleeping snake
times out its first move). For the tournament, use **Replit → Deploy → Reserved VM**
(`deploymentTarget = "gce"` in `.replit`) for a stable always-on URL. If you stay on the
free Run URL, keep the tab open and hit the URL once right before your games to wake it.

---

## 2. Verify it's actually live
Open the URL in a browser (or curl it). `GET /` must return the info JSON:
```bash
curl https://<your-url>/
# -> {"apiversion":"1","author":"xtention","color":"#7C3AED","head":"smile","tail":"bolt"}
```
If you see that, the engine can talk to your snake.

---

## 3. Register on play.battlesnake.com
1. Go to https://play.battlesnake.com/account/battlesnakes → **Create Battlesnake**.
2. Paste your server **URL**, give it a **name** (this is what the organizer adds to games),
   a description, **Save**.
3. Test a game yourself: https://play.battlesnake.com/account/games/create →
   select your snake → **Add To Game** → **Start Game** (add a couple of the built-in
   test snakes as opponents to watch it play).

---

## 4. Iterate during the event
- Change code → **restart the server** (re-Run on Replit, or redeploy). Same URL — **no
  re-registration needed.**
- Watch games in the play.battlesnake.com viewer; if it dies stupidly, save that game's
  JSON and turn it into a regression test (see README testing section).

---

## 5. Cleanup (required after the event)
- Delete the Battlesnake: play.battlesnake.com/account/settings → Advanced.
- Delete the Repl: https://replit.com/~ → the repl → Delete.
- Delete the accounts: Replit settings, and GitHub at https://github.com/settings/admin.

---

## Fallback host: any container platform (Docker)
If Replit gives trouble, this repo has a `Dockerfile`. On **Render** or **Railway** (both
browser-only, work on a locked-down machine):
1. Push to GitHub (as above).
2. New Web Service → connect the repo → it auto-detects the `Dockerfile`.
3. Deploy → you get a stable HTTPS URL → register it exactly as in step 3.

(Fly.io also works but needs its `.exe` CLI, which your work machine's Group Policy blocks —
use Render/Railway/Replit there instead.)
