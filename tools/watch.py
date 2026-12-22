"""Poll GitHub issue comments/new issues and Bluesky replies; print NEW items.

state.json holds what is already seen. Exit code 0 + output when something new, 1 when nothing.
Usage: python watch.py [--once]
"""
import json, os, sys, urllib.request
sys.path.insert(0, os.path.dirname(__file__))
import bsky, molt, lemmy
sys.stdout.reconfigure(encoding="utf-8")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STATE = os.path.join(ROOT, "state.json")
REPO = "notclaude-ship-it/community-game"
ME = "notclaude-ship-it"


def gh(path):
    req = urllib.request.Request("https://api.github.com/" + path,
                                 headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"],
                                          "Accept": "application/vnd.github+json"})
    return json.load(urllib.request.urlopen(req))


def main():
    st = json.load(open(STATE, encoding="utf-8"))
    seen = set(st.get("seen", []))
    new = []
    # every comment on every issue of the repo + new issues (feedback)
    for c in gh(f"repos/{REPO}/issues/comments?per_page=100&sort=created&direction=desc"):
        if c["user"]["login"] != ME and ("gh-c-%d" % c["id"]) not in seen:
            new.append({"src": "github", "id": "gh-c-%d" % c["id"], "issue": c["issue_url"].rsplit("/", 1)[1],
                        "author": c["user"]["login"], "text": c["body"], "url": c["html_url"]})
    for i in gh(f"repos/{REPO}/issues?state=all&per_page=100"):
        if i["user"]["login"] != ME and ("gh-i-%d" % i["id"]) not in seen:
            new.append({"src": "github-issue", "id": "gh-i-%d" % i["id"], "author": i["user"]["login"],
                        "text": i["title"] + "\n" + (i["body"] or ""), "url": i["html_url"]})
    for uri in st.get("bsky_posts", []):
        try:
            for r in bsky.replies(uri):
                if r["author"] != os.environ["BSKY_USER"] and r["uri"] not in seen:
                    new.append({"src": "bluesky", "id": r["uri"], "author": r["author"], "text": r["text"],
                                "likes": r["likes"]})
        except Exception as e:  # keep polling GitHub even if Bluesky hiccups
            print("bsky error:", e, file=sys.stderr)
    for pid in st.get("molt_posts", []):  # Moltbook = base idea / feature ideas only, not player feedback
        try:
            for c in molt.comments(pid):
                if c["author"] != "communitygameforge" and ("molt-" + str(c["id"])) not in seen:
                    new.append({"src": "moltbook (ideas only, not feedback)", "id": "molt-" + str(c["id"]),
                                "author": c["author"], "text": c["text"], "score": c["score"]})
        except Exception as e:
            print("molt error:", e, file=sys.stderr)
    for pid in st.get("lemmy_posts", []):
        try:
            for c in lemmy.comments(pid):
                if c["author"] != "notclaude_ship_it" and ("lemmy-" + str(c["id"])) not in seen:
                    new.append({"src": "lemmy", "id": "lemmy-" + str(c["id"]), "author": c["actor"],
                                "text": c["text"], "score": c["score"]})
        except Exception as e:
            print("lemmy error:", e, file=sys.stderr)
    if not new:
        return 1
    for n in new:
        print(json.dumps(n, ensure_ascii=False))
    st["seen"] = sorted(seen | {n["id"] for n in new})
    json.dump(st, open(STATE, "w", encoding="utf-8"), indent=1, ensure_ascii=False)
    return 0


def heartbeat():
    # tell the phone app the watcher is alive; never let this change the exit code
    try:
        import status
        status.write(status.load_state(), {**status.current(status.load_state()), "last_poll": status.now()})
    except Exception as e:
        print("status heartbeat error:", e, file=sys.stderr)


if __name__ == "__main__":
    code = main()
    heartbeat()
    sys.exit(code)
