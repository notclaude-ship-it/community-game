"""Public status channel (a GitHub gist) read by the Android monitor app.

  python status.py create                      -> creates the gist, stores its id in state.json
  python status.py set <phase> [note]          -> phase: sleeping | awake | building | releasing ; sets last_wake when awake
  python status.py poll                        -> heartbeat: sets last_poll (called by watch.py each run)
The gist also lists the posts the app must watch (bsky_posts, molt_posts, github repo), so new release posts
reach the app without rebuilding it. Requires GH_TOKEN (gist scope).
"""
import json, os, sys, urllib.request, datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STATE = os.path.join(ROOT, "state.json")
FILE = "community-game-status.json"


def now():
    return datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def gh(method, path, data=None):
    req = urllib.request.Request("https://api.github.com/" + path, method=method,
                                 data=json.dumps(data).encode() if data is not None else None,
                                 headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"],
                                          "Accept": "application/vnd.github+json"})
    return json.load(urllib.request.urlopen(req, timeout=20))


def load_state():
    return json.load(open(STATE, encoding="utf-8"))


def current(st):
    g = gh("GET", "gists/" + st["status_gist"])
    return json.loads(g["files"][FILE]["content"])


def write(st, status):
    status["repo"] = "notclaude-ship-it/community-game"
    status["bsky_posts"] = st.get("bsky_posts", [])
    status["molt_posts"] = st.get("molt_posts", [])
    status["lemmy_posts"] = st.get("lemmy_posts", [])
    status["updated"] = now()
    body = {"files": {FILE: {"content": json.dumps(status, indent=1, ensure_ascii=False)}}}
    if st.get("status_gist"):
        gh("PATCH", "gists/" + st["status_gist"], body)
    else:
        body.update({"description": "community-game live status (read by the monitor app)", "public": False})
        st["status_gist"] = gh("POST", "gists", body)["id"]
        json.dump(st, open(STATE, "w", encoding="utf-8"), indent=1, ensure_ascii=False)


if __name__ == "__main__":
    st = load_state()
    cmd = sys.argv[1]
    if cmd == "create":
        write(st, {"phase": "sleeping", "note": "Waiting for game ideas", "last_wake": None, "last_poll": now()})
        print(st["status_gist"])
    elif cmd == "set":
        s = current(st)
        s["phase"] = sys.argv[2]
        s["note"] = sys.argv[3] if len(sys.argv) > 3 else ""
        if sys.argv[2] != "sleeping":
            s["last_wake"] = now()
        write(st, s)
        print("ok", s["phase"])
    elif cmd == "poll":
        s = current(st)
        s["last_poll"] = now()
        write(st, s)
