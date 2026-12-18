# Software Engineering Dictionary — Android flashcard app

Native Android app (Java + Android SDK, walang WebView) na may 80 Software Engineering terms sa letter A, nakasulat sa Tagalog, may larawan bawat card mula sa Wikipedia.

- **APK:** `apk/SoftwareEngineeringDictionary.apk` (Android 5.0 pataas) — i-download sa phone at i-install (payagan ang "Install unknown apps").
- **Flashcards:** tap o "Baliktarin" para makita ang definition, paliwanag, halimbawa at main takeaway; swipe ← → para lumipat; "Alam ko na ✓" / "Ulitin pa"; Shuffle, Baliktad (definition muna), Hindi pa alam lang.
- **Quiz:** 4 na pagpipilian, score at streak; Larawan + halimbawa → Term, Definition → Term, o Term → Main takeaway.
- **Lahat:** lahat ng 80 terms na may larawan at search.
- Naka-save sa phone ang progress.

## Build

```
cd android
ANDROID_HOME=/path/to/android-sdk gradle assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
ANDROID_HOME=/path/to/android-sdk gradle testDebugUnitTest  # Robolectric test ng buong app
```

Ang data ay nasa `android/app/src/main/assets/cards.json`, ang mga larawan ay nasa `android/app/src/main/assets/img/`.
