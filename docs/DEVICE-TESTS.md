# PixeLight 0.3.0-alpha · Mijn toesteltest

Gebruik één lichtcontroller tegelijk. Test met korte pulsen en lage helderheid. Kijk niet rechtstreeks in de leds. Stop bij ongewenst licht, warmte of onvoorspelbaar gedrag. Forceer de beveiligingsgrenzen niet.

## Installatie en simulatie

- [ ] Noteer toestel, Android-build, APK-bron en eerdere versie. Schakel eerdere bediening uit en wacht tot de leds uit zijn. Exporteer zo nodig regels en presets en bewaar die privé.
- [ ] Open de lokale debug-APK of pak het GitHub-artifact uit. Installeer handmatig. Bij een handtekeningconflict de bestaande app behouden en een APK met dezelfde sleutel gebruiken.
- [ ] Controleer versie 0.3.0-alpha. Sluit de wizard halverwege, open opnieuw, sla over en start hem opnieuw vanuit Instellingen. Weiger optionele rechten. Zonder renderer mag geen verbinding worden bevestigd.
- [ ] Probeer Nederlands en Engels, licht, donker, AMOLED, dynamische kleuren en grote letters. Draai het scherm met een onopgeslagen wijziging en wissel van tab.
- [ ] Kies Effecten → Per led. Selecteer een groep, kopieer en plak een kleur, probeer HEX en RGB, bewaar een preset en markeer een favoriet. Controleer dat bewerken de fysieke leds ongemoeid laat.

## Verbinding en licht

- [ ] Start Shizuku via draadloze foutopsporing. Kies Shizuku, controleer eerst weigeren, geef daarna toestemming en controleer de werkelijke rendererstatus en het aantal leds. Schakel de bediening bewust in.
- [ ] Optioneel ADB. Schakel eerst uit en wacht tot de sessie is gesloten. Kies ADB en voer op de computer de opdracht uit Instellingen uit met de juiste shell. Controleer de nieuwe methode en het aantal leds.
- [ ] Kies Per led. Zet alle kleuren op zwart en kies daarna één led. Gebruik bijvoorbeeld 15% helderheid en een testduur van 1 seconde. Test elke kleur afzonderlijk met **Test op leds**. Herstel zwart voor de volgende positie. Noteer de fysieke volgorde ten opzichte van de flitser.

| Led | Rood #FF0000 | Groen #00FF00 | Blauw #0000FF | Positie of afwijking |
|---|---|---|---|---|
| 1 | ☐ | ☐ | ☐ | |
| 2 | ☐ | ☐ | ☐ | |
| 3 | ☐ | ☐ | ☐ | |
| 4 | ☐ | ☐ | ☐ | |
| 5 | ☐ | ☐ | ☐ | |
| 6 | ☐ | ☐ | ☐ | |
| 7 | ☐ | ☐ | ☐ | |
| 8 | ☐ | ☐ | ☐ | |

- [ ] Vergelijk twee helderheden en twee cyclustijden voor Komeet, Draaien en Fonkelingen. Controleer of de tijdelijke test vanzelf eindigt en de vorige toestand terugkeert.
- [ ] Kies een korte automatische uitschakeltijd. Controleer dat de verlichting na die tijd stopt. Noteer eventuele ruststatus.

## Regels en automatisering

- [ ] Controleer een persoonsregel voor de telefoonapp met een inkomende oproep, opnemen en wegdrukken. Vergelijk met een onbekende beller en met Niet storen. Controleer apart hoe de chatapps de naam weergeven in meldingen.
- [ ] Geef alleen voor deze test meldingstoegang. Maak een regel voor PixeLight en plaats de zelftestmelding. Controleer zoeken, dupliceren, uitschakelen, filteren, verwijderen en herhaling tot wegvegen.
- [ ] Kies expliciet een gesprek of één contact. Controleer een passend en een ander gesprek. Controleer trefwoord en uitzondering. Wis daarna de bewaarde gesprekslijst. Controleer dat diagnostiek geen berichttekst bevat.
- [ ] Stel stille uren rond de huidige tijd in, test een afwijkende weekdag en controleer de pauzereden. Test Niet storen met de bijbehorende optie en controleer herstel na uitschakelen.
- [ ] Test energiebesparing, een accugrens rond het huidige percentage, aansluiten van de lader, niveau-indicatie en de ingestelde volgrens. Herstel je normale instellingen.
- [ ] Test met de app op de achtergrond, scherm uit en desgewenst scherm omlaag. Controleer oproep en privacy-indicatoren alleen als je die wilt gebruiken. Noteer vertraagde of gemiste signalen.
- [ ] Herstart de telefoon. Controleer dat instellingen blijven bestaan en dat de app geen verbinding aanneemt. Start de gekozen methode opnieuw en controleer herstel.
- [ ] Schakel op Home en via de tegel uit. Controleer dat alle leds doven en de sessie sluit. Gebruik bij achtergebleven licht met uitgeschakelde bediening Instellingen → Testen en diagnostiek → Leds opnieuw doven. Stop de test als dat niet helpt.

## Terugkoppeling

Vermeld per probleem de versie, APK-bron, Android-build, transport, tijdstip, instellingen, stappen, verwacht en werkelijk gedrag, lednummer en reproduceerbaarheid. Voeg eventueel geanonimiseerde leddiagnostiek en een afgeschermde schermafbeelding toe. Deel geen regelbestanden, contacten, berichten of sleutels.
