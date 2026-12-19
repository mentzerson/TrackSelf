# Contribuer à TrackSelf

Merci de ton intérêt pour **TrackSelf** ! Ce guide résume l'essentiel pour compiler le projet et proposer des modifications propres.

## Prérequis & compilation

- Android Studio récent (JDK 17+ / Android SDK 36)
- Lancer les tests unitaires et compiler l'APK debug :

```bash
# Linux / macOS
./gradlew testDebugUnitTest assembleDebug

# Windows PowerShell
$env:JAVA_HOME='<path-to-android-studio-jbr>'; .\gradlew.bat testDebugUnitTest assembleDebug
```

## Workflow Pull Request

1. Crée une branche dédiée depuis la branche principale.
2. Fais des commits ciblés et minimaux.
3. Ajoute ou mets à jour des tests unitaires lorsque c'est pertinent.
4. Vérifie que `./gradlew testDebugUnitTest assembleDebug` passe sans erreur.
5. Ouvre une Pull Request en décrivant le problème résolu et comment tu l'as testé.

## Licence des contributions

En soumettant une contribution à TrackSelf, tu acceptes qu'elle soit distribuée sous les termes de la licence **GNU General Public License v3.0 (GPL-3.0)** (voir [LICENSE](LICENSE)).
