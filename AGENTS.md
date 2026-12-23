# PixeLight

- Werk lokaal in Android Studio of met de Gradle Wrapper, JDK 21 en SDK 37.0. Zie [Build](docs/BUILD.md) en [testen](docs/TESTING.md).
- Houd PixeLight lokaal, controleer manifest én APK en gebruik alleen minimale runtimepermissies. Stuur uitsluitend rendererparameters naar de helpers.
- Bewaar de transportidentiteit, de gedeelde ADB/root-lock en de LED-veiligheidsgrenzen. Voer fysieke tests uitsluitend met toestemming uit.
- Gebruik `origin` voor PixeLight en `upstream` alleen voor lezen. Behoud MIT-licentie en credits. Documenteer afwijkingen van upstream en gebruik geen signinggegevens in Git of CI.
- Houd simulatie in `PreviewFrames` en ontwerpen in `Studio` en de Compose-schermstatus. Gebruik voor fysieke tests de bestaande beveiligde launcher. Werk Engelse, Nederlandse en Japanse resources samen bij.
- Markeer alleen tests met echte Linux-afhankelijkheden met `LinuxHost`. Controleer de volledige suite in Linux CI.
