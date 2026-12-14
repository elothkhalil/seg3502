# CAR-HMS — Livrable 3

**Application complète de gestion des randonnées du Club Cairn**<br>
**Cours :** SEG 3502 — Automne 2026<br>
**Professeur :** Kalenji Kalala<br>
**Date :** 14 décembre 2026<br>
**Équipe :** Mohamed Khalil EL OTHMANI et Mohamed Khalil Mehdaoui<br>
**Dépôt :** https://github.com/elothkhalil/seg3502

| Membre | Numéro étudiant | Identifiant GitHub | Contribution déclarée |
|---|---|---|---|
| Mohamed Khalil EL OTHMANI | 300389979 | elothkhalil | 50 % |
| Mohamed Khalil Mehdaoui | 300371110 | Non communiqué | 50 % |

## 1. Résumé

Ce document présente à l’équipe du club et au correcteur l’application complète du livrable 3, son architecture, ses choix de sécurité et son déploiement. Il décrit les évolutions depuis le livrable 2, l’interface et ses parcours, les preuves de validation et la démonstration, dont le bonus cartographique.

## 2. Contributions

Répartition déclarée : **50 % / 50 %**. La répartition des responsabilités de validation est la suivante; aucune durée de travail n’est inventée.

| Membre | Responsabilités de prise en charge et de revue |
|---|---|
| Mohamed Khalil EL OTHMANI | Parcours Angular, carte et rendez-vous, vérification des parcours d’inscription et de la présentation; gestion du dépôt et du lancement. |
| Mohamed Khalil Mehdaoui | Adaptateurs backend et persistance, authentification et traitements; revue des contrats, du déploiement et de la documentation. |
| Les deux membres | Relecture croisée, validation de la démonstration et préparation de la remise. |

Cette répartition organise la responsabilité du livrable; elle ne présente pas les fichiers générés comme une preuve d’activité individuelle. L’assistance de génération utilisée est décrite en section 10.

## 3. Hypothèses et évolutions depuis le livrable 2

| Décision | Mise en œuvre et justification |
|---|---|
| Catalogue CCN répliqué | Huit segments réels autorisés à la randonnée, toutes saisons, difficulté « Easy / Facile », extraits de la couche officielle. Le fichier GeoJSON et sa provenance sont versionnés. Un segment n’est pas présenté comme un itinéraire complet. La réplication autorisée par l’énoncé permet de démarrer sans dépendre d’ArcGIS. |
| Géométrie et rendez-vous | `GeoPoint` valide latitude et longitude; `Trail.geometry` conserve plusieurs lignes; `HikeDetails.meetingPoint` est facultatif. Les DTO exposent le tracé et les coordonnées sans divulguer les profils des membres. Une absence de point explicite utilise le départ du segment. |
| Ports de lecture | `MemberRepository.all()` et `TrailRepository.all()` étendent les ports avec une valeur par défaut compatible; les adaptateurs JDBC les réalisent pour les écrans d’administration et de sélection. |
| Persistance d’une suppression | `NotificationsFacade.suppressed()` sauvegarde explicitement le statut d’un rappel obsolète : les dépôts JDBC renvoient des objets détachés, contrairement aux ébauches mémoire. Un test relit la notification depuis le dépôt pour vérifier la correction. |
| Compatibilité des contrats | Les nouveaux paramètres ont des valeurs par défaut. Les contrats existants restent exécutables; trois scénarios vérifient la sauvegarde d’un point et le refus de coordonnées hors limites. |
| Lectures de l’interface | `ReadApplication` fournit profil courant, inscriptions, sorties gérées, membres, catalogue et notifications. `SystemApplication` contrôle les traitements et le mode démonstration. Les contrôleurs n’injectent aucun dépôt. |
| Comptes et habilitations | Un compte possède un rôle administrateur ou randonneur. L’habilitation organisateur dépend de la certification du membre, vérifiée lors de la commande métier; masquer un bouton ne remplace pas ce contrôle. |
| Temps métier | Dates stockées comme instants; présentation en America/Toronto. L’horloge injectée permet une démonstration sans attendre plusieurs jours. Le décalage est temporaire et réservé à l’administrateur. |
| Notifications | Les notifications persistées font office de file de sortie. Échec SMTP : maintien en attente et nouvelle tentative. Après un échec, une temporisation de 30 secondes évite une série d’attentes réseau. |
| Cohérence des écritures | Une transaction JDBC prend un verrou de ligne partagé par toutes les commandes; les versions des membres et identifiants de requête sont conservés. Cette solution privilégie la cohérence pour un petit club. |

