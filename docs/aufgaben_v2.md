# Pendia – Aufgabenliste für 0.4.0 (v2)

Zweig: `pendia-0.4.0` · Ausgangspunkt: 0.3.0 (`d04b93b`) · Stand: 24.12.2026 · Vorgänger: [v1](aufgaben_v1.md)

| Nr. | Vorschlag aus v1 | Stand | Geprüft durch |
|---|---|---|---|
| 1 | Antippen der Erinnerung öffnet „Spritze eintragen“ | fertig | `ReminderTest`, `BackupUiTest`, Gerätetest |
| 2 | Startseite und Erinnerung rechnen gleich (`Schedule.kt`) | fertig | `ReminderTest` |
| 3 | Sicherung bei der Einrichtung einspielen | fertig | `BackupUiTest`, Gerätetest mit echtem Dateidialog |
| 4 | Hinweis bei alter oder fehlender Sicherung | fertig | `StorageTest`, `BackupUiTest` |

## Regel für den Spritztag (Nr. 2)

Gilt bei wöchentlichen Spritzen mit eingeschalteter Erinnerung. Ohne Erinnerung gibt es keinen festen Tag, dann zählt wie bisher der Abstand ab der letzten Spritze.

| Letzte Spritze | Nächster Spritztag |
|---|---|
| am Spritztag oder bis 4 Tage danach | der nächste feste Tag |
| 5 oder 6 Tage danach | der feste Tag eine Woche später, damit mindestens 3 Tage dazwischenliegen |
| bis 3 Tage vor dem Spritztag, wenn die Woche schon versorgt war | zählt als vorgezogen, also der feste Tag eine Woche später |

Die Regel folgt dem FAQ-Eintrag „Spritze vergessen“. Sie sollte zusammen mit den FAQ-Texten fachlich gegengelesen werden.
