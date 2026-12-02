# TiltFold Privacy

**Il filtro privacy che segue l'inclinazione del telefono.**

TiltFold Privacy è un'app Android che disegna un overlay a schermo intero e lo modella in base a come tieni il telefono. Quando inclini lo schermo, la parte che si allontana da te viene oscurata: un effetto *privacy screen* dinamico, senza pellicole e senza modificare le altre app.

[![Release](https://img.shields.io/github/v/release/realeo1704-a11y/PrivacyDuo?style=flat-square&color=70e7c3)](https://github.com/realeo1704-a11y/PrivacyDuo/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-70e7c3?style=flat-square)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)

<p align="center">
  <img src="screenshots/release-active.png" width="270" alt="Interfaccia di TiltFold Privacy">
</p>

- [Funzioni](#funzioni)
- [Screenshot](#screenshot)
- [Installazione](#installazione)
- [Come si usa](#come-si-usa)
- [Come funziona](#come-funziona)
- [Compilazione](#compilazione)
- [Limiti noti](#limiti-noti)
- [Privacy e permessi](#privacy-e-permessi)
- [Licenza](#licenza)

## Funzioni

- **Due modalità selezionabili**
  - **Privacy nera** — un gradiente direzionale avanza dal bordo verso cui inclini lo schermo. La zona morta resta trasparente; con i valori predefiniti il nero arriva al massimo a 45°.
  - **Piegatura Fold/Duo** — una cerniera simulata al centro dello schermo (verticale in portrait, orizzontale in landscape), con riflesso speculare dinamico, ombra profonda a più stop e oscuramento progressivo della sola metà inclinata.
- **Calibrazione della posizione neutra** — tieni il telefono come lo usi di solito e premi *Calibra posizione attuale*: l'orientamento attuale diventa lo zero.
- **Zona morta regolabile** da 5° a 25°: l'inclinazione neutra tollerata prima che il filtro inizi a scurire.
- **Sensibilità regolabile** dal 50% al 200%: decide quanto rapidamente il filtro raggiunge il massimo.
- **Overlay a schermo intero**, sopra le app, non toccabile e non focalizzabile: i tocchi continuano ad arrivare all'app sottostante.
- **Servizio in primo piano** con notifica persistente e azioni **Ricalibra** e **Stop**.
- **Tile nelle Impostazioni rapide** per attivare o disattivare il filtro con un tocco.
- **Nessuna rete, nessun tracciamento**: l'app non dichiara il permesso `INTERNET` e non raccoglie dati.
- **Interfaccia Jetpack Compose / Material 3** in italiano, con anteprima delle due modalità.

## Screenshot

| Privacy nera · 25° | Piegatura Fold/Duo · 35° |
| :---: | :---: |
| <img src="screenshots/overlay-black-25.png" width="300" alt="Privacy nera a 25 gradi"> | <img src="screenshots/overlay-fold-35.png" width="300" alt="Piegatura Fold/Duo a 35 gradi"> |

<p align="center">
  <img src="screenshots/overlay-fold-landscape.png" width="100%" alt="Piegatura Fold/Duo in orizzontale">
</p>

| Oscuramento massimo · 45° | Notifica con Ricalibra e Stop |
| :---: | :---: |
| <img src="screenshots/overlay-black-45-dual.png" width="280" alt="Oscuramento massimo a 45 gradi"> | <img src="screenshots/shade-expanded.png" width="280" alt="Notifica persistente con le azioni Ricalibra e Stop"> |

> Gli screenshot sono stati realizzati su un emulatore Android 14. Su un telefono reale l'effetto segue l'inclinazione effettiva.

## Installazione

1. Scarica l'APK dalla [pagina delle release](https://github.com/realeo1704-a11y/PrivacyDuo/releases/latest) oppure direttamente:
   **[TiltFoldPrivacy-1.0.0.apk](https://github.com/realeo1704-a11y/PrivacyDuo/releases/latest/download/TiltFoldPrivacy-1.0.0.apk)**
2. Apri il file sul telefono e consenti l'installazione da questa sorgente, se richiesto.
3. Apri **TiltFold Privacy** e premi **Attiva protezione**.
4. Concedi **Visualizza sopra altre app** nella schermata di sistema che l'app apre.
5. Su Android 13+ accetta le notifiche, così vedrai la notifica con **Ricalibra** e **Stop**.
6. Tieni il telefono nella posizione in cui lo usi di solito e premi **Calibra posizione attuale**.
7. Inclina lo schermo verso destra o sinistra: il filtro segue l'inclinazione.

**Requisiti:** Android 8.0 o successivo (API 26+), sensore di rotazione (`TYPE_ROTATION_VECTOR`). L'APK è firmato e non richiede root.

## Come si usa

- **Attiva protezione / Disattiva protezione** avvia o ferma il servizio. Se non esiste ancora una calibrazione, il primo orientamento valido viene salvato come neutro; altrimenti viene usata l'ultima calibrazione salvata.
- **Calibra posizione attuale** imposta come neutro l'orientamento del momento. Usala quando cambi posizione, ad esempio da sdraiato a seduto.
- **Angolo morto** (5°–25°) è l'inclinazione che viene ignorata. Con 10° il filtro inizia a scurire dopo 10° di rotazione rispetto al neutro.
- **Sensibilità** (50%–200%) cambia la rapidità con cui il filtro raggiunge il massimo. Con i valori predefiniti (zona morta 10°, sensibilità 100%) il massimo arriva a 45°. Aumentando la sensibilità arriva prima; diminuendola, dopo.
- **Modalità effetto** passa da *Privacy nera* a *Piegatura Fold/Duo*. La scelta è immediata e viene salvata.
- **Tile Impostazioni rapide**: apri il pannello, tocca l'icona della matita, aggiungi **TiltFold Privacy** e usa la tile per accendere o spegnere il filtro. Se manca il permesso overlay, la tile apre l'app.
- **Notifica persistente**: **Ricalibra** riallinea il neutro senza aprire l'app; **Stop** ferma il servizio e rimuove l'overlay.

Il valore di inclinazione usato è quello **orizzontale** rispetto alla posizione calibrata: non è il pitch del telefono. Inclina il dispositivo come per mostrare lo schermo a qualcuno alla tua destra o alla tua sinistra.

## Come funziona

1. **Sensore.** `TiltSensorController` registra `Sensor.TYPE_ROTATION_VECTOR` con `SENSOR_DELAY_GAME`. Il quaternione di rotazione viene filtrato con uno slerp a bassa frequenza (costante di tempo 0,07 s) per eliminare il rumore senza introdurre ritardo percepibile.
2. **Calibrazione.** Se non esiste una calibrazione utilizzabile, il primo orientamento valido viene salvato come neutro. Quando premi *Calibra*, il quaternione corrente sostituisce il neutro. `TiltMath` calcola la normale dello schermo nel sistema di riferimento del sensore, la proietta sul piano orizzontale e ricava l'angolo con segno: positivo quando lo schermo ruota verso destra dell'utente.
3. **Servizio.** `PrivacyOverlayService` è un foreground service di tipo `specialUse`. Crea una finestra `TYPE_APPLICATION_OVERLAY` a schermo intero con `FLAG_NOT_TOUCHABLE`, `FLAG_NOT_FOCUSABLE`, `FLAG_LAYOUT_IN_SCREEN` e `FLAG_LAYOUT_NO_LIMITS`, formato `TRANSLUCENT`; la finestra copre l'intera area dello schermo, comprese le zone di status bar e navigation bar, mentre le icone di sistema restano disegnate sopra.
4. **Rendering.** `PrivacyOverlayView` disegna con `Canvas` e `LinearGradient`/`Shader` nativi. I gradienti sono calcolati una volta per dimensione e riutilizzati; `onDraw` non alloca oggetti. L'animazione usa `postInvalidateOnAnimation()` per agganciarsi al refresh dello schermo (60/120 Hz) e uno smoothing esponenziale separato (0,055 s) per il valore mostrato.
5. **Privacy nera.** L'angolo effettivo viene normalizzato nella zona morta e nella sensibilità; un `smoothstep` controlla l'avanzamento del gradiente dal bordo inclinato. Un velo cubico a schermo intero porta il layer al massimo dell'oscuramento (su Android 12+ i due layer insieme arrivano a circa il 96%).
6. **Piegatura Fold/Duo.** La tela viene ruotata di 90° in landscape, così la cerniera resta perpendicolare all'asse di inclinazione. Il riflesso speculare si sposta di poco con l'angolo; l'ombra della cerniera usa più stop per simulare la profondità; solo la metà inclinata viene scurita progressivamente.
7. **Doppio layer su Android 12+.** Vedi [Limiti noti](#limiti-noti): due finestre identiche e sincronizzate compensano il limite di opacità imposto dal sistema.

```text
MainActivity (Compose) ──> AppPreferences (StateFlow)
        │
        ├──> PrivacyOverlayService ──> TiltSensorController ──> TiltMath
        │                                  │
        │                                  └──> PrivacyOverlayView (Canvas)
        │
        └──> PrivacyTileService (Quick Settings)
```

## Compilazione

### Requisiti

- Android Studio con JDK 17 (il JBR incluso in Android Studio va bene).
- Android SDK 35 installato.
- Gradle wrapper incluso nel repository (Gradle 8.11.1, AGP 8.7.3, Kotlin 2.0.21).

### Debug

```bash
# Linux / macOS
./gradlew :app:assembleDebug :app:testDebugUnitTest

# Windows
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

L'APK di debug viene creato in `app/build/outputs/apk/debug/app-debug.apk`. I test unitari coprono `TiltMath` (calibrazione, segno, zona morta, sensibilità).

Crea `local.properties` nella radice (Android Studio lo genera automaticamente) con il percorso dell'SDK:

```properties
sdk.dir=/percorso/Android/Sdk
```

`local.properties` è ignorato da Git e non va committato.

### Release firmata

Crea un keystore **fuori dal repository** e un file `keystore.properties` nella radice (anch'esso ignorato da Git):

```properties
storeFile=/percorso/assoluto/release.jks
storePassword=la-tua-password
keyAlias=tiltfold
keyPassword=la-tua-password
```

Poi esegui:

```bash
./gradlew :app:assembleRelease
```

L'APK firmato e minificato viene creato in `app/build/outputs/apk/release/app-release.apk`. Se `keystore.properties` non esiste, la build di release usa la firma di debug: è installabile, ma non va distribuita.

### Struttura del progetto

```text
app/src/main/java/com/tiltfold/privacy/
├── MainActivity.kt
├── TiltFoldApp.kt
├── data/AppPreferences.kt
├── model/OverlayMode.kt
├── overlay/PrivacyOverlayService.kt
├── overlay/PrivacyOverlayView.kt
├── sensor/TiltMath.kt
├── sensor/TiltSensorController.kt
├── tile/PrivacyTileService.kt
└── ui/
    ├── PrivacyHomeScreen.kt
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
app/src/test/java/com/tiltfold/privacy/sensor/TiltMathTest.kt
```

## Limiti noti

### Opacità su Android 12+

Android 12+ limita l'opacità di una finestra di overlay non toccabile a **0,80**. TiltFold Privacy crea quindi **due layer identici e sincronizzati** su Android 12+: l'opacità combinata è `1 - 0,2² = 0,96`, cioè circa il 96%. Su Android 8–11 è sufficiente un solo layer e l'oscuramento è pieno.

Il risultato è volutamente un compromesso: su Android 12+ può restare una traccia minima (circa 4%) del contenuto al massimo dell'oscuramento. Non è un difetto dell'app, ma un limite di sicurezza introdotto dal sistema per evitare overlay invisibili che intercettano i tocchi.

### Altri limiti

- **Barre di sistema.** Le icone di status bar e navigation bar sono disegnate dal sistema sopra l'overlay: lo sfondo viene coperto, le icone no.
- **Gestione batteria degli OEM.** Alcuni produttori terminano i servizi in background in modo aggressivo. Se il filtro si ferma, escludi l'app dall'ottimizzazione della batteria nelle impostazioni del telefono.
- **Sensore richiesto.** Serve un sensore di rotazione. Se manca, l'app lo segnala e non avvia il filtro.
- **Emulatore.** L'emulatore non riproduce bene i movimenti reali; per provare l'effetto usa un telefono fisico.
- **Screenshot e registrazioni.** L'app non impede a terzi di fare screenshot o registrazioni dello schermo: è un filtro visivo per chi guarda da un lato, non un sistema DRM.
- **Non è una pellicola privacy.** Riduce la visibilità laterale, non la elimina al 100%: l'angolo di visione e la luminosità dello schermo influenzano il risultato.
- **Sensibilità e 45°.** L'indicazione "45°" vale con zona morta 10° e sensibilità 100%. Modificando i due parametri cambia l'angolo in cui il filtro raggiunge il massimo.

## Privacy e permessi

| Permesso | Perché |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | Disegnare l'overlay sopra le altre app. Va concesso manualmente dalle impostazioni di sistema. |
| `FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_SPECIAL_USE` | Mantenere attivo il filtro con una notifica persistente. |
| `POST_NOTIFICATIONS` | Mostrare la notifica con **Ricalibra** e **Stop** su Android 13+. Se viene negato, il filtro funziona ma la notifica può essere nascosta dal sistema. |

L'app **non dichiara** `INTERNET`, non usa analytics, non carica librerie pubblicitarie e non salva immagini dello schermo. Le preferenze (modalità, zona morta, sensibilità, calibrazione) restano in `SharedPreferences` sul dispositivo e vengono cancellate disinstallando l'app.

## Licenza

Distribuito con licenza **MIT**. Vedi [LICENSE](LICENSE).

---

**Repository:** [github.com/realeo1704-a11y/PrivacyDuo](https://github.com/realeo1704-a11y/PrivacyDuo) · **Release:** [v1.0.0](https://github.com/realeo1704-a11y/PrivacyDuo/releases/tag/v1.0.0)

TiltFold Privacy è un progetto indipendente. Android è un marchio di Google LLC.
