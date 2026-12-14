# Validation du livrable 3

**Date :** 14 décembre 2026.<br>
**Exécution complète réussie :** [GitHub Actions n° 49357816027](https://github.com/elothkhalil/seg3502/actions/runs/49357816027).<br>
**Version de code exécutée :** [a9ccd1f](https://github.com/elothkhalil/seg3502/commit/a9ccd1f).

| Vérification | Résultat mesuré |
|---|---|
| Contrats Cucumber | 122 scénarios réussis, 0 échec |
| Tests JUnit du domaine | 4 réussis |
| Tests HTTP/Spring/JDBC et adaptateur météo | 7 réussis, dont suppression persistée d’un rappel obsolète |
| Total backend | **133 vérifications réussies** |
| Compilation et démarrage Compose | Images backend/frontend construites, PostgreSQL et Mailpit démarrés, API accessible via Nginx |
| Parcours Playwright sous Compose | 1 parcours complet réussi en 12,5 secondes : acteurs, inscription, attente, promotion, carte, administration, rapport, traitements et annulation |
| Courriels effectivement reçus par SMTP | **6**, dont **1 rappel sans avertissement météo**, contrôlés par l’API Mailpit |
| Météo injoignable | URL réelle `http://127.0.0.1:9/unavailable`; le parcours vérifie le statut de panne et l’absence de `Warning:` dans le rappel |
| Persistance après redémarrage backend | Application accessible à nouveau; **4 randonnées** conservées dans PostgreSQL |
| Recherche de courriel en clair dans les charges SQL | **0** charge contenant `@cairn.test` |
| Affichage mobile local | Largeur 390 px, contenu 390 px, formulaire de connexion accessible |
| Diagrammes | 7 sources Mermaid analysées et rendues, exports SVG inspectés |
| Vidéo | Montage narré de 9 min 55 s, captures et actions de l’application réelle |

Les captures du rapport ont été récupérées dans les artefacts de cette exécution Compose. La capture de liste d’attente provient du parcours de préparation de la vidéo. Le test de courriels vérifie une réception dans le serveur SMTP de démonstration, pas une délivrabilité Internet. Les essais ne constituent ni un audit de sécurité exhaustif ni un essai de charge.

Les journaux, résultats XML, rapport HTML et captures sont téléchargeables dans l’artefact `systeme-complet` de cette exécution (rétention 90 jours). Les tests peuvent être relancés manuellement depuis Actions. La machine de développement ne disposait pas de Docker; la vérification Compose a donc été réalisée sur le runner Ubuntu 24.04.

La vidéo utilise une base locale distincte et un exécutable immuable, puis un montage avec narration et pauses sur des écrans capturés. Les contrôles applicatifs et la persistance de la version publiée sont établis séparément par le workflow ci-dessus.
