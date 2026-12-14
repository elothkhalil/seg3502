# Parcours de la démonstration

[Vidéo](demo.mp4) — capture réelle du navigateur, narration française de synthèse.

## 00:00 — Découvrir les sorties — visiteur

Bienvenue dans la démonstration du système de gestion des randonnées du Club Cairn. Nous commençons sans connexion. Le visiteur découvre les prochaines sorties, leur difficulté, leur disponibilité et les organisateurs. Les cartes affichent de véritables segments du catalogue de la Commission de la capitale nationale. Le rendez-vous est marqué séparément du tracé. Les filtres permettent de rechercher un sentier, une date ou une difficulté. Aucune information personnelle des participants ne figure dans ce catalogue public.

## 00:35 — Créer un compte — invitation et profil

Pour devenir membre, Alex utilise une invitation du club. Le formulaire recueille son courriel, un mot de passe, son identité, sa date de naissance, son adresse et un contact d’urgence. Ces informations servent aux règles d’admissibilité et à la sécurité des sorties. La décharge est obligatoire. Pour un membre mineur, un tuteur nommé doit également accepter. L’invitation est vérifiée par le serveur et ne peut être réutilisée après la création du compte.

## 01:10 — Compte créé — prêt à se connecter

Le serveur a accepté la création du membre. Le formulaire de connexion s’affiche ensuite : la création d’un compte ne donne pas automatiquement des privilèges d’administration. Le mot de passe est conservé sous forme de hachage BCrypt; les données personnelles sont chiffrées dans la base. Un message confirme la réussite de l’opération. Ce nouveau compte participera bientôt à la démonstration de la liste d’attente. Tous les comptes et courriels utilisés ici sont des données de démonstration.

## 01:45 — Organisateur — préparer une sortie

Nous passons au compte organisateur. La connexion ouvre une session sécurisée et fait apparaître les actions adaptées au membre. Une certification est nécessaire pour organiser une sortie, et les règles sont contrôlées dans le backend. L’espace Organiser affiche les sorties de ce responsable. Le bouton de création ouvre un formulaire avec le titre, la description, le sentier, les dates, la durée et la capacité. Le choix d’un sentier actualise la carte associée.

## 02:20 — Bonus — choisir le rendez-vous sur la carte

La sortie de validation possède une seule place afin de rendre visible le fonctionnement de la liste d’attente. Le tracé vert provient de la géométrie officielle du segment sélectionné. Un clic sur la carte déplace le point de rendez-vous et affiche ses coordonnées. Cette position sera enregistrée avec la randonnée, puis publiée aux visiteurs et aux membres. Le domaine refuse les latitudes et longitudes invalides. Le fournisseur cartographique est isolé derrière une interface pour permettre son remplacement.

## 02:55 — Publier — validations métier et persistance

La publication appelle une commande applicative. Le serveur vérifie la certification, l’adhésion, le sentier, les dates et la capacité. La date limite doit précéder le départ et respecter les règles prévues par les contrats. La sortie apparaît maintenant dans les randonnées gérées de l’organisateur. Son état est ouvert et sa capacité est une place. Les données sont enregistrées dans une base réelle. Le système ne dépend plus des dépôts en mémoire utilisés par les contrats du livrable précédent.

## 03:30 — Randonneur — confirmer une inscription

Camille se connecte avec le compte randonneur, choisit la sortie nouvellement publiée et confirme son inscription. La commande vérifie son adhésion, son niveau, l’échéance et l’absence de doublon. Puisqu’une place est disponible, le statut devient confirmé. L’espace Mes inscriptions présente la date de départ et la limite de retrait. Une notification est enregistrée pour livraison par courriel. La dernière place occupée rend désormais la randonnée complète pour les autres membres.

## 04:05 — Liste d’attente — ordre explicite

Alex se connecte avec son nouveau compte. Le filtre Inclure les complètes rend visible la sortie qui vient de se remplir. Le détail permet de rejoindre la liste d’attente plutôt que de promettre une place inexistante. Le message indique la position numéro un. Cette position repose sur l’ordre des demandes enregistré dans le domaine. Une transaction protège l’inscription et le registre d’idempotence afin que deux commandes concurrentes ne puissent pas attribuer la même dernière place.

## 04:40 — Se désinscrire — promotion automatique

Camille annule maintenant sa propre inscription avant la date limite. La place libérée est attribuée automatiquement au premier membre admissible de la liste d’attente. Lorsque nous consultons les inscriptions d’Alex, son statut est devenu confirmé. Aucune intervention manuelle de l’organisateur n’a été nécessaire. Les notifications de retrait et de promotion sont préparées dans la même opération métier. Ce parcours vérifie le changement d’état complet, depuis une réservation confirmée jusqu’à la promotion d’un autre membre.

