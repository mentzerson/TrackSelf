# Politique de confidentialité — TrackSelf

Dernière mise à jour : 2026-12-19

**TrackSelf** est une application Android conçue dès l'origine pour respecter intégralement ta vie privée : **aucune donnée ne quitte ton téléphone**.

## 1. Données collectées et stockage

TrackSelf ne dispose d'aucun serveur distant, d'aucun compte utilisateur et n'utilise aucun outil d'analyse, de télémétrie ou de publicité.

Toutes les données que tu crées ou importes sont stockées **exclusivement en local**, dans l'espace privé de l'application sur ton appareil :
- **Base de données Room (SQLite)** : séances d'entraînement, exercices, séries, bilans corporels (poids, mensurations, notes, ressentis), historique quotidien de pas et de sommeil.
- **Préférences (DataStore)** : thème clair/sombre, palette de couleurs, nom de profil, objectifs quotidiens.
- **Photos de progression** : copiées localement dans `filesDir/checkin_photos/` (inaccessibles aux autres applications).

La sauvegarde cloud automatique Android (`android:allowBackup`) est **désactivée** (`false`).

## 2. Intégration Health Connect

Lorsque tu autorises explicitement TrackSelf dans **Android Health Connect**, l'application peut utiliser les permissions suivantes :
- `READ_STEPS` : lire le nombre de pas quotidiens (agrégés pour éviter les doublons entre téléphone et montre).
- `READ_SLEEP` : lire la durée et les phases de sommeil (profond, paradoxal, léger).
- `READ_WEIGHT` : importer les pesées récentes enregistrées par d'autres applications compatibles.
- `WRITE_WEIGHT` : écrire les pesées que tu saisis dans TrackSelf vers Health Connect.
- `READ_HEALTH_DATA_HISTORY` : lire un historique de pas plus ancien (si disponible et autorisé).

Chaque permission de lecture est utilisée indépendamment : si tu refuses une métrique, les autres continuent de fonctionner. Les données lues depuis Health Connect sont **uniquement stockées et affichées localement** dans TrackSelf : elles ne sont ni transmises à des tiers, ni utilisées à des fins publicitaires ou de profilage.

## 3. Export et sauvegarde manuelle

Tu peux exporter et importer tes données manuellement au format **JSON** vers l'emplacement de ton choix via le sélecteur de fichiers Android.
- **Note** : l'export JSON inclut les séances, exercices, bilans et données santé, mais **n'inclut pas les fichiers image** des photos de progression.

## 4. Suppression des données

Tu contrôles totalement tes données :
- Tu peux supprimer individuellement tes séances, modèles, exercices ou bilans depuis l'application.
- Tu peux effacer l'ensemble des données locales à tout moment en vidant le stockage de l'application dans les paramètres Android ou en désinstallant TrackSelf.
- Tu peux révoquer les permissions Health Connect à tout moment dans les paramètres Android / Health Connect.

## 5. Vérification des mises à jour (GitHub Releases)

TrackSelf utilise la permission réseau `INTERNET` **uniquement** pour vérifier et télécharger les mises à jour officielles publiées sur GitHub Releases (`api.github.com` / `github.com` / `githubusercontent.com`).
- Aucune donnée personnelle, séance, photo ou métrique de santé n'est jamais transmise.
- L'installation d'une mise à jour reste entièrement facultative et soumise à ta confirmation (permission Android `REQUEST_INSTALL_PACKAGES`).

## 6. Contact & code source

TrackSelf est un projet open source distribué sous licence **GNU GPL v3.0** (voir [LICENSE](LICENSE)). Tu peux auditer l'intégralité du code source directement dans ce dépôt.
