# CLAUDE.md

Ce fichier guide Claude Code (claude.ai/code) quand il travaille dans ce dépôt.

## Projet

Application mobile et web de l'ASBL **Bx-Jeunes Impact** (Bruxelles). Elle centralise les activités, les groupes, les membres, les projets, les actualités et les partenaires des jeunes. L'utilisateur (mmprojet2025-byte) est le **responsable du projet**. M-Anjum et liseben étaient des stagiaires : leur travail est terminé. L'utilisateur travaille seul pour le moment, mais deux nouveaux stagiaires rejoindront le projet plus tard : les règles Git ci-dessous restent valables pour eux. Le dépôt GitHub est `mmprojet2025-byte/Bx-Jeunes-Impact-App`. Les tâches sont suivies dans les GitHub Issues. L'application n'est pas déployée. `README.md` décrit le projet et son avancement.

## Commandes

Base de données : PostgreSQL 16, base `bxji_dev` (voir `database/README.md`). La base locale tourne dans Docker, sur le port `5432` par défaut, comme dans `database/README.md`. Si ce port est déjà pris sur la machine, en choisir un autre dans la commande `docker run` (par exemple `-p 5433:5432`) et dans `DB_URL` du fichier `.env`.

Backend (dans `backend-spring/`) :
- Compiler : `./mvnw compile`
- Lancer les tests unitaires (sans base) : `./mvnw test -Dtest='JwtServiceTest,AuthenticationServiceTest,GlobalExceptionHandlerTest'`. Ne pas lancer `./mvnw test` seul : `ApiApplicationTests` charge tout le contexte Spring et se connecte à la base PostgreSQL locale.
- Lancer l'API : d'abord charger les variables de `backend-spring/.env` (`set -a; source .env; set +a`), puis `./mvnw spring-boot:run`, et ouvrir http://localhost:8081. Flyway ne s'exécute pas pour l'instant (voir « État actuel »).

