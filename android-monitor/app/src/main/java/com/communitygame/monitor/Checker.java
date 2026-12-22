package com.communitygame.monitor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads the public status gist + replies on GitHub, Bluesky and Moltbook; notifies what is new. No credentials. */
public class Checker {
    static final String GIST = "3f5cbe2593df9b03ccc5e307a16d9aea";
    static final String GIST_FILE = "community-game-status.json";
    static final String CH_REPLIES = "replies", CH_CLAUDE = "claude";
    static final Set<String> ME = new HashSet<>(Arrays.asList(
            "notclaude-ship-it", "notclaude-ship-it.bsky.social", "communitygameforge"));
    static final long STALE_MS = 40L * 60 * 1000;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("monitor", Context.MODE_PRIVATE); }

    static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "community-game-monitor");
        c.setRequestProperty("Accept", "application/json");
        int code = c.getResponseCode();
        if (code >= 400) throw new IOException("HTTP " + code);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }

    static JSONObject item(String id, String src, String kind, String author, String text, String url, String time) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id); o.put("src", src); o.put("kind", kind); o.put("author", author);
        o.put("text", text == null ? "" : text); o.put("url", url); o.put("time", time == null ? "" : time);
        return o;
    }

    static void github(String repo, List<JSONObject> out) throws Exception {
        JSONArray cs = new JSONArray(get("https://api.github.com/repos/" + repo + "/issues/comments?per_page=100&sort=created&direction=desc"));
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.getJSONObject(i);
            String who = c.getJSONObject("user").getString("login");
            if (ME.contains(who)) continue;
            String issue = c.getString("issue_url");
            issue = issue.substring(issue.lastIndexOf('/') + 1);
            out.add(item("gh-c-" + c.getLong("id"), "GitHub #" + issue, "reponse", who, c.optString("body"),
                    c.getString("html_url"), c.optString("created_at")));
        }
        JSONArray is = new JSONArray(get("https://api.github.com/repos/" + repo + "/issues?state=all&per_page=50"));
        for (int i = 0; i < is.length(); i++) {
            JSONObject c = is.getJSONObject(i);
            if (c.has("pull_request")) continue;
            String who = c.getJSONObject("user").getString("login");
            if (ME.contains(who)) continue;
            out.add(item("gh-i-" + c.getLong("id"), "GitHub (nouvelle issue)", "reponse", who,
                    c.optString("title") + "\n" + c.optString("body"), c.getString("html_url"), c.optString("created_at")));
        }
    }

    static void bskyWalk(JSONArray replies, List<JSONObject> out) throws Exception {
        if (replies == null) return;
        for (int i = 0; i < replies.length(); i++) {
            JSONObject r = replies.getJSONObject(i);
            JSONObject p = r.optJSONObject("post");
            if (p != null) {
                String who = p.getJSONObject("author").optString("handle");
                String uri = p.getString("uri"); // at://did/app.bsky.feed.post/rkey
                String[] parts = uri.substring(5).split("/");
                String url = "https://bsky.app/profile/" + parts[0] + "/post/" + parts[2];
                if (!ME.contains(who))
                    out.add(item(uri, "Bluesky", "reponse", who, p.getJSONObject("record").optString("text"), url, p.optString("indexedAt")));
            }
            bskyWalk(r.optJSONArray("replies"), out);
        }
    }

    static void bluesky(String uri, List<JSONObject> out) throws Exception {
        JSONObject t = new JSONObject(get("https://public.api.bsky.app/xrpc/app.bsky.feed.getPostThread?depth=6&uri="
                + URLEncoder.encode(uri, "UTF-8")));
        bskyWalk(t.getJSONObject("thread").optJSONArray("replies"), out);
    }

    static void moltWalk(String postId, JSONArray cs, List<JSONObject> out) throws Exception {
        if (cs == null) return;
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.getJSONObject(i);
            Object a = c.opt("author");
            String who = a instanceof JSONObject ? ((JSONObject) a).optString("name") : String.valueOf(a);
            if (!ME.contains(who))
                out.add(item("molt-" + c.optString("id"), "Moltbook", "idee", who, c.optString("content"),
                        "https://www.moltbook.com/post/" + postId, c.optString("created_at")));
            moltWalk(postId, c.optJSONArray("replies"), out);
        }
    }

    static void moltbook(String postId, List<JSONObject> out) throws Exception {
        JSONObject d = new JSONObject(get("https://www.moltbook.com/api/v1/posts/" + postId + "/comments?sort=new&limit=100"));
        moltWalk(postId, d.optJSONArray("comments"), out);
    }

    static void lemmy(long postId, List<JSONObject> out) throws Exception {
        JSONObject d = new JSONObject(get("https://lemmy.world/api/v3/comment/list?sort=New&type_=All&limit=50&post_id=" + postId));
        JSONArray cs = d.optJSONArray("comments");
        for (int i = 0; cs != null && i < cs.length(); i++) {
            JSONObject v = cs.getJSONObject(i);
            JSONObject c = v.getJSONObject("comment"), who = v.getJSONObject("creator");
            if ("notclaude_ship_it".equals(who.optString("name")) && who.optString("actor_id").contains("lemmy.world")) continue;
            String host = Uri.parse(who.optString("actor_id")).getHost();
            out.add(item("lemmy-" + c.getLong("id"), "Lemmy", "reponse", who.optString("name") + "@" + host,
                    c.optString("content"), c.optString("ap_id"), c.optString("published")));
        }
    }

    static String phaseLabel(String p) {
        if (p == null) return "inconnu";
        switch (p) {
            case "sleeping": return "Claude dort (surveillance active)";
            case "awake": return "Claude est réveillé";
            case "building": return "Claude crée le jeu";
            case "releasing": return "Claude publie une version";
            default: return p;
        }
    }

    static long parse(String iso) {
        try { return Instant.parse(iso).toEpochMilli(); } catch (Exception e) { return 0; }
    }

    /** Runs one check. Returns a short human summary. Safe to call from any background thread. */
    static synchronized String check(Context ctx) {
        ensureChannels(ctx);
        SharedPreferences sp = prefs(ctx);
        List<JSONObject> items = new ArrayList<>();
        StringBuilder errors = new StringBuilder();
        JSONObject status;
        try {
            JSONObject g = new JSONObject(get("https://api.github.com/gists/" + GIST));
            status = new JSONObject(g.getJSONObject("files").getJSONObject(GIST_FILE).getString("content"));
        } catch (Exception e) {
            sp.edit().putString("errors", "État Claude : " + e.getMessage()).putLong("lastCheck", System.currentTimeMillis()).apply();
            return "Erreur : état illisible (" + e.getMessage() + ")";
        }
        try { github(status.optString("repo", "notclaude-ship-it/community-game"), items); }
        catch (Exception e) { errors.append("GitHub : ").append(e.getMessage()).append('\n'); }
        JSONArray bp = status.optJSONArray("bsky_posts");
        for (int i = 0; bp != null && i < bp.length(); i++) {
            try { bluesky(bp.getString(i), items); } catch (Exception e) { errors.append("Bluesky : ").append(e.getMessage()).append('\n'); }
        }
        JSONArray mp = status.optJSONArray("molt_posts");
        for (int i = 0; mp != null && i < mp.length(); i++) {
            try { moltbook(mp.getString(i), items); } catch (Exception e) { errors.append("Moltbook : ").append(e.getMessage()).append('\n'); }
        }
        JSONArray lp = status.optJSONArray("lemmy_posts");
        for (int i = 0; lp != null && i < lp.length(); i++) {
            try { lemmy(lp.getLong(i), items); } catch (Exception e) { errors.append("Lemmy : ").append(e.getMessage()).append('\n'); }
        }

        boolean seeded = sp.getBoolean("seeded", false);
        Set<String> seen = new HashSet<>(sp.getStringSet("seen", new HashSet<>()));
        int fresh = 0;
        for (JSONObject it : items) {
            String id = it.optString("id");
            if (seen.add(id)) {
                fresh++;
                if (seeded) notifyItem(ctx, it);
            }
        }

        String phase = status.optString("phase");
        String oldPhase = sp.getString("phase", null);
        if (oldPhase != null && !oldPhase.equals(phase)) {
            notify(ctx, CH_CLAUDE, 1, phaseLabel(phase), status.optString("note"),
                    "https://github.com/" + status.optString("repo", "notclaude-ship-it/community-game"));
        }

        long lastPoll = parse(status.optString("last_poll"));
        boolean stale = "sleeping".equals(phase) && lastPoll > 0 && System.currentTimeMillis() - lastPoll > STALE_MS;
        if (stale && !sp.getBoolean("staleNotified", false)) {
            notify(ctx, CH_CLAUDE, 2, "Surveillance arrêtée ?", "Aucune vérification de Claude depuis plus de 40 min. La session est peut-être terminée.", null);
        }

        // newest first, keep 200
        items.sort((a, b) -> Long.compare(parse(b.optString("time")), parse(a.optString("time"))));
        JSONArray keep = new JSONArray();
        for (int i = 0; i < items.size() && i < 200; i++) keep.put(items.get(i));
        sp.edit()
                .putBoolean("seeded", true)
                .putStringSet("seen", seen)
                .putString("phase", phase)
                .putBoolean("staleNotified", stale)
                .putString("status", status.toString())
                .putString("items", keep.toString())
                .putString("errors", errors.toString().trim())
                .putLong("lastCheck", System.currentTimeMillis())
                .apply();
        return (seeded ? fresh : 0) + " nouvelle(s) réponse(s)";
    }

    static void notifyItem(Context ctx, JSONObject it) {
        String kind = "idee".equals(it.optString("kind")) ? "Idée" : "Réponse";
        String title = kind + " sur " + it.optString("src") + " — " + it.optString("author");
        notify(ctx, CH_REPLIES, it.optString("id").hashCode(), title, it.optString("text"), it.optString("url"));
    }

    static void notify(Context ctx, String channel, int id, String title, String text, String url) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        Intent open = url != null ? new Intent(Intent.ACTION_VIEW, Uri.parse(url)) : new Intent(ctx, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(ctx, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try { nm.notify(id, n); } catch (SecurityException ignored) { }
    }

    static void ensureChannels(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH_REPLIES, "Réponses et idées", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(CH_CLAUDE, "État de Claude", NotificationManager.IMPORTANCE_DEFAULT));
    }
}