La carte utilise la géométrie CCN telle que fournie. Le point de rendez-vous doit être géographiquement valide; l’application ne garantit ni accessibilité routière ni distance maximale au sentier. Les coordonnées sont un choix explicite de l’organisateur. Le formulaire rappelle ce choix visuellement.

## 4. Architecture et mécanismes de qualité

```mermaid
flowchart TB
  U[Interface Angular] --> H[Adaptateur HTTP et sécurité Spring]
  H --> A[Commandes CairnApplication et lectures applicatives]
  A --> D[Façades et agrégats du domaine]
  A --> P[Ports : transactions, météo, courriel, hachage]
  J[Adaptateurs JDBC et fabriques] -. implémentent .-> D
  X[SMTP, Open-Meteo, BCrypt, horloge] -. implémentent .-> P
  J --> DB[(PostgreSQL)]
```

Les paquets `domain` restent indépendants du transport et de la persistance. Le paquet `application` orchestre les règles, transactions et ports. `infrastructure` réalise les services. Le contrôleur HTTP ne réalise pas d’opération métier directe. Les dépôts et fabriques mémoire du livrable 2 restent dans les sources de test.

| Qualité | Mécanisme concret | Effet et limite |
|---|---|---|
| Confidentialité | BCrypt coût 12; données JSON chiffrées AES-256-GCM avec IV aléatoire par écriture; clés de recherche sensibles dérivées par HMAC-SHA256. | La base ne contient pas les courriels et profils en clair. Les types de records, identifiants UUID et volumes d’activité restent visibles. |
| Gestion de clé | Fichier aléatoire de 32 octets, permissions 0600, volume distinct de la base, conteneur backend non privilégié. | Protège une copie isolée de la base. Ne protège pas d’un administrateur ayant accès simultanément à l’application et à sa clé. |
| Authentification | Spring Security, session serveur de 30 minutes, cookie HttpOnly/SameSite Strict, invalidation à la déconnexion. | Démonstration HTTP locale; TLS et cookie Secure nécessaires sur un hébergement public. |
| Autorisation | Identité dérivée de la session, contrôles administrateur et propriétaire dans les services applicatifs et métier. | Un identifiant fourni par le client ne donne pas de privilège. |
| Requêtes malveillantes | CSRF pour les mutations et la connexion; SQL paramétré; interpolation Angular; erreurs métier structurées. | Les tests vérifient notamment 401/403, mauvais rôle et requête sans jeton. |
| Cohérence | Transaction, verrou JDBC global, idempotence persistée, contrôle de version de profil. | Empêche surbooking et doubles commandes dans cette architecture; limite le parallélisme. |
| Disponibilité externe | Délais HTTP courts, copie CCN locale, météo facultative, notifications en attente si SMTP échoue. | Pas de faux succès d’envoi. Open-Meteo indisponible produit un rappel sans avertissement. |
| Évolutivité | Ports météo/courriel/cartographie, contrôleurs minces, contrats automatisés. | Changer de fournisseur affecte son adaptateur plutôt que les règles du club. |
| Expérience utilisateur | États explicites, retour de succès/erreur, filtres, carte avec attribution, formulaires étiquetés et mise en page adaptative. | Les couches cartographiques restent soumises à la connexion et aux conditions du fournisseur. |

L’inscription initiale sur invitation reste accessible au visiteur conformément au glossaire des exigences. L’obtention du jeton CSRF et l’état de santé sont des points techniques publics; ils n’exposent aucune fonctionnalité privée ni données de randonneur.

Le transport des courriels de démonstration utilise Mailpit, véritable serveur SMTP local. Les adresses `@cairn.test` ne correspondent pas à des membres réels. En exploitation, configurer un relais SMTP authentifié et chiffré plutôt que Mailpit.

