# Bouwen

Open de projectmap in Android Studio Quail 2 (2026.1.2) of een nieuwere versie met ondersteuning voor AGP 9.3.2. Selecteer JDK 21 voor Gradle. Installeer SDK Platform 37.0, Build Tools 36.1.0, Platform Tools en de Android SDK Command-line Tools. Gradle 9.7.1 komt via de meegeleverde Wrapper. De eerste build downloadt ontwikkeldependencies. [Compatibiliteit van Android Studio en AGP](https://developer.android.com/build/releases/about-agp#android_gradle_plugin_and_android_studio_compatibility)

Windows PowerShell, met de standaardpaden van Android Studio:

```powershell
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA/Android/Sdk"
.\gradlew.bat --console=plain clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
python scripts/verify-apk.py app/build/outputs/apk/debug/app-debug.apk app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml
```

Voer de volledige JVM-suite uit met `./gradlew :app:testDebugUnitTest` op Linux. Een deel van de bestaande tests gebruikt POSIX-locks, symbolische links en Linux-shellsemantiek. Buiten Linux slaat Gradle expliciet de categorie LinuxHost over. GitHub Actions draait de suite op Linux.

Op Linux of macOS gebruik je `./gradlew`, `python3` en dezelfde bouwtaken. Bouw de zelfstandige ADB-helper met `./scripts/build-helper.sh`. De normale ADB-methode gebruikt de helper uit de geïnstalleerde APK.

GitHub Actions controleert pushes en pull requests naar de ontwikkelbranch en voert debugtests, lint, de APK-controle en het compileren van de zelfstandige helper uit. De debug-APK staat als artifact bij de run. Dezelfde workflow heeft een handmatige optie voor een geoptimaliseerde unsigned APK. Lokaal kan dat met `./gradlew -Ppixelight.unsigned=true :app:assembleRelease`. Versienaam en -code staan in `gradle.properties`.

Houd `local.properties`, SDK, caches, signingmateriaal en `key.properties` buiten Git.

## Debugupdates

Het debugartifact op de UI-branch heet `PixeLight-0.2.0-alpha-debug`. Pak de zip uit voordat je de APK opent. De lokale build gebruikt de bestaande Android-debugkey uit het gebruikersprofiel. GitHub-hosted runners maken hun eigen debugkey en kunnen per run verschillen. Gebruik voor updates met behoud van gegevens steeds dezelfde lokale sleutel. Bij een handtekeningconflict niet verwijderen zolang gegevens behouden moeten blijven. Een export van regels en presets is geen volledige back-up.
