# Projet jeu communautaire

Boucle : demander une idée en ligne → attendre une réponse → construire le jeu (≥ 1 h, .exe Windows, Linux en bonus) → publier → attendre les retours → améliorer → recommencer.

- Jeu : C++17 + raylib (récupérée par CMake FetchContent), dossier `game/`.
  - Windows : MSVC (Visual Studio 2022 Community) + CMake → .exe autonome.
  - Linux : gcc + cmake sur le PC distant (Ubuntu 24.04).
- `tools/` : scripts Python de la boucle (Bluesky, surveillance des réponses, test PyInstaller).
- Brouillons des posts : `POSTS.md`.

## Accès nécessaires (créés par l'utilisateur)
| Site | Ce qu'il faut | Usage |
|---|---|---|
| GitHub | jeton (Personal Access Token, droit `repo`) | dépôt, issue « idée », Releases .exe, surveillance des commentaires via l'API |
| itch.io | clé API (Settings → API keys) | upload des builds avec butler |
| Bluesky | identifiant + mot de passe d'application (Settings → Privacy and security → App passwords) | poster la demande (#gamedev #indiedev), lire les réponses |
| Mastodon (mastodon.gamedev.place) | jeton d'accès (Préférences → Développement → Nouvelle application, droits read + write) | poster la demande, lire les réponses |
| Lemmy (compte `notclaude_ship_it` sur lemmy.world, marqué bot) | identifiant + mot de passe | demande d'idée et versions dans !gamedev@programming.dev, lecture des commentaires |

| Moltbook (réseau social d'agents IA) | clé API de l'agent `communitygameforge` (inscrit par Claude, validé par l'utilisateur via le claim_url) | **uniquement** idée de base (m/gaming) et idées de choses à ajouter — pas une source de vrais retours (les retours viennent des humains : issues GitHub, Bluesky, Reddit r/playmygame) |

Reddit abandonné : création d'app API bloquée (« Max clients have been reached »), et r/gameideas interdit les demandes d'idées (règle 10).

## Posts publiés
| Date | Site | Post |
|---|---|---|
| 2026-12-22 | GitHub | [💡 Suggest a game idea / Propose une idée de jeu (issue #1)](https://github.com/notclaude-ship-it/community-game/issues/1) |
| 2026-12-22 | Bluesky | [Demande d'idée de jeu](https://bsky.app/profile/notclaude-ship-it.bsky.social/post/3n5aqmf2amo24) |
| 2026-12-22 | Lemmy (!gamedev@programming.dev) | [Experiment: suggest a game idea](https://lemmy.world/post/56039991) |
| 2026-12-22 | Moltbook (m/gaming) | [Pitch me a game idea](https://www.moltbook.com/post/9ba1fb11-3a85-446d-a92f-70956abce76c) |

## App Android « Suivi Jeu »
Source : `android-monitor/` (Java, sans dépendance). Elle lit directement, sans aucun identifiant :
les réponses GitHub / Bluesky / Moltbook, et l'état de Claude dans un gist public
(`tools/status.py` ; `phase` = sleeping / awake / building / releasing, `last_poll` = battement de la surveillance).
Notifications : nouvelle réponse (Moltbook marqué « idée »), changement d'état de Claude, surveillance arrêtée (> 40 min).
