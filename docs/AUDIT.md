# Technische nulmeting HiLight Studio

## Vastgesteld in de bron

- Uitgangspunt `0a1f88866b6154c138014443240a55809e430e7e` op upstream `main`. Het MIT-bestand bevat de oorspronkelijke copyrightvermelding.
- Eén Android-app met Kotlin, Compose Material 3 en Java 17-broncode, gebouwd met JDK 21, Gradle Wrapper 9.7.1, AGP 9.3.2 en Kotlin Compose 2.4.10. Compileerplatform 37.0, minimum en target 37. De dependencies omvatten AndroidX, Compose, Shizuku en JUnit, met org.json uitsluitend voor JVM-tests. De bestaande workflow bouwt beide varianten, voert lint en tests uit en controleert namen van geoptimaliseerde helperklassen.
- `Store` beheert de lokale staat, regels en transportkeuze. Kotlin verzorgt de schermen, meldingen, appgebruik, ligstand, apparaatsignalen en bediening via de tegel. Java in `core/src` rendert patronen en stuurt via de Android LightsService acht RGB-elementen aan. Shizuku laadt een user service met AIDL. ADB en optionele root starten `app_process` met dezelfde renderer, via eigen JSON-bestanden. De helpers werken met proces- en instance-identiteit. De file-bridge-helper gebruikt een gedeelde singleton-lock.
- Het upstream-manifest vraagt INTERNET voor een handmatige GitHub-updatecontrole. Het vraagt ook volledige zichtbaarheid van geïnstalleerde apps, toegang tot gebruiksstatistieken, twee foregroundservice-permissies, meldingspermissie, boot-signaal en Shizuku API-toegang. Notification listener, job en tegel vereisen elk een eigen systeem-bindpermissie. De geëxporteerde Shizuku-provider is beveiligd met `INTERACT_ACROSS_USERS_FULL`.
- De listener leest titel, tekst en gespreksvelden voor alle ontvangen meldingen. Hij bewaart recente snapshots in geheugen voor de inspecteur en schrijft een gesprekslijst en regelstatistieken naar SharedPreferences. De inspecteurexport bevat identificerende velden. Contactselectie gebruikt al de systeemkiezer. Regelback-ups worden lokaal door de gebruiker geëxporteerd.
- Veiligheidsmechanismen omvatten maximaal 50% dutycycle in een venster van tien minuten, afbouw vanaf tien seconden, begrensde time-outs, zwartframes en het vrijgeven van de LightsService-sessie. Foreground watcher, sensoren, Binder-observatie, file-bridge-polling en herhaalde patronen kunnen energie kosten. Het werkelijke verbruik is niet gemeten.
- Bestaande functies staan in de [roadmap](ROADMAP.md). JVM-tests dekken onder andere rendering, regelresolutie, transportbeslissingen, procesidentiteit en cleanup. De upstream-bron bevat geen instrumentatietests of vastgestelde dekkingspercentages.

## Door upstream gemeld

Pixel 11 Pro, Pro XL en Pro Fold op Android 17 worden genoemd. Upstream rapporteert fysieke tests voor bepaalde patronen en transporten. Zie de [technische upstream-notities](TECHNICAL.md) op deze commit.

## Resultaat van de nulmeting

- Windows (build 26200), Android Studio 2025.3.4, Android SDK 37.0, Build Tools 36.1.0, Android Studio JDK 21.0.10 en ADB 37.0.0. Gradle 9.7.1 gedownload en gebruikt via de bestaande wrapper. Geen toestel gedetecteerd.
- Een schone Windows-build produceerde de oorspronkelijke debug-APK. JUnit rapporteerde 412 gevallen, waarvan 384 geslaagd, 27 mislukt en één overgeslagen. De fouten betroffen shelltests zonder Unix-shell in het zoekpad, POSIX-bestandsvergrendeling en het aanmaken van een symbolische link.
- De [Linux-run van dezelfde upstream-commit](https://github.com/melvincoin/PixeLight/actions/runs/51381011562) voltooide de tests, lint, de APK-build, de losse ADB-helper en controle van de geoptimaliseerde entrypoints. De uitgevoerde gradletaak omvatte de upstream-lintcontrole die de Windows-nulmeting door de testfouten niet kon afronden.

## Risico’s en fysieke verificatie

Een geaccepteerd Binder-frame bewijst geen fysieke LED-status. Stuck-LED-herstel, vendorcompatibiliteit, Shizuku- en ADB-overgangen, samenloop met HiLight Studio en Android, herstart en het accuverbruik vereisen een toestel. Setup en rootondersteuning zijn kwetsbaar voor wijzigingen in Android, Shizuku of de firmware.
