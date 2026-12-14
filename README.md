# CAR-HMS — application du Club Cairn

SEG 3502 · Automne 2026 · Livrable 3

Application Angular/TypeScript et Kotlin/Spring Boot : comptes, randonnées, inscriptions, liste d’attente, administration, rapports, notifications et carte interactive.

## Démarrage complet

Installer Docker avec Compose v2, puis, depuis la racine :

```sh
docker compose up --build
```

`docker compose up` reconstruit également les images absentes. La première construction télécharge les dépendances; attendre le démarrage du backend.

- Application : http://localhost:8080
- Boîte de courriels de démonstration Mailpit : http://localhost:8025
- Arrêt : `docker compose down` (données conservées).

PostgreSQL et SMTP ne sont pas exposés sur l’hôte. Deux volumes distincts conservent la base et la clé de chiffrement. Conserver les deux ensemble lors d’une sauvegarde; perdre la clé rend la base illisible. Ne pas supprimer les volumes pour un simple redémarrage.

## Comptes et invitations

Mot de passe de tous les comptes de démonstration : **`CairnDemo2026!`**.

| Fonction | Courriel |
|---|---|
| Administrateur | admin@cairn.test |
| Organisateur certifié | organisateur@cairn.test |
| Randonneur | randonneur@cairn.test |

Codes utilisables une seule fois : `CAIRN-2026-A`, `CAIRN-2026-B`, `CAIRN-2026-MINEUR`. Le code ne définit pas l’âge : le formulaire exige une décharge et un tuteur pour un mineur. Les dates des sorties initiales sont calculées lors de la création de la base (+2, +3 et +4 jours). Les données ne sont pas réinitialisées au redémarrage.

## Déclencher les traitements sans attendre

1. S’inscrire à une sortie avec un randonneur.
2. Se connecter comme administrateur → **Administration → Traitements et démonstration**.
3. **Exécuter les traitements** déclenche fermeture, fin des événements, préparation des rappels puis livraison SMTP. Le planificateur exécute aussi ces commandes toutes les 30 secondes.
4. Pour tester un rappel proche du départ, avancer l’horloge métier par pas de 12 ou 24 heures. Le panneau affiche l’heure utilisée; l’horloge système ne change pas.
5. **Simuler une panne météo** remplace réellement l’URL Open-Meteo par `http://127.0.0.1:9/unavailable`. Un rappel reste envoyé, sans avertissement météo. Vérifier le panneau et Mailpit. Rétablir ensuite le service.

Les commandes de démonstration exigent le rôle administrateur. `DEMO_MODE=false` interdit l’avance et la substitution météo. Le décalage de démonstration est en mémoire et revient à zéro au redémarrage. Les rappels déjà enregistrés ne sont pas recréés. Utiliser une base de démonstration fraîche pour rejouer intégralement le scénario automatisé.

## Développement et vérification

Prérequis : JDK 17, Node.js 24 et npm. Le wrapper télécharge Gradle avec vérification SHA-256.

```sh
./gradlew test --no-daemon --console=plain
./gradlew :backend:bootRun
```

Sans configuration PostgreSQL, le backend utilise une vraie base H2 fichier dans `.local/`, une clé locale et SMTP sur localhost:1025. L’absence de serveur SMTP conserve les notifications en attente; elle ne simule pas un envoi réussi.

Dans un deuxième terminal :

```sh
cd frontend
npm ci
npm start
```

Interface : http://127.0.0.1:4200; API via proxy vers le port 8090. Pour une compilation de production : `npm run build`.

Test navigateur sur un environnement Docker **neuf et jetable** :

```sh
cd frontend
npm ci
npx playwright install chromium
APP_URL=http://127.0.0.1:8080 npm run test:e2e
```

Ce test consomme une invitation, crée un compte et une sortie, modifie un profil et avance l’horloge. Il couvre les douze cas d’utilisation ainsi que la carte, la promotion de la liste d’attente et la panne météo. Les contrats métier restent indépendants des services externes. Rapports : `backend/build/reports/tests/test/`, `backend/build/reports/cucumber/` et `frontend/playwright-report/`.

Le workflow manuel **Système complet CAR-HMS** construit et exécute Compose sur Ubuntu, lance les tests, redémarre le backend et vérifie la persistance ainsi que l’absence de courriels en clair dans les charges de la base. Ses artefacts conservent les journaux et captures pendant 90 jours.

## Documents et démonstration

- [Rapport du livrable 3](docs/livrable-3.md)
- [Démonstration vidéo](docs/livrable3/demo.mp4)
- [Données CCN et provenance](backend/src/main/resources/data/README.md)
- [Livrable 2](docs/livrable-2.md)
- [Livrable 1](rapport/Livrable1_CAR-HMS.pdf)

## Architecture et limites de déploiement

Le domaine ne dépend ni de Spring, ni de JDBC, ni d’Angular. Les contrôleurs adaptent HTTP vers les commandes et lectures applicatives. Les adaptateurs réalisent les dépôts JDBC, le chiffrement, les sessions, BCrypt, SMTP, Open-Meteo et l’import CCN. Le fournisseur Leaflet est isolé derrière `MapAdapter`.

La configuration Compose est une démonstration locale : comptes de test connus, courriels capturés et HTTP lié à la boucle locale. Pour un hébergement public : secrets distincts, TLS et `COOKIE_SECURE=true`, SMTP authentifié, retrait des données initiales (`SEED_DEMO=false`), `DEMO_MODE=false` et sauvegardes chiffrées. Les sessions résident en mémoire du backend; le verrou de base sérialise les commandes, adapté à un petit club mais limite le débit. Les détails et compromis figurent dans le rapport.