## 5. Concurrence et déploiement

Le navigateur exécute une SPA; les appels HTTP sont asynchrones. Spring traite les requêtes concurrentes, mais les transactions de mutation prennent le verrou `app_lock`. Une inscription et une désinscription concurrentes ne peuvent donc pas modifier simultanément le même état confirmé. Le même mécanisme protège le registre d’idempotence et les traitements planifiés. La granularité globale est volontaire : la taille prévue du club rend le compromis acceptable. Une version à fort trafic devra verrouiller par randonnée et déplacer les envois réseau hors de la transaction.

Le planificateur exécute toutes les 30 secondes la fermeture des inscriptions, la clôture des événements passés, les rappels et la livraison en attente. Le déclenchement manuel appelle exactement le même service. Les notifications gardent leur statut dans la base. Une panne après acceptation SMTP mais avant validation de la transaction peut provoquer un nouvel envoi : il s’agit d’une livraison **au moins une fois**, pas d’une promesse d’exactement une fois.

```mermaid
flowchart LR
  B[Navigateur] -->|HTTP localhost:8080| F[frontend : Nginx / Angular]
  F -->|/api HTTP :8090| A[backend : Spring Boot / JRE 17]
  A -->|JDBC réseau Compose| P[db : PostgreSQL 17]
  A -->|SMTP :1025| M[mail : Mailpit]
  A -->|HTTPS| W[Open-Meteo]
  B -->|HTTPS tuiles| O[OpenStreetMap]
  P --- V[(volume database)]
  A --- K[(volume keys)]
  C[GeoJSON CCN embarqué] --> A
  R[Navigateur du correcteur] -->|localhost:8025| M
```

Quatre services Compose sont construits ou téléchargés par une commande. Nginx sert Angular et relaie l’API sur la même origine, ce qui évite une configuration CORS permissive. PostgreSQL n’est accessible que dans le réseau Compose. Les ports publics sont liés à 127.0.0.1. Le backend attend la disponibilité de PostgreSQL. Un redémarrage garde la base et la clé, mais invalide les sessions en mémoire et le décalage de l’horloge de démonstration.

Les [diagrammes exportés en SVG et leurs sources Mermaid](livrable3/diagrammes/) sont également fournis pour consultation indépendante.

## 6. Interface, maquette et storyboards

La maquette décrit la structure commune : identité et navigation en haut, contexte de la tâche, filtres ou formulaire, carte et actions clairement nommées. Les captures suivantes proviennent de l’application exécutée, et non d’un écran fictif.

![Maquette fonctionnelle](livrable3/maquette.svg)

### Connexion

```mermaid
flowchart LR
 V[Visiteur : sorties publiques] --> C[Bouton Connexion]
 C --> F[Courriel et mot de passe]
 F --> S{Session acceptée ?}
 S -->|Oui| M[Accueil connecté et actions selon le rôle]
 S -->|Non| E[Message explicite, formulaire conservé]
```

Le mot de passe n’est jamais affiché. Le jeton CSRF est obtenu avant la mutation; une session active permet de charger `/api/me`.

### Déconnexion

```mermaid
flowchart LR
 M[Membre connecté] --> D[Déconnexion]
 D --> I[Session invalidée côté serveur]
 I --> P[Accueil public et bouton Connexion]
 P --> R[Les prochaines lectures privées sont refusées]
```

### Création d’une randonnée

```mermaid
flowchart LR
 O[Organisateur certifié] --> G[Organiser puis Créer]
 G --> T[Titre, sentier, dates, durée et capacité]
 T --> C[Tracé CCN et choix du rendez-vous sur la carte]
 C --> V[Publication et validation métier]
 V -->|Valide| L[Sortie gérée et disponible aux membres]
 V -->|Refus| E[Erreur expliquée, saisie conservée]
```

![Création et sélection sur la carte](livrable3/creation-carte.png)

### Inscription à une randonnée

