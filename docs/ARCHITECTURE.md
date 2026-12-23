# Architectuur

De Compose-schermen in `app/src/main` gebruiken `Store` voor voorkeuren, regels, apparaatstatus en de gewenste lichtstaat. De notification listener filtert en selecteert lokale regels. De voorraad instellingen staat in de Android-appsandbox onder `nl.linkedtoday.pixellight`.

`Bridge` serialiseert de lichtstaat. Het ADB-transport wisselt status en opdrachten uit via JSON in de app-specifieke externe map. Shizuku maakt een Binder-verbinding met `HiLightUserService` via de eigen AIDL-interface. Dezelfde Java-renderer in `core/src` wordt meegestuurd in de APK. Optionele upstream-rootondersteuning gebruikt dezelfde file bridge en is voor de alpha niet op een toestel getest.

`Engine` bouwt frames. `LightsBackend` gebruikt Android LightsService en houdt een sessie alleen zolang nodig voor aansturing of gecontroleerde cleanup. `SafetyGuard` begrenst de inschakelduur en bouwt helderheid bij langdurig gebruik af. Darkness, time-outs en sessievrijgave blijven onderdeel van de bestaande renderer. Status en expliciete LED-diagnostiek beschrijven de software- en frameworkstatus.

De pakketnaam, Shizuku-authority, service, AIDL-namespace, helper-entrypoint, logbestanden en bridge zijn eigen aan PixeLight. De gedeelde lock `hilight-renderer.lock` blijft de uitsluiting voor ADB/root van beide apps verzorgen. De PixeLight-helpers weigeren bij opstarten een herkenbaar, zichtbaar upstreamproces. De controle stuurt daar geen signalen naartoe. Gebruik één controller tegelijk op een toestel. Upstream Shizuku gebruikt de gedeelde lock niet. Proceszichtbaarheid, gelijktijdige starts en verschillende upstreamvarianten vereisen fysieke verificatie.

Zie [privacy](PRIVACY.md) voor de datastromen en [audit](AUDIT.md) voor de oorspronkelijke implementatie.
