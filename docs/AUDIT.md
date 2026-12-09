# Audit du projet Bx-Jeunes Impact (lecture seule, 9 décembre 2026)

Je n'ai rien modifié, rien commité et rien poussé, et je n'ai lancé aucune commande sur la base. `./mvnw compile` passe (code de sortie 0). Flutter n'étant pas installé, j'ai analysé le frontend en lisant le code et en vérifiant par un script que chaque fichier importé existe bien. Les points marqués « à confirmer » demandent un `flutter analyze`.

**Le correctif en cours** (`RefreshTokenRepository`, requête `@Modifying @Query`) est juste : le `DELETE` part en base tout de suite, avant l'`INSERT` du nouveau jeton. En revanche, le fichier non suivi `config/SecurityConfig.java` est une classe vide. Il ne provoque pas de conflit, car il n'a pas `@Configuration`, mais il ne faut pas le commiter.

## Suivi des corrections

Ce rapport décrit l'état du projet au moment de l'audit (9 décembre 2026). Les points corrigés depuis sont marqués ✅ dans les tableaux, ceux corrigés en partie 🟡. Le plan de travail est dans `docs/PLAN.md`.

| PR | Ticket | Points corrigés |
|---|---|---|
| #70 | – | Erreur 500 à la 2ᵉ connexion (correctif décrit plus haut) |
| #72 | #71 | I2, I5 |
| #74 | #73 | C6, I3, I4, M16 ; en partie M3 (reste la contrainte UNIQUE) et I12 |
| – | – | M1 (dossier `config/` supprimé avant la PR #70) |

## Critique

| # | Problème | Fichier et ligne | Pourquoi c'est un problème | Correction proposée |
|---|---|---|---|---|
| C1 | **L'application Flutter ne compile pas** : 22 fichiers importent des fichiers qui n'existent pas. Il s'agit des 19 écrans « À implémenter » (`../../../../../core/...`, soit 5 niveaux au lieu de 4) et de 3 widgets admin (`../data/...`). | Par exemple `activities/presentation/screens/activity_details_screen.dart:2-3`, `admin/presentation/widgets/partner_card.dart:3`, `notification_target_selector.dart:3`, `partner_level_badge.dart:2` | `app_router.dart` importe ces écrans, donc toute l'application est bloquée. | Corriger les chemins (`../../../../core/...`) ou passer aux imports `package:bx_jeunes_impact/...`. |
| C2 | **13 appels API vers une mauvaise adresse** : les chemins sont écrits en chaîne brute `r'${...}/$id'` ou avec `'\${...}/\$id'`, donc rien n'est remplacé. | `activity_repository.dart:19,27,30` ; `registration_repository.dart:11,15,19,22,26` ; `project_repository.dart:19,25,33,37` ; `participation_request_repository.dart:24,28` | L'URL envoyée contient littéralement `${AppConfig.activitiesEndpoint}/$id`. Toutes les pages de détail, de modification et de suppression échoueront. | Retirer le `r` et les `\` : `'${AppConfig.activitiesEndpoint}/$id'`. Même défaut dans `core/utils/formatters.dart:3-7`. |
| C3 | **Enums PostgreSQL natifs face à `@Enumerated(STRING)`** : les migrations créent `role_enum`, `project_status_enum`, etc., alors qu'Hibernate envoie du `varchar`. | `User.java:39-43` avec `V2:26` ; `Project.java:25-27` ; `Activity.java:27-29` ; `Partner.java:24-26` ; `Registration.java:32-34` avec `V4:16` | Dès que Flyway sera actif, l'inscription (insertion dans `user_roles`) échouera très probablement avec « column is of type role_enum but expression is of type character varying », donc une erreur 500. C'est aussi pour cela que les tables `projects`, `activities` et `partners` n'existent pas : Hibernate n'a pas pu créer de colonne d'un type inconnu. | Ajouter `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` sur chaque champ enum, `roles` compris. Cela reste cohérent avec ADR-001, qui a choisi les enums natifs. |
| C4 | **Le premier lancement de Flyway échouera sur la base locale** : les tables existent déjà (créées par Hibernate), mais il n'y a pas de table `flyway_schema_history`. De plus, `ddl-auto=update` continuerait à modifier le schéma en dehors des migrations. | `application.properties:17` ; `pom.xml` (pas de `spring-boot-starter-flyway`) | Flyway refuse un schéma non vide (« non-empty schema without schema history table »), et `V1`/`V2` entreraient en conflit avec les tables existantes. | Ajouter `spring-boot-starter-flyway`, passer à `ddl-auto=validate`, puis **recréer la base Docker locale** (c'est toi qui le fais, et c'est sans risque puisqu'elle ne sert qu'au développement). |
| C5 | **Comptes de test ADMIN et SUPER_ADMIN dans une migration normale**, tous avec le même mot de passe. | `V8__insert_test_users.sql:14-31` | `V8` s'exécutera dans tous les environnements, y compris Render et la future production. N'importe qui connaissant le mot de passe de test deviendrait administrateur. | Avec ton accord (V8 n'a jamais été appliquée), déplacer V8 dans un dossier réservé au développement (par exemple `db/dev-data`), ajouté à `spring.flyway.locations` seulement avec un profil `dev`. |
| C6 | ✅ **Corrigé (#73, PR #74)** — **Le refresh token est accepté comme jeton d'accès.** | `JwtAuthenticationFilter.java:48-57` ; `JwtService.java:56-58` | Le filtre accepte tout JWT correctement signé. Un refresh token (7 jours) donne donc accès à toute l'API. | Ajouter une information `type` (`access` ou `refresh`) dans le jeton et la vérifier dans le filtre. Mieux encore : utiliser un refresh token opaque (UUID) stocké sous forme de hash. |
| C7 | **Build Flutter probablement bloqué par la configuration** (à confirmer) : `assets/images/` et `assets/icons/` sont déclarés mais n'existent pas, et les `.arb` font 0 octet alors que `generate: true` est actif. | `pubspec.yaml` (section `assets`) ; `lib/l10n/app_fr.arb`, `app_en.arb`, `app_nl.arb` | Flutter refuse un dossier d'assets absent, et `gen-l10n` échoue sur un fichier JSON vide. | Créer les dossiers (avec `.gitkeep`) ou retirer ces lignes, et mettre `{}` (avec `@@locale`) dans chaque `.arb`. |

## Important

| # | Problème | Fichier et ligne | Pourquoi c'est un problème | Correction proposée |
|---|---|---|---|---|
| I1 | Il n'y a pas de route `/auth/refresh` ni `/auth/logout`. Le refresh token est enregistré en base mais n'est jamais utilisé ni révoqué. | `AuthenticationController.java` ; côté front : `auth_provider.dart:168`, `refresh_interceptor.dart:101` | Après 1 jour, le jeune est déconnecté. La déconnexion ne révoque rien côté serveur. | `POST /auth/refresh` (vérifie le jeton en base et son expiration, puis en émet un nouveau) et `POST /auth/logout` (supprime le jeton). |
| I2 | ✅ **Corrigé (#71, PR #72)** — Une requête sans jeton reçoit **403** et non 401, car aucun `authenticationEntryPoint` n'est configuré. Un jeton expiré ou falsifié fait lever une exception dans le filtre, hors de portée du `GlobalExceptionHandler`. | `SecurityConfig.java:35-71` ; `JwtAuthenticationFilter.java:48` | Le `RefreshInterceptor` du front n'agit que sur un 401 : il ne se déclenchera jamais. | `exceptionHandling(e -> e.authenticationEntryPoint(...401 au format ErrorResponse))`, plus un `try/catch (JwtException)` dans le filtre. |
| I3 | ✅ **Corrigé (#73, PR #74)** — Un compte désactivé (`active=false`) garde l'accès avec un jeton encore valide. | `JwtService.java:71-74` | La suppression « douce » ne coupe l'accès qu'au bout d'1 jour. | Ajouter `&& userDetails.isEnabled()` dans `isTokenValid`. |
| I4 | ✅ **Corrigé (#73, PR #74)** — Les durées des jetons sont incohérentes : `expiresIn` vaut 900 s (« 15 min ») alors que le jeton dure 1 jour, et `604800000L` est écrit en dur deux fois. | `AuthenticationService.java:59,67,89,96` ; `application.properties:30-32` | Le front reçoit une durée fausse, et deux sources de vérité existent pour la même valeur. | Exposer `getJwtExpiration()` et `getRefreshExpiration()` dans `JwtService`, puis calculer `expiresIn = jwtExpiration/1000`. |
| I5 | ✅ **Corrigé (#71, PR #72)** — Le gestionnaire « attrape-tout » transforme une route inconnue (404), un JSON mal formé (400) ou une méthode non permise (405) en **500**. `/me` lance une `RuntimeException`, ce qui donne aussi 500. | `GlobalExceptionHandler.java:79-84` ; `AuthenticationService.java:118` | Les codes d'erreur sont faux pour le front et les logs se remplissent de fausses erreurs critiques. | Ajouter des handlers pour `NoResourceFoundException`, `HttpMessageNotReadableException`, `HttpRequestMethodNotSupportedException` et `DataIntegrityViolationException`, et utiliser `ResourceNotFoundException` dans `/me`. |
| I6 | Les DTO n'ont pas de `@Size`, alors que la base limite à `VARCHAR(100)` pour les noms et `VARCHAR(150)` pour les titres. | `UserCreateRequest.java:18-22` ; `ProjectCreateRequest.java:6-7` ; `ActivityCreateRequest.java:9-10` | Une valeur trop longue provoquera une erreur 500 au lieu d'un 400 lisible. | Ajouter `@Size(max=100)` et `@Size(max=150)`, et `@Size(max=255)` sur l'e-mail. |
| I7 | **RGPD** : le front envoie `dateOfBirth`, `parentalConsent` et `parentEmail`, mais le backend les ignore sans rien dire (ces champs n'existent ni dans le DTO ni en base). | `register_screen.dart:133-140` ; `auth_models.dart:70-79` ; `UserCreateRequest.java` | Il n'existe aucune preuve du consentement parental pour les mineurs, alors que le jeune croit l'avoir donné. | Une migration `V9` avec ces colonnes, les champs ajoutés au DTO et une validation côté serveur (par exemple : consentement obligatoire si l'âge est inférieur à 13 ans). La règle exacte est à décider avec l'ASBL. |
| I8 | La déconnexion forcée ne fonctionne pas : `apiServiceNavigatorKey` n'est jamais donné au `GoRouter`, et `authProvider` n'est pas remis à « non connecté ». | `api_service_provider.dart:10` ; `router_provider.dart:24-31` ; `services/refresh_interceptor.dart:175-183` | Les jetons sont effacés mais l'interface croit toujours l'utilisateur connecté. | Passer `navigatorKey: apiServiceNavigatorKey` au `GoRouter`, et mieux encore, appeler `authProvider.notifier.logout()` : la redirection du routeur fera le reste. |
| I9 | `register_screen` utilise encore `Navigator.pushReplacementNamed` (bug déjà connu). | `register_screen.dart:142,146-148` | Avec `MaterialApp.router`, il n'y a pas de `onGenerateRoute` : une exception survient juste après une inscription réussie. | `context.goNamed(...)` et `context.pushNamed(...)`, sur une nouvelle branche. |
| I10 | `flutter analyze` signalera des erreurs : des méthodes sont écrites hors de la classe, et deux classes portent le même nom (`AuthInterceptor`, `RefreshInterceptor`) dans `shared/providers/` et `shared/services/`. | `shared/providers/auth_interceptor.dart:17-23` ; `shared/providers/refresh_interceptor.dart` | Ce sont des fichiers morts, mais ils font échouer la vérification exigée par CLAUDE.md. | Supprimer les deux fichiers de `shared/providers/`. |
| I11 | Le contrat de l'API se contredit dans le front : la même ressource est appelée par deux routes, ou avec deux formats différents (voir le tableau API plus bas). | `dashboard_repository.dart:86-150` comparé à `activity_repository.dart`, `registration_repository.dart:11`, `project_repository.dart:19`, `notification_repository.dart` | Impossible d'écrire le backend sans trancher : `GET /activities` est attendu à la fois paginé et sous forme de liste. | Rédiger `docs/api_specs.md` (vide actuellement) avant de coder les routes. |
| I12 | 🟡 **En partie (PR #74 : 13 tests unitaires backend ; tests Flutter toujours vides)** — Tests : le seul test backend a besoin de PostgreSQL. Les 5 fichiers de test Flutter font 0 octet, et `widget_test.dart` clique sur une icône `+` qui n'existe pas. | `ApiApplicationTests.java` ; `test/**` ; `test/widget_test.dart:34` | Aucun filet de sécurité, et `flutter test` échoue. | Écrire des tests unitaires de `AuthenticationService` (Mockito) et un `@WebMvcTest` de l'authentification, puis réécrire le test de widget. |
| I13 | Pas de limite sur les tentatives de connexion ou d'inscription. | `AuthenticationController.java` | Les mots de passe des jeunes peuvent être attaqués par force brute. | Limiter le nombre d'essais par IP et par e-mail (par exemple Bucket4j), avant tout déploiement public. |

## Mineur

| # | Problème | Fichier et ligne | Correction proposée |
|---|---|---|---|
| M1 | ✅ **Corrigé (dossier supprimé)** — Classe vide non suivie par Git. | `config/SecurityConfig.java` | La supprimer. |
| M2 | Code mort et doublons backend : `generateToken(Map, UserDetails)` ; `toUserResponse` refait le travail de `UserMapper.toResponse` ; `@EntityScan` est redondant ; 5 fichiers Java vides. | `JwtService.java:52` ; `AuthenticationService.java:98-114` ; `BxJeunesImpactApplication.java:8` | Supprimer, et utiliser `userMapper`. |
| M3 | 🟡 **En partie (PR #74)** — Reste : `refresh_tokens` n'a pas de `UNIQUE(user_id)` dans V7 alors que l'entité a `@OneToOne`. ~~`token VARCHAR(255)` est trop court pour un e-mail long, et le jeton est stocké en clair~~ : réglé, le jeton est opaque (43 caractères) et seul son hash SHA-256 (64 caractères) est stocké. | `V7:3-5` ; `RefreshToken.java:16-24` | Décider « 1 appareil » ou « plusieurs appareils » (`@ManyToOne`), puis `V9`. ~~Stocker un hash.~~ (fait) |
| M4 | `expiry_date TIMESTAMP` alors que l'entité utilise `Instant` (`timestamptz`). Les colonnes `active` et `status` acceptent NULL en base mais pas dans l'entité. | `V7:4` ; `V2:6,17` ; `V4:16` | À aligner dans `V9`, sinon le mode `validate` signalera l'écart. |
| M5 | Logs trop bavards : `show-sql=true` et Flyway en `DEBUG`. Dans le front, `LogInterceptor` affiche en debug les mots de passe et les jetons. | `application.properties:10,18` ; `api_service.dart:31-37` | Les désactiver hors du profil `dev`, et `requestBody: false` sur les routes d'authentification. |
| M6 | CORS : `allowCredentials(true)` ne sert à rien (pas de cookies), et le port `59935` est arbitraire. | `SecurityConfig.java:82` ; `application.properties:38` | Mettre `false` et documenter le port de Flutter web (`--web-port`). |
| M7 | E-mail non normalisé (`A@x.com` et `a@x.com` donnent deux comptes) ; course possible entre `existsByEmail` et `save`. | `AuthenticationService.java:37-43` | Passer l'e-mail en minuscules, et transformer l'erreur de doublon en 409. |
| M8 | Dépendances backend : `jjwt 0.11.5` (API dépréciée), `mapstruct 1.5.5`, routes Swagger autorisées sans `springdoc`, `package-lock.json` inutile, dossier `.github/modernize` laissé là. | `pom.xml:64,70-83` ; `SecurityConfig.java:49-58` | Monter jjwt en 0.12, mapstruct en 1.6, ajouter springdoc ou retirer ces routes, supprimer les restes. |
| M9 | Dépendances front non utilisées : `riverpod_annotation` et `riverpod_generator` (aucun `@riverpod`), `image_picker`, `cached_network_image`, `url_launcher`, `equatable`, `skeletonizer`. `google_fonts` fait doublon avec les polices Poppins locales. Plusieurs paquets ont une version majeure de retard (go_router 13, riverpod 2, freezed 2, flutter_lints 4). | `pubspec.yaml` | Nettoyer d'abord, puis mettre à jour une dépendance à la fois. |
| M10 | Fichiers Dart en double : `profile_repository` (dans `application/` et dans `data/`), `participation_request(_model)`, `skeleton_loader` (2 emplacements). | `lib/features/profile/...`, `projects/data/...`, `shared/widgets/...` | Garder une seule version. |
| M11 | `AppConfig.baseUrl` est mort (`api.example.com`) ; `_toApiError` jette `fieldErrors` et `code` renvoyés par le backend. | `app_config.dart:40-43` ; `api_service.dart:119-124` | Supprimer `baseUrl`, et faire `ApiError.fromJson(body..['status']=code)`. |
| M12 | Au démarrage sans réseau, `autoInit` efface les jetons et déconnecte l'utilisateur. | `auth_provider.dart:125-139` | Ne pas tout effacer si l'erreur est réseau (`status == 0`). |
| M13 | Android : la permission `INTERNET` manque dans le manifeste `main` (l'APK release n'aura pas de réseau), et le trafic `http` en clair vers `10.0.2.2` risque d'être bloqué (à confirmer). | `android/app/src/main/AndroidManifest.xml` | Ajouter la permission, et une configuration réseau qui autorise le clair seulement en debug. |
| M14 | Documentation : `run-local.sh` et le README Flutter indiquent le port 8080 au lieu de 8081 ; le README racine (l. 49) dit « Flyway crée les tables » (c'est faux aujourd'hui) ; `docs/api_specs.md` et `figma_links.md` sont vides ; CLAUDE.md mentionne « Riverpod avec générateur » et des aides de test qui sont vides. | `run-local.sh` ; `frontend-flutter/README.md:60,263` ; `README.md:49` | Corriger dans une branche `docs/...`. |
| M15 | RGPD : la suppression est seulement « douce », alors que le jeune a droit à l'effacement réel. V8 utilise des noms réalistes. | `User.java:58-60` ; `V8:16-21` | Décider la règle d'effacement avec l'ASBL, et utiliser des noms clairement fictifs. |
| M16 | ✅ **Corrigé (#73, PR #74)** — RGPD : En cas de 409, le journal du serveur enregistre le message SQL complet, qui peut contenir des données personnelles (e-mail). | `GlobalExceptionHandler.java`, `handleDataIntegrityViolationException` (ajouté par la PR #72) | Ne journaliser que le nom de la contrainte violée (par exemple `users_email_key`), sans les valeurs. |

## Routes de l'API : ce que le front appelle et ce que le backend fournit

Le backend ne fournit que `POST /auth/register`, `POST /auth/login` et `GET /auth/me`. Leur format correspond au front : `{user:{id,email,firstName,lastName,roles[],groupId,groupName,active}, accessToken, refreshToken, expiresIn}`.

Dans ce tableau, « page » désigne le format `{content[], totalElements, totalPages, number, size, first, last, empty}`. Ce n'est pas forcément le format qu'envoie Spring Data, donc il vaut mieux créer un DTO `PageResponse` dédié.

| Domaine | Route appelée par le front | Réponse attendue | Champs que le backend n'a pas |
|---|---|---|---|
| Auth | `POST /auth/refresh` `{refreshToken}`, `POST /auth/logout`, `POST /auth/forgot-password` `{email}` | `{accessToken, refreshToken}`, rien, rien | Les 3 routes manquent. |
| Activités | `GET /activities?page&size&category` | page d'`Activity` | `maxParticipants`, `currentParticipants` |
| | `GET /activities?upcoming=true&limit=3` (tableau de bord) | **liste** | conflit avec la ligne au-dessus |
| | `GET/PUT/DELETE /activities/{id}`, `POST /activities` | `Activity` | |
| Inscriptions | `GET /activities/my-registrations` **et** `GET /registrations/me` | liste de `{id, userId, activity:{...}, registrationDate, status}` | deux routes pour la même chose |
| | `POST /activities/{id}/register`, `DELETE /registrations/{id}`, `GET /activities/{id}/attendance`, `PUT /registrations/{id}/attendance` | `Registration` ou liste | |
| Projets | `GET /projects?page&size&status`, `GET /projects/mine` **et** `GET /projects?proposerId=me&active=true` | page, page, **liste** | deux façons de demander « mes projets » |
| | `GET/PUT /projects/{id}`, `POST /projects`, `PUT /projects/{id}/validate` `{newStatus, comment}` | `Project` | `validatedByReferentId`, `validatedByAdminId` |
| Participation | `GET/POST /projects/{id}/participation-requests`, `PUT /participation-requests/{id}` `{status}` | liste ou objet | aucune entité en base |
| Groupes | `GET /groups?page&size`, `GET/PUT /groups/{id}`, `POST /groups` | page ou `Group` | `referentName`, `memberCount` |
| Membres | `GET /users?page&size&search&groupId`, `GET /users/{id}` | page de `{id, firstName, lastName, email, roles[], groupId, groupName, active}` | **à protéger** : référent, admin |
| Profil | `GET/PUT/DELETE /users/me`, `POST /users/me/change-password`, `GET/PUT /users/me/preferences` | `AppUser`, préférences | `dateOfBirth`, `parentalConsent`, `parentEmail` |
| Actualités | `GET /news?pinned=true` (route publique) | liste | `pinned`, `imageUrl`, `authorName` |
| Statistiques | `GET /stats` | `{totalMembers, totalActivities, totalProjects, activeGroups, membersByRole{}, projectsByStatus{}, monthlyActivities[{month,count}]}` | |
| Partenaires | `GET/POST /partners`, `PUT/DELETE /partners/{id}` | liste ou objet | |
| Notifications | `GET /stats/notifications` **et** `POST /notifications` | liste, rien | chemin incohérent, aucune entité |

## Ordre de correction conseillé (petites étapes testables)

1. **Terminer la branche actuelle.** Supprimer `config/SecurityConfig.java`, lancer `./mvnw compile`, tester deux connexions de suite, puis commit et PR. Mettre à jour « État actuel » dans CLAUDE.md.
2. **Réponses d'erreur de l'authentification** (I2, I5). Point d'entrée qui renvoie 401, `catch JwtException` dans le filtre, handlers 404/400/405. Test : `curl` sans jeton doit renvoyer 401.
3. **Durcir les jetons** (C6, I3, I4). Information `type` dans le jeton, vérification de `isEnabled()`, durées lues dans les propriétés. Ajouter ici les premiers tests unitaires de `AuthenticationService` (I12).
4. **Activer Flyway** (C3, C4, C5). Une seule branche, à faire avec ton accord pour V8 :
   - ajouter le starter Flyway ;
   - `NAMED_ENUM` sur les entités ;
   - `ddl-auto=validate` ;
   - V8 réservée au développement ;
   - recréer le conteneur Docker local (c'est toi qui lances la commande).

   Test : démarrage sans erreur, puis inscription et connexion. Les écarts de schéma restants (M3, M4) passent ensuite par `V9`.
5. **`/auth/refresh` et `/auth/logout`** (I1), avec `@Valid` et `@Size` sur les DTO (I6).
6. **Remettre le front en état de compiler** (C1, C2, C7, I10, test de widget). Il faut Flutter installé, ou une GitHub Action qui lance `flutter analyze`. On peut le faire en parallèle des étapes 2 à 5.
7. **Navigation du front** (I8, I9) : `register_screen` avec GoRouter et déconnexion forcée.
8. **Fixer le contrat de l'API** (I11) dans `docs/api_specs.md`, puis coder les routes une par une avec `@PreAuthorize` et des DTO. Commencer par `GET /activities` paginé et un DTO `PageResponse`, puis les projets, les groupes, et `/users` (protégé).
9. **RGPD** (I7, M15) : décider des règles avec l'ASBL, puis migration et DTO.
10. **Nettoyage** : dépendances, doublons, logs, documentation (M5 à M14), et limite des tentatives de connexion (I13) avant tout déploiement public.

Je peux attaquer l'étape 1 quand tu veux, en t'expliquant chaque changement avant de le faire.
