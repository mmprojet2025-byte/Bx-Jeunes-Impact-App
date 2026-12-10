# Plan de remise en état du projet

Ce plan suit `docs/AUDIT.md` (les codes C1, I8, M16… renvoient aux lignes de l'audit).
Une case est cochée quand l'étape est fusionnée dans `main`. Si une session s'arrête,
on reprend à la première case non cochée.

**Règles de travail (pour chaque phase)**
- Un ticket GitHub, puis une branche depuis `main` à jour (`feature/` ou `bugfix/<numéro>-<nom>`).
- Un commit par petite étape, au format Conventional Commits, avec un corps qui dit ce qui change,
  pourquoi (point de l'audit) et comment c'est testé.
- Après chaque commit : `./mvnw compile` (et `flutter analyze` pour le front), puis les tests :
  curl sur l'API relancée, ou tests unitaires ciblés (`./mvnw test -Dtest=...`, jamais `./mvnw test` seul).
- Fin de phase : push, PR qui ferme le ticket avec le tableau des résultats, relecture Codex,
  fusion si elle est propre, retour sur `main`, suppression de la branche.
- La case cochée ici et « État actuel » de CLAUDE.md sont mis à jour dans la PR suivante.
- Remarques de la relecture Codex :
  - **P1 et P2** : toujours corrigées dans la PR.
  - **P3** : corrigées seulement si elles touchent au code. Sur une PR de documentation, elles sont
    notées dans la description de la PR, et la PR est fusionnée sans redemander de relecture.
  - Une PR déjà relue deux fois par Codex ne fait plus l'objet d'une nouvelle demande de relecture
    pour des P3.

⚠️ = étape qui attend une décision ou une action du responsable du projet.

---

## Phase 0 — Plan et audit

- [x] 0.1 Ajouter `docs/AUDIT.md` et ce plan, mettre à jour « État actuel » de CLAUDE.md
  (branche `docs/plan-et-audit`, PR #75).

## Phase 1 — Activer Flyway (audit étape 4 : C3, C4, C5)

- [x] 1.1 Ticket #76 et branche `bugfix/76-activer-flyway`.
- [ ] 1.2 Ajouter `spring-boot-starter-flyway` au `pom.xml` (C4).
- [ ] 1.3 `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` sur les champs enum : `User.roles`, `Project.status`,
  `Activity.category`, `Partner.level`, `Registration.status` (C3).
- [ ] 1.4 Aligner les entités sur le schéma des migrations là où `validate` le demande, sans toucher
  aux migrations (par exemple `RefreshToken.expiryDate` : `Instant` face à `TIMESTAMP`, M4).
- [ ] 1.5 `spring.jpa.hibernate.ddl-auto=validate` (C4).
- [ ] 1.6 ⚠️ Réserver `V8` (comptes de test) au profil `dev` : la déplacer vers un dossier chargé
  seulement avec ce profil (C5). **Demande l'accord avant de déplacer V8.**
- [ ] 1.7 ⚠️ Recréer le conteneur `bxji-db` (commande lancée par le responsable du projet), puis
  premier démarrage : les 8 migrations s'appliquent, `validate` passe.
- [ ] 1.8 Tests curl : inscription (insertion dans `user_roles` avec `role_enum`), deux connexions,
  `/me`, codes d'erreur de #71.

## Phase 2 — Un frontend qui compile (C1, C2, C7, I10)

- [ ] 2.1 ⚠️ Flutter n'est pas installé sur le Mac : décider de son installation (nécessaire pour
  `flutter analyze`).
- [ ] 2.2 Ticket et branche.
- [ ] 2.3 Corriger les 22 imports cassés (19 écrans « À implémenter » et 3 widgets admin) (C1).
- [ ] 2.4 Corriger les 13 chemins d'API non interpolés (`r'${...}'`, `'\${...}'`) et
  `core/utils/formatters.dart` (C2).
- [ ] 2.5 Dossiers d'assets déclarés mais absents, et fichiers `.arb` vides (C7).
- [ ] 2.6 Supprimer `shared/providers/auth_interceptor.dart` et `shared/providers/refresh_interceptor.dart` (I10).
- [ ] 2.7 `flutter analyze` sans erreur.

## Phase 3 — Navigation du frontend (I8, I9)

- [ ] 3.1 Ticket et branche.
- [ ] 3.2 `register_screen.dart` : remplacer `Navigator.pushReplacementNamed` / `pushNamed` par GoRouter (I9).
- [ ] 3.3 Déconnexion forcée : remettre `authProvider` à « non connecté » pour que la redirection
  du routeur ramène à l'écran de connexion (I8).
- [ ] 3.4 `flutter analyze`, puis vérification manuelle (inscription, jeton expiré).

## Phase 4 — Sécurité des jetons (C6, I3, I4, M16, une partie de M3 et I12)

Fait dans le ticket #73 / PR #74.

- [x] 4.1 (3a) `expiresIn` et expiration du refresh token lus dans la configuration (I4).
- [x] 4.2 (3b) Jeton d'accès typé `token_type=access`, vérification de `isEnabled()` (C6, I3).
- [x] 4.3 (3c) Refresh token opaque, stocké haché en SHA-256 (C6, M3).
- [x] 4.4 (3d) Le 409 ne journalise que le nom de la contrainte (M16).
- [x] 4.5 (3e) 13 tests unitaires (I12).

## Phase 5 — `/auth/refresh`, `/auth/logout` et validation des entrées (I1, I6)

- [ ] 5.1 Ticket et branche.
- [ ] 5.2 `@Size` sur les DTO, alignés sur les colonnes (`VARCHAR(100)`, `VARCHAR(150)`, e-mail 255) (I6).
- [ ] 5.3 `POST /api/auth/refresh` : vérifie le hash et l'expiration du refresh token, émet une
  nouvelle paire et remplace l'ancien jeton (I1).
- [ ] 5.4 `POST /api/auth/logout` : supprime le refresh token (I1).
- [ ] 5.5 Tests unitaires et curl (refresh valide, expiré, inconnu ; logout puis refresh refusé).

## Phase 6 — Contrat d'API, puis les routes une par une (I11)

- [ ] 6.1 ⚠️ Écrire `docs/api_specs.md` : trancher les routes en double ou contradictoires
  (`/activities` paginé ou liste, « mes inscriptions », « mes projets », notifications) et le format
  de page (DTO `PageResponse`). **Contrat à valider avant de coder.**
- [ ] 6.2 Activités : `GET /api/activities` (paginé, filtre `category`), avec `@PreAuthorize` et DTO.
- [ ] 6.3 Activités : `GET /api/activities/{id}`.
- [ ] 6.4 Activités : `POST`, `PUT`, `DELETE` (rôles à confirmer dans le contrat).
- [ ] 6.5 Routes suivantes, dans l'ordre du contrat (inscriptions, projets, groupes, membres…).

---

## Hors plan (à décider plus tard)

- ⚠️ RGPD (I7, M15) : date de naissance, consentement parental, e-mail du parent, droit à l'effacement.
  Décisions à prendre avec l'ASBL avant tout code.
- Limitation des tentatives de connexion (I13), à faire avant tout déploiement public.
- Points mineurs M2 à M15 (dépendances, doublons, logs, documentation). M1 est réglé
  (dossier `config/` supprimé), M16 l'est par la phase 4.
