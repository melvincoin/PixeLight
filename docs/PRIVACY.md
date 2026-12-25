# Privacy en permissies

PixeLight verwerkt gegevens op het toestel. De APK heeft geen internetpermissie en bevat geen updateclient, accounts, advertenties, analytics, trackers of externe crashrapportage.

Bij meldingen controleert de listener eerst de expliciete leeropdracht en de actieve regels voor het pakket. Normale appregels lezen technische meldingsvelden zoals het tijdstip. Gespreksregels lezen de benodigde naam- en identificatievelden. Trefwoordregels lezen de tekst alleen bij het vergelijken met het gekozen trefwoord. PixeLight bewaart of exporteert geen berichttekst en houdt geen automatische gespreksgeschiedenis bij. Een gekozen naam, gespreks-ID of trefwoord kan onderdeel worden van een expliciet opgeslagen regel. Verwijder de regel om die instelling te verwijderen. Via Instellingen wis je gesprekken die je eerder in de kiezer bevestigde. De contactkiezer verleent een tijdelijke leesmachtiging voor één geselecteerd contact.

De renderer krijgt lichtparameters en technische toestand. Voor microfoon- en cameraregels krijgt hij wanneer vereist een pakketnaam om AppOps-signalen te filteren. Berichttekst, namen van contacten, gesprekstitels en trefwoorden gaan niet mee. De gebruikersgestuurde export van regels kan gekozen namen en trefwoorden bevatten. De LED-diagnostiek bevat technische velden.

| Permissie | Reden |
|---|---|
| `PACKAGE_USAGE_STATS` | Optionele regels voor de app op de voorgrond, via speciale toegang in Android. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Android-service voor expliciet ingeschakelde voorgrond- of ligstandregels. |
| `POST_NOTIFICATIONS` | Eigen testmelding en optionele Shizuku-herstelmelding. Het systeemvenster verschijnt bij het gebruik van deze functies. |
| `RECEIVE_BOOT_COMPLETED` | Optionele, vooraf geactiveerde Shizuku-herstelmelding na herstart. |
| `moe.shizuku.manager.permission.API_V23` | Toegang na goedkeuring in Shizuku. |
| `nl.linkedtoday.pixellight.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Door AndroidX gegenereerde toegang voor eigen dynamische receivers met signature-bescherming. |

De listener, Quick Settings-tegel en hersteljob hebben systeem-bindpermissies. De Shizuku-provider vereist `INTERACT_ACROSS_USERS_FULL` van de aanroeper. Zichtbaarheid van andere apps blijft beperkt tot launcher-apps voor de regelkiezer en het vaste Shizuku-pakket. Automatische back-up staat uit en de data-extractieregels sluiten de lokale opslag uit voor cloudback-up en apparaatoverdracht. Gebruik voor handmatige regele­xport een opslaglocatie die je vertrouwt.

## Lokale interface

De wizard bewaart de stap lokaal. Favorieten bevatten patrooncodes. De taalselectie gebruikt Android. Ontwerp en simulatie vereisen geen meldingstoegang. Alleen de bewuste keuze om de Android-instellingen te openen leidt naar de toestemming. GitHub opent op verzoek in een externe browser.

Verwijder bewaarde gesprekken via Instellingen onder verbinding en rechten. Bestaande regels blijven daarbij intact. Voor volledige verwijdering kun je na veilig uitschakelen de app-opslag in Android wissen. Eerder zelf geëxporteerde bestanden moet je apart beheren. Regelback-ups kunnen namen, gespreks-ID’s en trefwoorden bevatten. Deel die niet als diagnostiek.

Bij een binnenkomende oproep van de standaardtelefoonapp vergelijkt PixeLight de naam uit de Android-oproepmelding lokaal met ingeschakelde persoonsregels voor die app. Alleen een exacte overeenkomst na normalisatie telt. PixeLight vraagt hiervoor geen telefoonrechten en slaat geen oproeplijst op. De eerste passende regel bepaalt het effect. De algemene oproepinstelling blijft de terugval voor andere bellers.
