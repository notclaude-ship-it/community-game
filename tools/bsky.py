"""Minimal Bluesky client: post (with clickable links/hashtags) and read replies.

Usage:
  python bsky.py post "text"           -> prints post uri
  python bsky.py replies <at-uri>      -> prints replies as JSON lines
Credentials come from env BSKY_USER / BSKY_PASS (app password).
"""
import json, os, re, sys, urllib.request, urllib.parse, datetime
sys.stdout.reconfigure(encoding="utf-8")

API = "https://bsky.social/xrpc/"


def call(method, data=None, token=None, params=None):
    url = API + method + ("?" + urllib.parse.urlencode(params) if params else "")
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=json.dumps(data).encode() if data is not None else None,
                                 headers=headers, method="POST" if data is not None else "GET")
    return json.load(urllib.request.urlopen(req))


def session():
    return call("com.atproto.server.createSession",
                {"identifier": os.environ["BSKY_USER"], "password": os.environ["BSKY_PASS"]})


def facets(text):
    out, b = [], text.encode()
    for m in re.finditer(rb"https?://[^\s]+", b):
        out.append({"index": {"byteStart": m.start(), "byteEnd": m.end()},
                    "features": [{"$type": "app.bsky.richtext.facet#link", "uri": m.group().decode()}]})
    for m in re.finditer(rb"(?<![\w/])#([A-Za-z0-9_]+)", b):
        out.append({"index": {"byteStart": m.start(), "byteEnd": m.end()},
                    "features": [{"$type": "app.bsky.richtext.facet#tag", "tag": m.group(1).decode()}]})
    return out


def post(text, reply_to=None):
    s = session()
    rec = {"$type": "app.bsky.feed.post", "text": text, "facets": facets(text),
           "createdAt": datetime.datetime.now(datetime.timezone.utc).isoformat().replace("+00:00", "Z"),
           "langs": ["en", "fr"]}
    if reply_to:
        rec["reply"] = reply_to
    r = call("com.atproto.repo.createRecord", {"repo": s["did"], "collection": "app.bsky.feed.post", "record": rec}, s["accessJwt"])
    return r["uri"]


def replies(uri):
    s = session()
    t = call("app.bsky.feed.getPostThread", token=s["accessJwt"], params={"uri": uri, "depth": 6})

    def walk(node):
        for r in node.get("replies", []) or []:
            p = r.get("post", {})
            yield {"author": p.get("author", {}).get("handle"), "text": p.get("record", {}).get("text"),
                   "likes": p.get("likeCount", 0), "uri": p.get("uri"), "at": p.get("indexedAt")}
            yield from walk(r)
    return list(walk(t["thread"]))


if __name__ == "__main__":
    if sys.argv[1] == "post":
        print(post(sys.argv[2]))
    elif sys.argv[1] == "replies":
        for r in replies(sys.argv[2]):
            print(json.dumps(r, ensure_ascii=False))
