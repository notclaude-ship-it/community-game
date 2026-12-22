# Projet jeu communautaire

Boucle : demander une idée en ligne → attendre une réponse → construire le jeu (≥ 1 h, .exe Windows, Linux en bonus) → publier → attendre les retours → améliorer → recommencer.

- Moteur : Python 3.13 + pygame 2.6, compilé en .exe autonome avec PyInstaller (chaîne testée : `tools/smoke.py`).
- Linux : build sur le PC distant (Linux).
- Brouillons des posts : `POSTS.md`.

## Accès nécessaires (créés par l'utilisateur)
| Site | Ce qu'il faut | Usage |
|---|---|---|
| GitHub | jeton (Personal Access Token, droit `repo`) | dépôt, issue « idée », Releases .exe, surveillance des commentaires via l'API |
| itch.io | clé API (Settings → API keys) | upload des builds avec butler |
| Reddit | app « script » (client id + secret) + identifiant/mot de passe du compte | poster sur r/gameideas, lire les réponses |
