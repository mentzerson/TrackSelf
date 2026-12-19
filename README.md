# TrackSelf — Application Android open source de musculation & suivi santé

Application Android native (**Kotlin + Jetpack Compose + Room + Health Connect**), **100 % gratuite, sans compte ni publicité**, conçue pour suivre tes entraînements et ta santé en local sur ton téléphone.

<p align="center">
  <img src="https://github.com/user-attachments/assets/aa7bcd63-b44a-45ac-a056-d350155f6dd7" width="180" />
  <img src="https://github.com/user-attachments/assets/843b0d22-41d7-4da5-a8b3-35646ee2ef55" width="180" />
  <img src="https://github.com/user-attachments/assets/83bf5eaa-92d2-4132-970d-46ab816c8315" width="180" />
  <img src="https://github.com/user-attachments/assets/c16b7ba6-9d34-4395-bacb-98d89abd5479" width="180" />
</p>


> **Pourquoi open source ?**  
> TrackSelf est une application absolument **vibecodée** initialement pensée pour un **usage strictement personnel**. Après réflexion (et la demande de certaines personnes), la rendre open source (licence GPL-3.0) m'a semblé la solution la plus pertinente : si elle peut aider d'autres personnes à suivre leur progression sérieusement tout en les **débarrassant du joug des abonnements** des applications de suivi sportif (et des applications de manière générale), alors autant la partager.

---

## Fonctionnalités incluses

### 1. Onglet `Séance`
- **Mes séances** : modèles personnalisables (création, édition, réorganisation, archivage), avec support de la musculation et du **cardio** (zones FC 1–5 et durée). L'application démarre vierge de tout modèle pré-imposé pour te laisser construire ton propre programme.
- **Volume semaine** : carte dépliable calculant automatiquement tes séries hebdomadaires par groupe musculaire.
- **Mode séance active** :
  - Chronomètre global en direct + barre de progression des séries.
  - Cartes d'exercices dépliables avec rappel de la dernière performance (*« Première fois sur cet exercice »* ou charges/reps précédentes pré-remplies).
  - **Pavé numérique intégré** conçu pour saisir tes charges et répétitions rapidement à une main, sans clavier système gênant.
  - **Chrono de repos avec notification persistante** (`+30s` / `Passer` et vibration de fin de repos) et détection d'inactivité.
  - **Note pour la prochaine fois** (réglage machine, sensations…) sauvegardée automatiquement sur chaque exercice.
- **Écran récapitulatif de fin de séance** (*« PLUS FORT QUE LA DERNIÈRE FOIS. »*) :
  - Tonnage total avec comparaison ludique (*piano, voiture, éléphant, T-Rex, bus, baleine…*) et `% vs dernière fois`.
  - Durée, nombre de séries, nombre d'exercices.
  - Liste **EN PROGRÈS** des exercices où tu as battu ta meilleure charge, + partage en image.

