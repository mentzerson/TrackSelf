@AGENTS.md

# TrackSelf : compléments pour Claude Code

Réponds en français, de façon concise et orientée action.

## Projet
App Android open source (GPL-3.0) de suivi musculation, cardio et santé. Non négociable : gratuite, 100 % locale, sans compte, pub ni télémétrie. Seul appel réseau autorisé : la vérification et le téléchargement optionnels des releases GitHub (`GitHubUpdateManager`).

Pas de Hilt/Dagger : injection manuelle via `AppContainer` (`TrackSelfApp.kt`).

## Avant d'éditer
Lis en entier chaque fichier cible et ses appelants directs. Ne suppose jamais la structure d'une classe, d'un DAO ou d'un composable.

## Invariants
- **Release et Debug cohabitent sur le même téléphone**, et la Release contient des données réelles. Ne modifie jamais l'`applicationId`, le suffixe `.debug`, la signature Release ni les authorities. FileProvider : `${applicationId}.fileprovider` dans le Manifest, `"${context.packageName}.fileprovider"` en Kotlin, jamais d'ID en dur.
- **Zéro perte de données** : `allowBackup="false"`, donc une migration destructive efface l'historique pour de bon. Jamais de `fallbackToDestructiveMigration()`. Ne touche au schéma Room qu'en dernier recours, avec une `Migration` testée et des anciens exports JSON toujours importables (`BackupManager`).
- **Son de fin de repos** (`RestTimerSoundPlayer.kt`, contraintes Samsung One UI) : garde `SoundPool` + `res/raw/rest_timer_done.wav` + `USAGE_MEDIA` + `CONTENT_TYPE_MUSIC`, et le ducking via `AudioFocusDuckController` (listener sur le main looper, libération garantie). Jamais d'`AudioTrack(MODE_STATIC)`, d'`USAGE_ASSISTANCE_SONIFICATION` ni de blocage selon `ringerMode`/DND : le bip doit rester audible en mode vibreur.
- **Drag & drop** (`ExerciseReorderOverlay.kt`) : pas d'overlay animé dans un `Dialog` système, pas de `pointerInput` attaché par index recomposé. Drag centralisé par ID stable, reset en `finally`.
- **Versions** : ne modifie `versionCode`, `versionName` et `AppChangelog.kt` que sur demande explicite.

## Validation
Isole la logique métier de Compose/Android pour la couvrir par des tests JVM (`app/src/test/`). Avant de conclure un lot, lance cette commande, qui remplace celle d'AGENTS.md :

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug compileReleaseKotlin --console=plain
```

Compte rendu final : constat dans le code existant, fichiers modifiés et choix clés (dont impact DB/JSON), résultats des tests et de Gradle.
