# Validation du livrable 3

- Contrats et intégration : `./gradlew test :backend:bootJar` réussi le 14 décembre 2026.
- Interface : `npm run build` réussi.
- Parcours Playwright complet : réussi localement sur Angular et Spring/H2 fichier.
- Validation Compose/PostgreSQL/Mailpit : exécution GitHub Actions à consigner après vérification.

Les captures de ce dossier proviennent de l’exécution réelle. La base locale de test n’avait pas de serveur SMTP : ces captures affichent donc des notifications en attente, pas un faux envoi réussi.