```mermaid
flowchart LR
 A[Accueil et filtres] --> D[Détail, tracé et rendez-vous]
 D --> C{Membre connecté ?}
 C -->|Non| L[Connexion puis choix de sortie]
 C -->|Oui| S[Confirmer ou rejoindre la liste d’attente]
 S --> V[Contrôle adhésion, niveau, date et doublon]
 V --> B[Mes inscriptions : confirmée ou position en attente]
 B --> R[Désinscription avant échéance]
 R --> P[Promotion automatique du premier admissible]
```

![Accueil et catalogue](livrable3/accueil.png)
![Inscription confirmée](livrable3/inscription.png)
![Liste d’attente et position](livrable3/liste-attente.png)

## 7. Fonctionnalité bonus : Carte de randonnée

Le fournisseur est isolé dans `frontend/src/map-adapter.ts` derrière l’interface `MapAdapter`; seul l’adaptateur importe Leaflet. Le composant reçoit les lignes et le point; il émet un choix géographique. Le service web ne dépend d’aucune classe Leaflet.

- Affichage des tracés LineString/MultiLineString issus de la CCN et attribution OpenStreetMap.
- Clic sur la carte du formulaire pour choisir un rendez-vous.
- Persistance de `GeoPoint` dans la randonnée et publication sur la carte visible aux visiteurs.
- Transmission de la localisation au service météo et aux notifications.
- Contrat `create-hike.feature` étendu : point valide sauvegardé, latitude invalide refusée, longitude invalide refusée, sans mutation partielle.

```mermaid
classDiagram
  class GeoPoint {
    +Double latitude
    +Double longitude
  }
  class Trail {
    +geometry : lignes de points
  }
  class HikeDetails {
    +meetingPoint : GeoPoint?
  }
  class Hike
  Hike *-- HikeDetails
  HikeDetails o-- "0..1" GeoPoint : rendez-vous
  Trail o-- "0..*" GeoPoint : lignes du tracé
```

L’application adapte `MeetingPointQuery` vers `GeoPoint` à la création. `HikeSummary.meetingCoordinates` et `HikeSummary.geometry` alimentent la consultation; les rappels utilisent la localisation propre à l’événement lorsqu’elle existe. Ces ajouts conservent les règles de capacité, de certification et d’échéance.

Les tuiles sont fournies par OpenStreetMap, le tracé par la CCN. L’échec du chargement de tuiles n’empêche pas l’affichage des vecteurs déjà reçus ni les autres fonctions du club.

## 8. Traçabilité des cas d’utilisation et validation

| Fonction demandée | Écran / réalisation | Vérification |
|---|---|---|
| Connexion et déconnexion | Session Spring Security; barre de navigation | Test HTTP session/CSRF et parcours navigateur |
| Devenir membre | Invitation, profil, décharge, tuteur si mineur | Contrats et création de compte navigateur |
| Mettre à jour le profil | Profil personnel et contrôle de version | Contrats et mise à jour navigateur |
| Modifier l’adhésion | Administration → membre | Contrats et suspension/réactivation navigateur |
| Enregistrer la certification | Administration → certification | Contrats et attribution navigateur |
| Consulter les sorties | Accueil public et filtres | Contrats, API publique et tracé navigateur |
| Créer une sortie | Organiser → Créer | Contrats, HTTP/JDBC et choix cartographique navigateur |
| S’inscrire | Détail de la sortie | Contrats, HTTP/JDBC et confirmation/liste d’attente navigateur |
| Se désinscrire | Mes inscriptions | Contrats et promotion navigateur |
| Fermer les inscriptions | Planificateur et déclenchement administrateur | Contrats et horloge navigateur |
| Annuler une sortie | Organiser → motif | Contrats et statut annulé navigateur |
| Envoyer les rappels | Planificateur → file de notifications → SMTP | Contrats, adaptateur météo et panne réelle navigateur |
| Rapport d’utilisation | Administration → Utilisation des sentiers | Projection contractuelle et consultation navigateur |

Les lignes explicitent les fonctions de l’énoncé, y compris les traitements automatiques; elles ne redéfinissent pas la numérotation des contrats du livrable 2. Le backend exécute 122 scénarios Cucumber et 11 tests JUnit (133 vérifications). Le test Playwright traverse les acteurs et les états plutôt que de tester uniquement l’affichage des boutons.

