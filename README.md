# Pendia – GLP-1 Tagebuch

Android-App (APK) für Menschen, die eine GLP-1-Spritze nutzen (Typ-2-Diabetes oder Übergewicht). Deutsch und Englisch, ohne Konto, alle Daten bleiben auf dem Handy.

- [Marktrecherche v1](docs/recherche_v1.md)
- [Konzept v4](docs/konzept_v4.md) (aktuell), [v3](docs/konzept_v3.md), [v2](docs/konzept_v2.md), [v1](docs/konzept_v1.md)
- Aufgabenlisten: [0.4.0](docs/aufgaben_v2.md), [0.3.0](docs/aufgaben_v1.md)
- [Screenshots](docs/screenshots/)
- [Icon-Entwürfe](docs/icon/)
- [Signierte Version bauen v1](docs/release_anleitung_v1.md)
- [Datenschutzerklärung, Entwurf v2](docs/datenschutz_v2.md) (aktuell), [v1](docs/datenschutz_v1.md)
- [Design v1 (Salbei)](docs/design_v1.md)

## APK holen

1. GitHub → **Actions** → „APK bauen“ → letzten Lauf öffnen
2. Unten unter **Artifacts** `pendia-apk` herunterladen und entpacken
3. `pendia-debug.apk` aufs Handy kopieren und öffnen („Installation aus unbekannten Quellen“ erlauben)

Das ist eine Test-APK. Bei jedem Build laufen auch die Tests, die Screenshots liegen unter Artifacts als `pendia-screenshots`.

Für den Play Store: Actions → „Release bauen (signiert)“. Vorher einmal den Schlüssel anlegen, siehe [Anleitung](docs/release_anleitung_v1.md).

## Tests

- **Schnell, ohne Gerät:** `app/src/test`, läuft bei jedem Push.
- **Auf echtem Android:** „Gerätetest (Emulator)“ bedient die Release-Version auf Android 10 und 16: Einrichtung, Alarm, PDF, Wiederherstellung, Löschen. Bilder und PDF liegen unter Artifacts.
- `app/src/test/resources/sicherung_0.2.0.json` ist eine echte alte Sicherung. Sie muss immer lesbar bleiben.

## Lokal bauen

```
./gradlew assembleDebug        # APK nach app/build/outputs/apk/debug
./gradlew testDebugUnitTest    # Tests, Screenshots nach app/build/screens
```

Hinweis: Pendia ersetzt keine ärztliche Beratung.
