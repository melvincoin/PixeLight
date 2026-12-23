# Bouwen

Open de projectmap in Android Studio en selecteer JDK 21 voor Gradle. Installeer SDK Platform 37.0, Build Tools 36.1.0, Platform Tools en de Android SDK Command-line Tools. Gradle 9.7.1 komt via de meegeleverde Wrapper. De eerste build downloadt ontwikkeldependencies.

Windows PowerShell, met de standaardpaden van Android Studio:

```powershell
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA/Android/Sdk"
.\gradlew.bat --console=plain clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
python scripts/verify-apk.py app/build/outputs/apk/debug/app-debug.apk app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml
```

Op Linux of macOS gebruik je `./gradlew`, `python3` en dezelfde Gradle-taken. Bouw de zelfstandige ADB-helper met `./scripts/build-helper.sh`. De normale ADB-methode gebruikt de helper uit de geïnstalleerde APK.

GitHub Actions controleert pushes en pull requests naar de ontwikkelbranch en voert debugtests, lint, de APK-controle en het compileren van de zelfstandige helper uit. De debug-APK staat als artifact bij de run. Dezelfde workflow heeft een handmatige optie voor een geoptimaliseerde unsigned APK. Lokaal kan dat met `./gradlew -Ppixelight.unsigned=true :app:assembleRelease`. Versienaam en -code staan in `gradle.properties`.

Houd `local.properties`, SDK, caches, signingmateriaal en `key.properties` buiten Git.
