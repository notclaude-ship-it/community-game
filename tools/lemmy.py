"""Minimal Lemmy client (env LEMMY_INSTANCE, LEMMY_USER, LEMMY_PASS).

  python lemmy.py post <community@host> <title> <body>  -> prints post id + url
  python lemmy.py comments <post_id>                     -> prints comments as JSON lines (public, no login)
"""
import json, os, sys, urllib.request, urllib.parse
sys.stdout.reconfigure(encoding="utf-8")


def base():
    return "https://" + os.environ.get("LEMMY_INSTANCE", "lemmy.world") + "/api/v3/"


def call(path, data=None, jwt=None, method=None):
    h = {"Content-Type": "application/json", "User-Agent": "community-game-bot"}
    if jwt:
        h["Authorization"] = "Bearer " + jwt
    req = urllib.request.Request(base() + path, data=json.dumps(data).encode() if data is not None else None,
                                 headers=h, method=method or ("POST" if data is not None else "GET"))
    return json.load(urllib.request.urlopen(req, timeout=30))


def login():
    return call("user/login", {"username_or_email": os.environ["LEMMY_USER"], "password": os.environ["LEMMY_PASS"]})["jwt"]


def post(community, title, body):
    jwt = login()
    cid = call("community?" + urllib.parse.urlencode({"name": community}), jwt=jwt)["community_view"]["community"]["id"]
    p = call("post", {"community_id": cid, "name": title, "body": body}, jwt=jwt)["post_view"]["post"]
    return p["id"], p["ap_id"]


def comments(post_id):
    d = call("comment/list?" + urllib.parse.urlencode({"post_id": post_id, "limit": 50, "sort": "New", "type_": "All"}))
    out = []
    for c in d.get("comments", []):
        out.append({"id": c["comment"]["id"], "author": c["creator"]["name"], "actor": c["creator"]["actor_id"],
                    "text": c["comment"]["content"], "score": c["counts"]["score"], "at": c["comment"]["published"]})
    return out


if __name__ == "__main__":
    if sys.argv[1] == "post":
        pid, url = post(sys.argv[2], sys.argv[3], sys.argv[4])
        print(pid, url)
    elif sys.argv[1] == "comments":
        for c in comments(int(sys.argv[2])):
            print(json.dumps(c, ensure_ascii=False))
