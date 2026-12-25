# PixeLight 0.3 · Ontwerp

## Visuele taal

De camerabalk en de acht lichtpunten zijn het herkenningspunt. Op Home volgt de illustratie het bekende toestelprofiel. De horizontale strip gebruikt de volgorde van de renderer. Die strip is een schematische index, geen nieuwe aanname over de fysieke geometrie. Controleer de positie vanaf led 1 bij de flitser op het toestel.

De Material 3-kleuren in `Theme.kt` combineren rustig blauw (#275B9F in licht en #ADC6FF in donker) met cyaan. Verzadigde RGB-kleuren horen bij de verlichting. Android kan het schema aan de achtergrond ontlenen. AMOLED gebruikt een zwarte basis met afzonderlijk herkenbare bedieningsvlakken. Systeem volgt de Android-dagstand.

## Bediening

- **Home** scheidt de ledvoorvertoning van de verbinding en actieve sessie. Favorieten openen een ontwerp in Effecten. Alle effecten opent de kiezer.
- **Regels** groepeert per app. Zoeken en filters veranderen de volgorde niet. Tik om te bewerken. Houd een regel ingedrukt en sleep binnen dezelfde app, of kies de richting in het menu. In dat menu staan ook testen, dupliceren en verwijderen. Import en export staan bij de zoekbalk.
- De schermvullende editor houdt de voorbeeldstrook en de testknop in beeld. Op een laag scherm schuift het voorbeeld mee. Een test slaat het concept niet op. Bij teruggaan met wijzigingen kun je bewaren of verwerpen.
- **Effecten** deelt de effectkiezer, de kleurbediening en het voorvertoningsmodel met de regeleditor. Het raster toont patronen en favorieten. Met de ster wijzig je favorieten. De kiezer biedt geschikte presets als extra bron. Tik op een kleur voor tint, verzadiging, intensiteit, HEX en RGB.
- **Automatisering** groepeert tijd, onderdrukking, toestelsignalen en camera- en microfoonindicatie.
- **Instellingen** opent afzonderlijke schermen voor uiterlijk, taal, standaardwaarden, verbinding en rechten, geavanceerde opties, diagnostiek en projectinformatie.

## Toegankelijkheid

De app gebruikt de Material-typografieschaal in sp, compacte schermtitels, afgeronde vlakken, knoppen met tekst en genummerde selectiechips. Bij grotere letters blijven de pictogrammen met toegankelijkheidslabels en de actieve schermtitel zichtbaar. Insets houden knoppen vrij van de systeemnavigatie. De bewegingsvoorkeur en de Android-animatiestand bepalen of voorbeelden bewegen. De echte hardwaretiming is daarvan onafhankelijk.