La validation locale couvre les contrats, l’intégration Spring/JDBC et la compilation Angular. Le workflow `system.yml` exécute le montage Compose sur Ubuntu avec PostgreSQL et Mailpit, le test navigateur puis la persistance après redémarrage. Le statut et les journaux vérifiables sont disponibles dans [GitHub Actions](https://github.com/elothkhalil/seg3502/actions). Les preuves de la dernière exécution sont détaillées dans [validation](livrable3/validation.md).

![Rapport d’utilisation](livrable3/rapport-utilisation.png)
![Météo indisponible et rappel conservé](livrable3/meteo-indisponible.png)

## 9. Démonstration et remise

[Vidéo de démonstration — application exécutée](livrable3/demo.mp4).

La démonstration suit les rôles visiteur, randonneur, organisateur et administrateur; elle montre la carte, les états d’inscription, les traitements et le mode réellement injoignable du service météo. Les comptes, invitations et instructions reproductibles figurent dans le README. La remise Brightspace doit pointer vers le **dernier commit du dépôt**, afin de figer la version évaluée.

## 10. Utilisation d’outils d’IA générative

**Outil :** OpenAI Codex, assistant de développement dans l’application de bureau **26.217.1959 (build 669)**. La version exacte du modèle n’est pas exposée de façon vérifiable dans les fichiers du projet; aucun numéro n’est inventé. Utilisation pour ce livrable 3 : génération et modification de Kotlin, TypeScript, HTML/CSS, configurations Docker/CI, tests, documentation et préparation du scénario de démonstration.

**Tâches confiées :** réaliser l’application à partir des contrats du livrable 2; proposer une interface et un adaptateur cartographique; implémenter les adaptateurs réels; ajouter des tests d’intégration et un parcours de bout en bout; structurer le rapport. Les données géographiques proviennent de la CCN et ne sont pas générées par l’outil.

**Parties concernées :** `backend/src/main/kotlin/ca/cairn/carhms/infrastructure/`, les extensions des DTO, objets-valeurs et services applicatifs, `frontend/`, les tests d’intégration et scénarios additionnels, `compose.yml`, les Dockerfiles, les workflows et le présent rapport. Les contrats du livrable 2 servent de référence de comportement; leur présence ne signifie pas que le nouveau code a été vérifié manuellement ligne par ligne.

**Vérifications :** exécution des contrats existants et des extensions, compilation de production Angular, tests HTTP/JDBC, test Playwright des parcours, examen de captures, contrôle du déploiement et des journaux. Ces vérifications mesurent les comportements couverts; elles ne prouvent pas l’absence de toute erreur. La narration de la vidéo est une voix de synthèse; les images proviennent de l’application en cours d’exécution. Le montage conserve les actions et prolonge certains écrans pendant les explications, sans fabriquer de résultat fonctionnel.

## 11. Références

1. Énoncé du livrable 3, `deliverable-3-fr (1).docx`, document de cours fourni.
2. [Livrable 2 et contrats du projet](livrable-2.md).
3. [Angular — documentation](https://angular.dev/overview).
4. [Spring Boot](https://docs.spring.io/spring-boot/index.html) et [Spring Security](https://docs.spring.io/spring-security/reference/index.html).
5. [CCN : métadonnées NCC Paths and Trails](https://www.arcgis.com/home/item.html?id=c0b7abc0c9a74a0285807ea257ae4e00), [couche officielle](https://services2.arcgis.com/WLyMuW006nKOfa5Z/arcgis/rest/services/NCC_Paths_and_Trails/FeatureServer/1).
6. [Open-Meteo : API météo](https://open-meteo.com/en/docs).
7. [Leaflet](https://leafletjs.com/reference.html) et [attribution OpenStreetMap](https://www.openstreetmap.org/copyright).
8. [Mailpit](https://mailpit.axllent.org/docs/) et [Docker Compose](https://docs.docker.com/compose/).
9. [PostgreSQL : verrous explicites](https://www.postgresql.org/docs/17/explicit-locking.html).
10. [Déclaration d’utilisation des LLM — guide indiqué par l’énoncé](https://llm-guidelines.org/guidelines/declare-usage/).
