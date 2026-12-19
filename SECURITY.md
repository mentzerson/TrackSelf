# Politique de sécurité

## Versions supportées

| Version | Supportée |
| ------- | --------- |
| `1.0.x` | Oui       |

## Modèle de menace

TrackSelf est une application Android **100 % locale** :
- Aucun serveur distant, aucun compte utilisateur, aucune télémétrie.
- Toutes les données (séances, bilans, mensurations, photos de progression, préférences) sont stockées localement dans l'espace privé de l'application (`filesDir` / Room / DataStore).
- La sauvegarde cloud automatique Android est désactivée (`android:allowBackup="false"`).
- Les interactions avec **Health Connect** restent strictement locales sur l'appareil.

Les points de sécurité critiques incluent notamment :
- la validation des fichiers importés (sauvegardes JSON et exports CSV/ZIP Samsung Health) ;
- la gestion des chemins de fichiers dans `PhotoStorage` ;
- les composants Android exportés, `FileProvider` et `PendingIntent` ;
- le pipeline CI et la signature des APK release.

## Signaler une vulnérabilité

**N'ouvre pas d'issue publique** pour une faille de sécurité.

Merci de signaler toute vulnérabilité de manière privée via l'onglet **Security → Advisories → Report a vulnerability** du dépôt GitHub (GitHub Private Vulnerability Reporting), en incluant si possible :
- une description claire de la faille et de son impact ;
- les étapes ou un fichier d'exemple pour reproduire le problème ;
- la version de TrackSelf et la version d'Android concernées.

Un accusé de réception sera envoyé dès que possible et un correctif sera préparé avant toute divulgation publique.
