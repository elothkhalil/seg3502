# Réplication de données CCN

`ccn-trails.geojson` contient huit segments réels du jeu **NCC Paths and Trails**, couche 1, téléchargés le 14 décembre 2026.

Source : https://services2.arcgis.com/WLyMuW006nKOfa5Z/arcgis/rest/services/NCC_Paths_and_Trails/FeatureServer/1

Filtre : `HIKING='Y' AND OWNER=3 AND SEASON LIKE 'Year-Round%' AND DIFFICULTY='Easy / Facile' AND TRAIL_NAME IS NOT NULL`, `resultRecordCount=8`, `outSR=4326`, `outFields=*`, `f=geojson`.

Les identifiants OBJECTID sont conservés dans les identifiants applicatifs `CCN-<OBJECTID>`. Chaque entrée est explicitement affichée comme un **segment**, pas comme l’intégralité d’un sentier composé de plusieurs segments. Les propriétés d’origine et la géométrie sont conservées dans ce fichier; l’adaptateur extrait les valeurs nécessaires au domaine. La source CCN reste l’autorité. Les noms, permissions et difficultés ne sont pas inventés par le club.
