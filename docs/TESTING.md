# Testen

Voer de schone cyclus in [Build](BUILD.md) uit. Gebruik Linux voor de volledige JVM-suite. JUnit-XML staat onder `app/build/test-results/testDebugUnitTest`. Lint schrijft `app/build/reports/lint-results-debug.html`. De APK-controle leest het samengevoegde manifest, het verpakte manifest en DEX en controleert de debughandtekening.

## Met toestemming op een Pixel 11 Pro XL

1. Noteer model, Android-build en transport. Controleer eerst met de bestaande systeemfunctie dat alle acht leds werken. Houd per testronde één ledcontroller actief.
2. Test afzonderlijk Shizuku zonder root en ADB. Controleer correcte ledvolgorde, intensiteit, tijdslimieten, uitschakeling, scherm uit en herstart. Test daarna transportovergang en de tegel.
3. Controleer dat niet-gekozen apps geen gespreksgegevens opleveren, gewone appregels werken zonder trefwoord, trefwoordregels bij passende tekst werken en de gesprekskiezer alleen na aantikken leert. Verwijder vervolgens de voorbeeldregel.
4. Controleer pauze, stille uren, niet storen, ligstand, accu en late herhaalsignalen. Controleer bovendien wegvallen van Shizuku en de begrensde LED-cleanup via Instellingen.
5. Test naast een afzonderlijk geïnstalleerde HiLight Studio. Controleer gescheiden instellingen en procesidentiteit. Test het weigeren van een tweede ADB/root-helper en leg gedrag rond Shizuku apart vast. Herhaal op Pro en Fold vóór brede compatibiliteitsclaims.

## Platform en schermen

`LinuxHost` groepeert tests met een echte shell, procfs, bestandsrechten en lockgedrag. De eerdere Windows-fouten en de overgeslagen hosttest horen bij deze groep. Algemene JVM-tests blijven op Windows actief. Controleer in Actions ook de aantallen mislukt en overgeslagen.

`StudioTest` test tabherstel, kleurinvoer, selectie, opslagformaat, presets, favorieten, filters en lokale frames. Open `SelectionPreview` in Android Studio voor licht en donker met grotere tekst. Test daarnaast op een lege API 37-emulator, zonder rechten of renderer. Controleer wizard, offline effecten, herstart, rotatie en taalkeuze. Volg voor hardware de [persoonlijke checklist](DEVICE-TESTS.md).

## Lint

PrivateApi en DiscouragedPrivateApi betreffen reflectie voor systeemfuncties zoals de lichtsessie. Deze API’s blijven afhankelijk van de Android-build. Test ze per toestel en controleer bij fouten of de sessie ook echt sluit. Geen globale onderdrukking. De Store-singleton houdt uitsluitend de applicationContext vast. Wijzigingen naar kortere KTX-aanroepen in de bestaande persistentiecode blijven los van het wijzigen van het opslaggedrag.