### 2. Onglet `Suivi`
Organisé en 4 sous-onglets épurés en haut d'écran :
- **`Santé` (relié à Samsung Health via Health Connect + import d'historique)** :
  - Bandeau de semaine navigable + série de jours consécutifs (streak).
  - **Pas du jour** : anneau de progression adapté à ta palette, pourcentage d'objectif, barres des 7 derniers jours, et **vue analytique détaillée** (semaine / mois / année + calendrier de régularité).
  - **Sommeil** : anneau de progression, durée totale, phases (*Profond / Paradoxal / Léger* si fournies par Samsung Health) et barres des 7 derniers jours.
  - **Import d'historique Samsung Health** depuis un dossier ou une archive ZIP.
  - Saisie/ajustement manuel possible en un tap sur chaque carte.
- **`Progrès`** : courbes d'évolution par exercice (*Charge max*, *1RM estimé (Epley)*, *Volume*), répartition musculaire (graphique radar) et records personnels.
- **`Bilan` (`BILAN PERSONNEL`)** :
  - **Journal** : carte **Pesée** (7 points `L M M J V S D` + moyenne semaine) et carte **Bilan complet** (poids, mensurations, **photos Face / Profil / Dos** depuis la galerie ou l'appareil photo compressées et stockées localement en privé, **ressentis** : humeur, notes d'énergie/sommeil/forme/stress sur 5 + journal libre).
  - **Comparer** : comparaison côte à côte de deux bilans (photos Face/Profil/Dos + deltas de poids et mensurations + ressentis).
  - **Évolution** : courbes par métrique (*Poids, Cou, Épaules, Poitrine, Taille, Hanches, Bras, Cuisses, Mollets*) avec export texte.
- **`Historique`** : toutes tes séances passées détaillées série par série, avec réouverture de la carte récapitulative.

### 3. Onglet `Profil`
- Compteurs **Séances** & **Semaine** et nom de profil personnalisable.
- **Apparence** : thème **Clair / Sombre** instantané et **palettes de couleurs dynamiques** appliquées à toute l'interface.
- **Santé & Objectifs** : connexion Health Connect, import d'historique Samsung Health (dossier/ZIP) et objectifs quotidiens (pas, sommeil, poids cible).
- **Bibliothèque d'exercices** : ~120 exercices en français pré-remplis par groupe musculaire et sous-muscle (`BASE`), recherche, filtres et création/modification d'exercices personnels.
- **Données locales** : export & import complet au format **JSON** (hors photos de progression).
- **À propos & mises à jour** : vérification et installation intégrée des **mises à jour via GitHub Releases** (avec pop-up automatique), **Changelog** intégré et affichage de la version.

---

## Installer ou compiler TrackSelf

### Méthode 1 — Télécharger l'APK directement (recommandé)
1. Rends-toi sur la page des [Releases GitHub](https://github.com/mentzerson/TrackSelf/releases).
2. Télécharge le dernier fichier `.apk` release et installe-le sur ton téléphone Android.
3. Les futures versions seront détectées automatiquement au lancement (ou depuis **Profil → Mises à jour**) et pourront être installées directement depuis l'application.

### Méthode 2 — Compiler avec GitHub Actions
Le workflow [.github/workflows/build-apk.yml](.github/workflows/build-apk.yml) compile automatiquement l'APK dans le cloud :
1. Forke ce dépôt sur ton compte GitHub.
2. Va dans l'onglet **Actions** de ton fork → clique sur **Build TrackSelf APK** (ou lance-le manuellement avec *Run workflow*).
3. À la fin du build (~2–3 min), télécharge l'artifact **`TrackSelf-APKs`**.

> **Astuce pour signer tes propres builds (mises à jour sans désinstaller)** :
> Génère une seule fois un keystore personnel (`keytool -genkey -v -keystore trackself.jks -keyalg RSA -keysize 2048 -validity 10000 -alias trackself`), encode-le en base64 et ajoute les 4 secrets GitHub : `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Le workflow signera alors `app-release.apk` avec ta clé permanente.

### Méthode 3 — Compiler en local avec Android Studio
1. Installe **Android Studio** (JDK 21 / JBR + Android SDK inclus).
2. Ouvre le dossier `TrackSelf` dans Android Studio (`File → Open`).
3. Attends la synchronisation Gradle, puis branche ton téléphone en USB (Débogage USB activé) et clique sur **Run ▶**, ou va dans `Build → Build Bundle(s) / APK(s) → Build APK(s)`.

---

## Relier Samsung Health à TrackSelf

Samsung Health synchronise nativement tes **Pas**, ton **Sommeil** et ton **Poids** avec **Android Health Connect** (intégré à Android 14+ / One UI 6+ et disponible sur le Play Store pour Android 9–13) :

1. Ouvre **Samsung Health** → menu `⋮` → **Paramètres** → **Health Connect**.
2. Active les autorisations pour **Samsung Health** (écriture des *Pas*, *Sommeil*, *Poids*).
3. Ouvre **TrackSelf** → onglet **Suivi → Santé** (ou **Profil**) → appuie sur **Autoriser Health Connect** et coche *Pas*, *Sommeil* et *Poids*.
4. La synchronisation se fait ensuite automatiquement à l'ouverture de l'app (et manuellement avec le bouton ↻).

---

## Modifier facilement l'application plus tard

L'architecture est volontairement simple, sans framework complexe (pas de Hilt/Dagger) :

| Tu veux modifier… | Fichier |
|---|---|
| Couleurs, palettes & thème Clair/Sombre | `app/src/main/java/com/trackself/app/ui/theme/Color.kt` & `Theme.kt` |
| Polices & tailles de titres | `app/src/main/java/com/trackself/app/ui/theme/Type.kt` |
| Catalogue d'exercices pré-remplis | `app/src/main/java/com/trackself/app/data/db/ExerciseSeedData.kt` |
| Comparaisons de tonnage (*bus, éléphant…*) | `app/src/main/java/com/trackself/app/util/FormatUtils.kt` |
| Écrans Musculation | `app/src/main/java/com/trackself/app/ui/seance/` |
| Écrans Santé / Progrès / Bilan / Historique | `app/src/main/java/com/trackself/app/ui/suivi/` |
| Écrans Profil & Bibliothèque d'exercices | `app/src/main/java/com/trackself/app/ui/profil/` |
| Synchronisation Samsung Health | `app/src/main/java/com/trackself/app/data/health/HealthConnectManager.kt` |
| Mises à jour GitHub & Changelog | `app/src/main/java/com/trackself/app/data/update/GitHubUpdateManager.kt` & `AppChangelog.kt` |
| Base de données SQLite (Room) | `app/src/main/java/com/trackself/app/data/db/Entities.kt` & `Daos.kt` |

---

## Confidentialité & Licence

- **100 % local** : la sauvegarde cloud Android automatique est désactivée (`android:allowBackup="false"`), aucune télémétrie ni serveur tiers n'est utilisé, et Health Connect est consulté uniquement en local sur l'appareil. Le seul accès réseau sert à vérifier et télécharger les mises à jour facultatives depuis GitHub Releases. Consulte [PRIVACY.md](PRIVACY.md) pour les détails.
- **Contribuer** : lis [CONTRIBUTING.md](CONTRIBUTING.md) avant d'ouvrir une Pull Request.
- **Sécurité** : pour signaler une vulnérabilité, consulte [SECURITY.md](SECURITY.md).
- **Licence** : distribué sous licence **GNU General Public License v3.0 (GPL-3.0)** — voir [LICENSE](LICENSE).
