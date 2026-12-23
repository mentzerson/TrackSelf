@AGENTS.md

# TrackSelf : compléments pour Claude Code

Réponds en français, de façon concise et orientée action.

## Projet
App Android open source (GPL-3.0) de suivi musculation, cardio et santé. Non négociable : gratuite, 100 % locale, sans compte, pub ni télémétrie. Seul appel réseau autorisé : la vérification et le téléchargement optionnels des releases GitHub (`GitHubUpdateManager`).

Pas de Hilt/Dagger : injection manuelle via `AppContainer` (`TrackSelfApp.kt`).

## Avant d'éditer
Lis en entier chaque fichier cible et ses appelants directs. Ne suppose jamais la structure d'une classe, d'un DAO ou d'un composable.

## Économie de contexte
- **Exploration déléguée** : dès qu'une tâche demande d'inspecter plus de 3 fichiers ou de cartographier un flux transversal, confie l'exploration initiale à un sous-agent `Explore`. Seul un résumé compact revient dans la session : chemins exacts, symboles, numéros de ligne, invariants et contraintes.
- **Lectures ciblées** : pour un fichier de plus de 200 lignes (ex. `ActiveWorkoutScreen.kt`, `SuiviScreen.kt`), repère les lignes avec `Grep`, puis lis seulement les blocs utiles avec `Read` (`offset` + `limit`). Pour ces fichiers, cette règle remplace la lecture intégrale demandée dans « Avant d'éditer ». Jamais de `cat` ni de `Get-Content` sur un fichier source, ni de relecture complète d'un fichier inchangé déjà chargé dans la session.
- **Sorties shell compactes** : lance Gradle avec `-q` et n'affiche les erreurs ou la fin de la sortie (`Select-Object -Last 60`) que si le code de sortie est non nul. Tronque toute autre sortie PowerShell verbeuse avec `Select-Object -First` ou `-Last`.

## Invariants
- **Release et Debug cohabitent sur le même téléphone**, et la Release contient des données réelles. Ne modifie jamais l'`applicationId`, le suffixe `.debug`, la signature Release ni les authorities. FileProvider : `${applicationId}.fileprovider` dans le Manifest, `"${context.packageName}.fileprovider"` en Kotlin, jamais d'ID en dur.
- **Zéro perte de données** : `allowBackup="false"`, donc une migration destructive efface l'historique pour de bon. Jamais de `fallbackToDestructiveMigration()`. Ne touche au schéma Room qu'en dernier recours, avec une `Migration` testée et des anciens exports JSON toujours importables (`BackupManager`).
- **Son de fin de repos** (`RestTimerSoundPlayer.kt`, contraintes Samsung One UI) : garde `SoundPool` + `res/raw/rest_timer_done.wav` + `USAGE_MEDIA` + `CONTENT_TYPE_MUSIC`, et le ducking via `AudioFocusDuckController` (listener sur le main looper, libération garantie). Jamais d'`AudioTrack(MODE_STATIC)`, d'`USAGE_ASSISTANCE_SONIFICATION` ni de blocage selon `ringerMode`/DND : le bip doit rester audible en mode vibreur.
- **Drag & drop** (`ExerciseReorderOverlay.kt`) : pas d'overlay animé dans un `Dialog` système, pas de `pointerInput` attaché par index recomposé. Drag centralisé par ID stable, reset en `finally`.
- **Versions** : ne modifie `versionCode`, `versionName` et `AppChangelog.kt` que sur demande explicite.

## Validation
Isole la logique métier de Compose/Android pour la couvrir par des tests JVM (`app/src/test/`). Avant de conclure un lot, lance cette commande, qui remplace celle d'AGENTS.md :

```powershell
$out = .\gradlew.bat testDebugUnitTest assembleDebug compileReleaseKotlin --console=plain -q 2>&1
if ($LASTEXITCODE -ne 0) { $out | Select-Object -Last 60; exit $LASTEXITCODE }
```

Compte rendu final : constat dans le code existant, fichiers modifiés et choix clés (dont impact DB/JSON), résultats des tests et de Gradle.
