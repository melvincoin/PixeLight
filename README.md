# PixeLight

PixeLight stuurt de acht RGB-leds van HiLight lokaal aan op Android 17. Deze alpha is gericht op de Google Pixel 11 Pro XL. Upstream vermeldt ook de Pixel 11 Pro en Pro Fold. De PixeLight-alpha heeft nog geen fysieke toestelvalidatie.

## 0.3.0-alpha

Begin in de installatiehulp of sla die over. Home toont de ingestelde verlichting, de rendererverbinding en favorieten. Je kunt in Effecten alle acht leds zonder verbinding ontwerpen. Kies **Als sfeerverlichting toepassen** om de actieve configuratie te wijzigen of **Test op leds** voor een tijdelijke hardwaretest. Een simulatie bevestigt nooit fysieke uitvoer.

Zie het [ontwerp](docs/DESIGN.md) en de [toestelchecklist](docs/DEVICE-TESTS.md). Gebruik voor updates dezelfde ondertekenaar als bij de eerste installatie.

## Installatie

Bouw de debug-APK met de [lokale buildinstructies](docs/BUILD.md) of download het debugartifact bij een geslaagde [GitHub Actions-run](https://github.com/melvincoin/PixeLight/actions). Open PixeLight na installatie, kies in Instellingen een transport en schakel de bediening op Home in wanneer je de renderer wilt gebruiken.

- **Shizuku**. Installeer [Shizuku](https://shizuku.rikka.app/) en start het op het toestel via draadloze foutopsporing of via ADB. Kies Shizuku in PixeLight en verleen toegang in het Shizuku-venster. Start Shizuku na een herstart opnieuw.
- **ADB**. Zet USB-foutopsporing aan, bevestig de koppeling en controleer met `adb devices` of je toestel klaarstaat. Installeer en open PixeLight eerst zodat het de bridgemap maakt. Kies ADB in Instellingen en voer de opdracht uit die de app voor jouw shell toont. Op Linux en macOS kan ook `./scripts/start-helper.sh`. Start de helper na een toestelherstart opnieuw.
- **Regels**. Verleen meldingstoegang via Instellingen wanneer je meldingsregels wilt gebruiken. Voor regels op basis van de app op de voorgrond vraagt Android afzonderlijke gebruikstoegang.

Gebruik één HiLight-controller tegelijk. Schakel de bediening op Home uit en laat de sessie afsluiten voordat je naar een andere app of transport wisselt. Instellingen biedt LED-cleanup als een led blijft branden.

## Project

- [Technische audit](docs/AUDIT.md)
- [Architectuur](docs/ARCHITECTURE.md)
- [Privacy en permissies](docs/PRIVACY.md)
- [Bouwen](docs/BUILD.md) en [testen](docs/TESTING.md)
- [Roadmap](docs/ROADMAP.md) en [wijzigingen](CHANGELOG.md)

PixeLight is een zelfstandige MIT-doorontwikkeling van [HiLight Studio](https://github.com/DhananjayBhosale/hilight-studio) van Dhananjay Bhosale en de HiLight Studio-bijdragers. De [MIT-licentie en copyrightvermelding](LICENSE) zijn behouden. Het project is onafhankelijk van Google.
