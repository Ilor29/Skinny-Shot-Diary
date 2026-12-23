# Pendia – Aufgabenliste für 0.3.0 (v1)

Zweig: `pendia-0.3.0` · Ausgangspunkt: 0.2.0 (`4d4c6a3`) · Stand: 23.12.2026

| Nr. | Paket | Stand | Geprüft durch |
|---|---|---|---|
| 1 | Tests stabil, heutiges Verhalten abgesichert | fertig | drei grüne GitHub-Läufe, `CoreTest` |
| 2 | Datenverlust verhindern | fertig | `StorageTest`, Gerätetest |
| 3 | Import prüfen | fertig | `StorageTest`, echte Sicherung aus 0.2.0 |
| 4 | Erinnerung zuverlässig | fertig | `ReminderTest`, Gerätetest mit echtem Alarm und Neustart |
| 5 | Falsche Anzeigen beheben | fertig | `ScreenLogicTest` |
| 6 | PDF, Löschen, Export | fertig | `ReportTest`, Gerätetest mit echtem PDF |
| 7 | Einträge bearbeiten | fertig | `ScreenLogicTest`, Gerätetest |
| 8 | Position in Listen behalten | fertig | `ScreenLogicTest` |
| 9 | Fit für den Play Store (API 36, kleinere App) | fertig | Gerätetest auf Android 10 und 16. Klicktest auf einem echten Handy steht aus |
| 10 | Aufräumen | fertig | alle Tests |

## Vorschläge, nicht eingebaut

- Tipp auf die Erinnerung öffnet direkt „Spritze eintragen“
- Startseite und Erinnerung aufeinander abstimmen: Die Startseite zählt ab der letzten Spritze, die Erinnerung hält sich an den festen Wochentag
- „Sicherung einspielen“ schon bei der Einrichtung, z. B. auf einem neuen Handy
- Hinweis, wenn die letzte Sicherung lange her ist

## Offene Beobachtung

Im zweiten Lauf des Gerätetests kam auf Android 10 keine Erinnerung an, nachdem sich das System genau zur Erinnerungszeit neu gestartet hatte. In den folgenden Läufen mit gezieltem Neustart kam sie jedes Mal. Ursache nicht geklärt. Der Fall ist seitdem fester Teil des Gerätetests.
