# Sestavení Android Guardianu na Lubuntu (bez Android Studia)

Postup je pro slabší počítač. Android Studio je volitelné. Vše je zdarma.

## 1. JDK 17
```bash
sudo apt update
```
```bash
sudo apt install -y openjdk-17-jdk unzip git
```
```bash
java -version
```
Výstup musí ukázat verzi 17. Při více nainstalovaných verzích: `sudo update-alternatives --config java`.

## 2. Android SDK (jen příkazové nástroje)
```bash
mkdir -p ~/Android/Sdk/cmdline-tools && cd ~/Android/Sdk/cmdline-tools
```
Stáhni „Command line tools only“ pro Linux z https://developer.android.com/studio#command-tools a rozbal:
```bash
unzip ~/Stažené/commandlinetools-linux-*_latest.zip && mv cmdline-tools latest
```

## 3. Proměnné prostředí
Přidej na konec `~/.bashrc`:
```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools"
```
```bash
source ~/.bashrc
```

## 4. Balíčky SDK
```bash
sdkmanager --licenses
```
```bash
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

## 5. Sestavení
```bash
cd ~/android-guardian
```
```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
```
```bash
./gradlew assembleDebug
```
Výsledek: `app/build/outputs/apk/debug/app-debug.apk`. První běh stahuje Gradle a knihovny (~1 GB) a na slabém PC trvá 5–15 minut.

Pokud dochází paměť, sniž v `gradle.properties` hodnotu `-Xmx1536m` na `-Xmx1024m`.

## 6. Testy
```bash
./gradlew testDebugUnitTest
```
Zpráva: `app/build/reports/tests/testDebugUnitTest/index.html`.

## 7. Telefon přes USB
1. Telefon: Nastavení → O telefonu → 7× klepnout na „Číslo sestavení“.
2. Nastavení → Systém → Možnosti vývojáře → zapnout **Ladění USB**. Xiaomi navíc vyžaduje „Instalovat přes USB“ (s přihlášeným Mi účtem).
3. Připoj kabel a na telefonu povol otisk počítače.
```bash
adb devices
```
Pokud telefon hlásí `no permissions`:
```bash
sudo apt install -y android-sdk-platform-tools-common
```
Pak kabel odpoj a znovu připoj.

## 8. Instalace APK
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
Bez kabelu: zkopíruj APK do telefonu a otevři ho. Telefon se zeptá na povolení instalace z daného zdroje.

**Po instalaci vypni Ladění USB.** Guardian ho jinak správně nahlásí jako riziko.

## 9. Finální (podepsané) APK
Jednorázově vytvoř klíč (soubor uchovej mimo repozitář a zálohuj ho; bez něj nelze vydat aktualizaci):
```bash
keytool -genkeypair -v -keystore ~/guardian-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias guardian
```
Vytvoř `keystore.properties` v kořeni projektu (je v `.gitignore`):
```
storeFile=/home/UZIVATEL/guardian-release.jks
storePassword=...
keyAlias=guardian
keyPassword=...
```
```bash
./gradlew assembleRelease
```
Výsledek: `app/build/outputs/apk/release/app-release.apk`.

## 10. Aktualizace bez placených služeb
- Zvyš `versionCode` a `versionName` v `app/build.gradle.kts`.
- Podepiš **stejným klíčem** a nainstaluj přes starou verzi (`adb install -r`). Data zůstanou.
- Distribuce zdarma: GitHub Releases (soubor APK) nebo vlastní repozitář F-Droid. Od verze 0.3.0 aplikace umí zkontrolovat aktualizaci (soubor `download/version.json`). Při každém vydání proto aktualizuj `download/AndroidGuardian.apk` i `download/version.json` (versionCode musí odpovídat `app/build.gradle.kts`).

## Volitelně: Android Studio
Stáhni z developer.android.com/studio, rozbal do `~/android-studio` a spusť `bin/studio.sh`. Otevři složku projektu. Na 4 GB RAM to doporučuji jen bez emulátoru.

## Emulátor (jen s KVM a ≥ 8 GB RAM)
```bash
sdkmanager "emulator" "system-images;android-26;default;x86_64"
```
```bash
avdmanager create avd -n api26 -k "system-images;android-26;default;x86_64"
```
```bash
$ANDROID_HOME/emulator/emulator -avd api26
```