## 05:15 — Profil personnel — mise à jour contrôlée

Camille ouvre son profil et modifie son numéro de téléphone. Le formulaire présente les informations personnelles déjà enregistrées et un message confirme la sauvegarde. Le serveur utilise une version du profil pour éviter d’écraser silencieusement une modification concurrente. Le membre ne peut modifier que son propre profil par ce parcours. Les informations personnelles ne sont pas renvoyées dans le catalogue public. Les contacts d’urgence restent disponibles dans les données protégées du membre.

## 05:50 — Administration — gérer l’adhésion

Nous utilisons maintenant le compte administrateur. L’écran des membres permet de gérer l’adhésion d’Alex. Nous la suspendons puis la réactivons. Un changement de statut exige une autorisation administrative et une version cohérente du membre. La suspension ne se limite pas à un badge d’interface : les futures commandes d’inscription vérifient l’état d’adhésion dans le domaine. La réactivation rétablit l’admissibilité, sous réserve des autres règles comme le niveau et la date limite.

## 06:25 — Administration — enregistrer une certification

L’administrateur attribue ensuite une certification à Alex. Le formulaire conserve un numéro de certificat, une date de délivrance, une date d’expiration et une difficulté maximale autorisée. Ces informations habilitent le membre à organiser des sorties compatibles avec sa qualification. Le tableau affiche le numéro enregistré. La commande métier vérifie les dates et l’autorisation administrative. Un randonneur ordinaire ne peut pas s’attribuer lui-même ces privilèges en envoyant directement une requête à l’API.

## 07:00 — Rapport — utilisation des sentiers

Le rapport d’utilisation se filtre par sentier et par période. Il affiche le nombre de randonnées, les réservations confirmées et les annulations. Les deux dates de la période sont incluses. Les réservations correspondent aux inscriptions enregistrées, sans prétendre mesurer la présence physique sur le terrain. Les événements annulés restent comptés dans le total des événements, mais leurs réservations ne gonflent pas l’utilisation confirmée. La projection est calculée à partir des états des randonnées et des instantanés historiques conservés dans la base.

## 07:35 — Rappels — météo réellement injoignable

Le panneau administrateur permet de déclencher les traitements et d’avancer l’horloge de démonstration. Nous activons la panne météo : l’adaptateur tente réellement une adresse HTTP injoignable, sur le port neuf de la boucle locale. Après deux avances de vingt-quatre heures, les rappels deviennent exigibles. Le traitement continue malgré l’échec réseau. Le panneau indique explicitement que le rappel ne contient pas d’avertissement météo. Les notifications sont livrées au serveur SMTP de démonstration; elles ne disparaissent pas en cas d’indisponibilité du fournisseur météo.

## 08:10 — Échéance — fermeture automatique

Une nouvelle avance de douze heures atteint la date limite de la sortie de validation. Le même service que le planificateur est déclenché manuellement pour éviter d’attendre une vraie échéance. Dans l’espace organisateur, la sortie est maintenant fermée. Les inscriptions ne sont plus acceptées après cette limite. En fonctionnement normal, le planificateur appelle ces commandes toutes les trente secondes. L’horloge de démonstration ne modifie pas l’horloge de l’ordinateur et reste accessible uniquement à l’administrateur.

## 08:45 — Annulation — prévenir les participants

L’organisateur annule la sortie avant son départ et saisit un motif explicite. Le serveur enregistre l’annulation, met à jour les inscriptions et prépare les notifications destinées aux participants. Le statut de la sortie devient annulé dans l’espace de gestion et dans le carnet du membre inscrit. Cette opération illustre la cohérence entre l’événement, ses inscriptions et les courriels. Les notifications en attente sont persistées et pourront être reprises si le serveur SMTP devient temporairement indisponible.

## 09:20 — Déconnexion — fin du parcours

Pour terminer, Camille se déconnecte. La session est invalidée côté serveur et l’interface revient au catalogue public. Les opérations privées nécessiteront une nouvelle authentification. Cette démonstration a parcouru les comptes, le profil, l’adhésion, la certification, le catalogue, la création, les inscriptions, la liste d’attente, les traitements, les rappels, l’annulation et le rapport. Le dépôt contient également les contrats exécutables, les tests d’intégration, les tests navigateur, le rapport et la configuration de démarrage Docker Compose.
