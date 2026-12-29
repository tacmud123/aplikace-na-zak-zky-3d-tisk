# Zakázky 3D

Aplikace pro Android (8.0+) na evidenci zakázek 3D tisku: odkazy na modely, termíny, připomínky a kalkulačka ceny.

- Sestavení: `./gradlew :app:assembleRelease` (JDK 17+, Android SDK 36)
- Testy: `./gradlew :app:testDebugUnitTest`, snímky obrazovek se uloží do `app/build/screens`
- Data: `data.json` v soukromém úložišti aplikace, záloha a obnova v Nastavení

Podpisový klíč v repozitáři není. Pro podepsané APK vlož do kořene projektu složku `keystore/`
a soubor `keystore.properties` (oba jsou v `.gitignore`). Bez stejného klíče nejde nainstalovaná
aplikace aktualizovat, proto ho zálohuj a nikdy ho nenahrávej na GitHub.

## Výpočet ceny

    materiál + elektřina + opotřebení   (na kus × počet kusů)
    + rezerva na nepovedené tisky       (% z předchozího)
    + práce + další náklady             (za celou zakázku)
    = náklady × (1 + přirážka), zaokrouhleno nahoru

Písmo Manrope je pod licencí SIL Open Font License 1.1, viz `licenses/Manrope-OFL.txt`.
