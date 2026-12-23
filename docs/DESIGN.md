# PixeLight 0.2 · Ontwerp

## Visuele taal

De camerabalk en de acht lichtpunten zijn het herkenningspunt. Op Home volgt de illustratie het bekende toestelprofiel. De horizontale strip gebruikt de volgorde van de renderer. Die strip is een schematische index, geen nieuwe aanname over de fysieke geometrie. Controleer de positie vanaf led 1 bij de flitser op het toestel.

De Material 3-kleuren in `Theme.kt` combineren rustig blauw (#275B9F in licht en #ADC6FF in donker) met cyaan. Verzadigde RGB-kleuren horen bij de verlichting. Android kan het schema aan de achtergrond ontlenen. AMOLED gebruikt een zwarte basis met afzonderlijk herkenbare bedieningsvlakken. Systeem volgt de Android-dagstand.

## Bediening

- **Home** toont configuratie en rendererstatus apart. Favorieten openen een ontwerp in Effecten. De hoofdschakelaar draagt de bediening over.
- **Meldingen** groepeert op app, met zoekveld en filter. De regelvolgorde blijft behouden bij filteren. Dupliceren opent eerst een bewerkbaar concept.
- **Effecten** gebruikt een horizontale patroonkeuze, preview, voorwaardelijke instellingen en presets. De huidige keuze beweegt, de overige miniaturen tonen een stilstaand frame. Bij een groep kopieer je de kleur van het laagste geselecteerde nummer. De testknop benoemt echte leds en duur.
- **Automatisering** groepeert tijd, onderdrukking, toestelsignalen en camera- en microfoonindicatie.
- **Instellingen** bevat weergave, verbinding, toegangsrechten, tests, diagnostiek en projectinformatie. Beheer regelbestanden bij Meldingen en presets bij Effecten.

## Toegankelijkheid

De app gebruikt de Material-typografieschaal in sp, compacte schermtitels, afgeronde vlakken, knoppen met tekst en genummerde selectiechips. Bij grotere letters blijven de pictogrammen met toegankelijkheidslabels en de actieve schermtitel zichtbaar. Insets houden knoppen vrij van de systeemnavigatie. De bewegingsvoorkeur en de Android-animatiestand bepalen of voorbeelden bewegen. De echte hardwaretiming is daarvan onafhankelijk.
