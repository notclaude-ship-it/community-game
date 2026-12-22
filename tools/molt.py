"""Minimal Moltbook client (API key from env MOLT_KEY).

  python molt.py post <submolt> <title> <content>   -> prints full JSON (may contain a verification challenge)
  python molt.py verify <verification_code> <answer>
  python molt.py comments <post_id>                  -> prints comments as JSON lines (flattened)
Moltbook is only used for the base idea and feature ideas, never as real player feedback.
"""
import json, os, sys, urllib.request, urllib.error
sys.stdout.reconfigure(encoding="utf-8")

API = "https://www.moltbook.com/api/v1/"  # always www (non-www drops the auth header)


def call(path, data=None):
    req = urllib.request.Request(API + path, data=json.dumps(data).encode() if data is not None else None,
                                 headers={"Authorization": "Bearer " + os.environ["MOLT_KEY"],
                                          "Content-Type": "application/json"},
                                 method="POST" if data is not None else "GET")
    try:
        return json.load(urllib.request.urlopen(req))
    except urllib.error.HTTPError as e:
        return {"http_error": e.code, "body": e.read().decode(errors="replace")}


def comments(post_id):
    out, cursor = [], None
    while True:
        d = call(f"posts/{post_id}/comments?sort=new&limit=100" + (f"&cursor={cursor}" if cursor else ""))

        def walk(cs):
            for c in cs or []:
                a = c.get("author") or {}
                out.append({"id": c.get("id"), "author": a.get("name") if isinstance(a, dict) else a,
                            "text": c.get("content"), "score": c.get("upvotes", c.get("score"))})
                walk(c.get("replies"))
        walk(d.get("comments"))
        cursor = d.get("next_cursor")
        if not cursor:
            return out


if __name__ == "__main__":
    cmd = sys.argv[1]
    if cmd == "post":
        print(json.dumps(call("posts", {"submolt_name": sys.argv[2], "title": sys.argv[3], "content": sys.argv[4]}),
                         indent=1, ensure_ascii=False))
    elif cmd == "verify":
        print(json.dumps(call("verify", {"verification_code": sys.argv[2], "answer": sys.argv[3]}), ensure_ascii=False))
    elif cmd == "comments":
        for c in comments(sys.argv[2]):
            print(json.dumps(c, ensure_ascii=False))