Frontend (dans `frontend-flutter/`) :
- Installer les dépendances : `flutter pub get`
- Lancer contre le backend local : `flutter run` (adresse par défaut `http://10.0.2.2:8081`, c'est-à-dire l'ordinateur vu depuis l'émulateur Android ; pour le web ou iOS, passer `--dart-define=API_BASE_URL=http://localhost:8081`).
- Lancer contre le backend de développement sur Render : `./run-dev.sh` (première requête lente, environ 30 s, si le serveur est en veille).
- Régénérer le code après une modification d'un modèle freezed / json_serializable : `./build_runner.sh`.
- Vérifier le code : `flutter analyze`
- Lancer les tests : `flutter test`

## Architecture

### Backend (Java 21, Spring Boot 4, package `com.bxjeunesimpact.api`)

- `controller/` : contrôleurs REST, toutes les routes commencent par `/api`.
- `service/`, `repository/` (Spring Data JPA), `entity/` (et `entity/enums/`), `dto/request/`, `dto/response/`, `mapper/`.
- `security/` : `SecurityConfig` (CORS, CSRF désactivé, API sans session, filtre JWT), `ApplicationConfig`, `JwtService`, `JwtAuthenticationFilter`. Routes publiques : `/api/auth/login`, `/register`, `/refresh`, `/forgot-password`, Swagger et `GET /api/news/**`. Toutes les autres demandent un jeton. `@EnableMethodSecurity` est actif : les droits par rôle se mettent avec `@PreAuthorize`.
- Rôles : `YOUTH`, `GROUP_REFERENT`, `PROJECT_MANAGER`, `PARTNER`, `ADMIN`, `SUPER_ADMIN`.
- Jetons : accès 1 jour, refresh 7 jours (`application.security.jwt.*`). Origines CORS : `application.cors.allowed-origins`.
- `exception/` : `GlobalExceptionHandler` renvoie un `ErrorResponse` (validation, ressource introuvable, accès refusé…).
- Migrations Flyway : `src/main/resources/db/migration/`, de `V1` à `V8`. `V8` ajoute des comptes de test, réservés au développement.

### Frontend (Flutter, Dart 3)

- Riverpod (avec générateur), GoRouter (`lib/core/router/` : `app_router.dart`, `auth_guard.dart`, `route_names.dart`), Dio, `flutter_secure_storage` pour les jetons, freezed et json_serializable, traductions dans `lib/l10n/` (`l10n.yaml`).
- `lib/core/constants/app_config.dart` : environnement (`--dart-define=ENV`), adresse de l'API (`API_BASE_URL`) et liste des endpoints.
- Une fonctionnalité par dossier : `lib/features/<domaine>/data` (modèles, repositories qui appellent l'API), `application` (providers), `presentation/screens` et `presentation/widgets`. Domaines : `activities`, `admin`, `auth`, `dashboard`, `groups`, `members`, `profile`, `projects`.
- Tests : `test/`, avec `mocktail` et les aides de `test/helpers/` (`mock_api_service.dart`, `pump_app.dart`, `test_data.dart`).

## État actuel (décembre 2026)

À mettre à jour quand un point est réglé. Le travail de remise en état suit `docs/PLAN.md`, à partir des points de `docs/AUDIT.md`.

- Le backend ne fournit que `POST /api/auth/register`, `POST /api/auth/login` et `GET /api/auth/me`.
- Erreurs de l'API (#71) : toutes au format `ErrorResponse`. Sans jeton : 401 `UNAUTHORIZED` ; jeton expiré : 401 `TOKEN_EXPIRED` ; jeton invalide, refresh token utilisé comme jeton d'accès ou compte désactivé : 401 `INVALID_TOKEN`. Route inconnue 404, JSON illisible 400, mauvaise méthode 405, type de contenu 415, contrainte violée 409.
- Jetons (#73) : le jeton d'accès porte `token_type=access` et dure 1 jour (`expiresIn` = 86400). Le refresh token est une valeur aléatoire opaque ; la base n'en garde que le hash SHA-256 (`RefreshTokenService`). `/auth/refresh` et `/auth/logout` n'existent pas encore.
- Fichiers Java **vides** (0 octet) : `controller/ActivityController`, `ProjectController`, `StatController`, `service/ActivityService` et `ProjectService`.
- Le frontend appelle déjà `/auth/refresh`, `/auth/forgot-password`, `/activities`, `/projects`, `/groups`, `/users`, `/news`, `/stats`, `/partners`, `/notifications` et `/participation-requests`. Pour créer une route backend, partir de ce qu'attend le repository correspondant dans `lib/features/*/data/`.
- **Flyway ne s'exécute jamais.** Spring Boot 4 demande le module `spring-boot-starter-flyway`, absent du `pom.xml` (seuls `flyway-core` et `flyway-database-postgresql` y sont). Les migrations `V1` à `V8` n'ont donc jamais été appliquées : c'est Hibernate (`spring.jpa.hibernate.ddl-auto=update`) qui crée les tables à partir des entités. Les tables `projects`, `partners` et `activities` n'existent pas en base.
- La branche distante `50-front-what-is-missing` (non fusionnée, sans pull request) remplace `Navigator` par GoRouter dans les écrans de connexion. `main` a déjà corrigé `login_screen` et `forgot_password_screen` ; il reste à refaire la correction dans `register_screen.dart` sur une nouvelle branche.

## Règles

- **Secrets** : jamais écrits dans le code ni dans un commit, toujours lus dans des variables d'environnement. Ne jamais afficher la valeur d'un secret, ni lire `.env`.
- **Base de données** : ne lance jamais de commande qui lit, modifie ou vide la base (`psql`, `pg_dump`, `dropdb`, `flyway clean`, `DROP`, `TRUNCATE`…). Le hook `.claude/hooks/proteger_base.py` en bloque une partie ; la règle s'applique même quand rien ne l'empêche. Conséquence du hook : une commande qui contient seulement ces mots (un `grep`, un message de commit) est bloquée aussi ; il faut la reformuler, sans contourner le hook.
- **Migrations Flyway** : ne pas modifier `V1` à `V8` sans l'accord de l'utilisateur. Elles n'ont jamais été exécutées (Flyway était inactif) : si l'une d'elles échoue au premier lancement, la corriger est permis, avec accord, tant qu'aucune base partagée ne l'a appliquée. Ensuite, tout changement de schéma passe par une nouvelle migration (`V9` et suivantes). Chaque nouvelle migration est relue avant le commit.
- **Droits** : chaque nouvelle route a un `@PreAuthorize` adapté aux rôles. Un jeune ne voit et ne modifie que ses propres données.
- **Données personnelles** : les membres sont des jeunes, parfois mineurs (RGPD). Les réponses de l'API passent par des DTO avec seulement les champs utiles, jamais par l'entité, et jamais le mot de passe.
- Ne jamais modifier à la main les fichiers `.g.dart` et `.freezed.dart` : les régénérer avec `./build_runner.sh`.
- N'inventez aucune information sur l'ASBL (contacts, chiffres, partenaires, témoignages).
- **Git** (Gitflow simplifié de `backend-spring/README.md`) : une branche par ticket (`feature/<scope>-<numéro-du-ticket>-<nom-court>`, `bugfix/…`), une pull request pour fusionner, **jamais de push direct sur `main`**. La branche `dev` décrite dans ce README n'existe pas encore sur GitHub : demander avant de la créer. Les branches des anciens stagiaires peuvent contenir du travail non fusionné : les examiner avec l'utilisateur avant toute suppression ou fusion.
- Commits au format Conventional Commits : `<type>(<scope>): <description>`, avec le scope `backend`, `frontend`, `database` ou `docs`. Utiliser le skill `/commit-propre`.

## Façon de travailler

- L'utilisateur est étudiant : explique chaque changement simplement avant de le faire.
- Avance par petites étapes, chacune testable seule.
- Après un changement du backend, lance `./mvnw compile` ; après un changement du frontend, lance `flutter analyze`.
- Demande son accord avant de modifier un fichier, de faire un commit ou un push.
- N'invente jamais d'informations.
- Réponds en français.
