---
name: commit-propre
description: Prépare un commit propre au format Conventional Commits de l'équipe. À utiliser quand je demande de commiter.
disable-model-invocation: true
allowed-tools: Bash(git status *), Bash(git diff *), Bash(git branch *)
---

# Préparer un commit propre

Réponds en français et explique simplement chaque étape.

## 1. Vérifier la branche

- Lance `git branch --show-current`.
- Si la branche est `main`, arrête-toi : rappelle que l'équipe ne travaille jamais directement sur `main` et propose de créer une branche `feature/<scope>-<numéro-du-ticket>-<nom-court>` (ou `bugfix/…`). Demande le numéro du ticket GitHub si tu ne le connais pas.

## 2. Montrer l'état du dépôt

- Lance `git status` et affiche le résultat.
- Lance `git diff` (et `git diff --staged` si des fichiers sont déjà indexés).
- Résume les changements en quelques phrases simples : quels fichiers, et ce qui a changé dans chacun.
- Signale tout fichier qui ne doit pas être commité : secret, `.env`, mot de passe ou clé visible dans le diff, dossier `target/`, `.dart_tool/`, `build/`.
- S'il n'y a aucun changement, dis-le et arrête-toi.

## 3. Proposer un message de commit

Propose un message en français au format `<type>(<scope>): <description courte>`.

Le scope est `backend`, `frontend`, `database` ou `docs`. Choisis un seul type parmi :

| Type       | Quand l'utiliser |
|------------|------------------|
| `feat`     | Nouvelle fonctionnalité visible |
| `fix`      | Correction d'un bug |
| `docs`     | Documentation uniquement (README, CLAUDE.md, commentaires) |
| `chore`    | Maintenance : configuration, dépendances, outils |
| `refactor` | Réorganisation du code sans changer son comportement |
| `test`     | Ajout ou modification de tests |

Explique en une ou deux phrases pourquoi ce type convient mieux que les autres.
Si les changements mélangent plusieurs sujets (par exemple backend et frontend), propose plutôt de les séparer en plusieurs commits.

## 4. Attendre mon accord

- Ne lance pas `git add` ni `git commit` avant que j'aie validé le message.
- Si je demande une modification, propose un nouveau message et attends de nouveau mon accord.

## 5. Ne jamais pousser

- Ne lance jamais `git push`, même après le commit.
- À la fin, rappelle que le push et la pull request restent à faire par moi, si je le souhaite.
