# language: fr
@UC10 @createHike
Fonctionnalité: Contrat exécutable de createHike
  Interface: CreateHike; requête: CreateHikeQuery.
  Les fixtures sont explicites et toutes les observations interrogent le domaine réel.

  Scénario: Création valide avec expiration le jour même
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | expires | 2026-11-03 |
      | deadlineOffset | 86400 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | NONE |
      | hikesAdded | 1 |
      | factoryHike | 1 |
      | eventKind | HikeCreated |

  Scénario: Échéance exactement quatorze jours avant le début
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | startOffset | 1296000 |
      | deadlineOffset | 86400 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | hikesAdded | 1 |

  Scénario: Refus anonyme
    Étant donné le contexte métier suivant
      | role | VISITOR |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | UNAUTHENTICATED |
      | unchanged | true |

  Scénario: Refus non chef
    Étant donné le contexte métier suivant
      | role | HIKER |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | ORGANIZER_INELIGIBLE |
      | unchanged | true |

  Scénario: Refus adhésion suspendue
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | chefMembership | SUSPENDED |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | ORGANIZER_INELIGIBLE |
      | unchanged | true |

  Scénario: Refus certification absente
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | noCertificate | true |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | ORGANIZER_INELIGIBLE |
      | unchanged | true |

  Scénario: Refus certificat expire la veille
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | expires | 2026-11-02 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | ORGANIZER_INELIGIBLE |
      | unchanged | true |

  Scénario: Refus délivrance après randonnée
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | issued | 2026-11-04 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | ORGANIZER_INELIGIBLE |
      | unchanged | true |

  Scénario: Refus niveau du chef
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | chefLevel | 1 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | ORGANIZER_INELIGIBLE |
      | unchanged | true |

  Scénario: Refus hors CCN
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | trail | absent |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | TRAIL_UNAVAILABLE |
      | unchanged | true |

  Scénario: Refus hors région
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | region | OTHER |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | TRAIL_FORBIDDEN |
      | unchanged | true |

  Scénario: Refus interdit
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | permitted | false |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | TRAIL_FORBIDDEN |
      | unchanged | true |

  Scénario: Refus hors saison
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | allYear | false |
      | seasonKnown | true |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | TRAIL_FORBIDDEN |
      | unchanged | true |

  Scénario: Refus saison inconnue
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | allYear | false |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | TRAIL_FORBIDDEN |
      | unchanged | true |

  Scénario: Refus quatorze jours plus une seconde
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | startOffset | 1296001 |
      | deadlineOffset | 86400 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_DATES |
      | unchanged | true |

  Scénario: Refus échéance égale début
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | deadlineOffset | 172800 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_DATES |
      | unchanged | true |

  Scénario: Refus échéance passée
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | deadlineOffset | 0 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_DATES |
      | unchanged | true |

  Scénario: Refus capacité nulle
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | capacity | 0 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_HIKE |
      | unchanged | true |

  Scénario: Refus durée négative
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | duration | -1 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_HIKE |
      | unchanged | true |

  Scénario: Refus titre vide
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | title |  |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_HIKE |
      | unchanged | true |

  Scénario: Refus cache absent
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | cache | false |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | TRAIL_UNAVAILABLE |
      | unchanged | true |

  Scénario: Refus émetteur indisponible
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | failPublish | true |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | PUBLISH_FAILED |
      | unchanged | true |

  Scénario: Rejeu conserve identifiant et compte
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | replay | true |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | hikesAdded | 1 |
      | factoryHike | 1 |

  Scénario: Même requestId mais contenu différent
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
    Quand le même identifiant de requête est réutilisé avec un contenu différent
    Alors les observations métier sont
      | error | REQUEST_CONFLICT |
      | hikesAdded | 1 |
      | factoryHike | 1 |

  Scénario: Point de rencontre personnalisé conservé par le domaine
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | meetingLatitude | 45.42 |
      | meetingLongitude | -75.7 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | NONE |
      | hikesAdded | 1 |
      | createdMeetingLatitude | 45.42 |
      | createdMeetingLongitude | -75.7 |

  Scénario: Latitude de rencontre invalide refusée sans création
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | meetingLatitude | 91 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_MEETING_POINT |
      | unchanged | true |

  Scénario: Longitude de rencontre invalide refusée sans création
    Étant donné le contexte métier suivant
      | role | ORGANIZER |
      | meetingLatitude | 45.42 |
      | meetingLongitude | 181 |
    Quand la commande "create" est exécutée
    Alors les observations métier sont
      | error | INVALID_MEETING_POINT |
      | unchanged | true |
