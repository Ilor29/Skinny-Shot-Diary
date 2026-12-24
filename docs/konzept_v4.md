# Pendia – Konzept v4

Stand: 24.12.2026 · Version 4 · beschreibt App-Version 0.4.0

**Store-Name:** Pendia – GLP-1 Tagebuch / Pendia – GLP-1 Diary
**Kurzbeschreibung (Store, max. 80 Zeichen):** Abnehmspritze & Diabetes: Dosis, Stellen, Gewicht & Nebenwirkungen – ohne Konto.
**Plattform:** nur Android (APK), Sprachen Deutsch und Englisch

## Wofür

Ein Tagebuch für alle, die eine GLP-1-Spritze nutzen, egal ob wegen Typ-2-Diabetes oder Übergewicht. Unterstützte Wirkstoffe sind Semaglutid, Tirzepatid, Dulaglutid und Liraglutid. Für weitere Medikamente gibt es ein freies Feld.

## Grundsätze

1. **Kein Konto, keine Cloud.** Alle Daten bleiben auf dem Handy.
2. **Kostenloser Kern, der kostenlos bleibt.** Kein Abo.
3. **Kein Medizinprodukt.** Die App protokolliert, erinnert und informiert. Sie rechnet keine Dosis aus und empfiehlt keine.
4. **Keine Markennamen im App-Namen und im Store-Text.** In der App stehen sie nur als Auswahl im Tagebuch.
5. **Jede Info mit Quelle und Stand-Datum.**

## Funktionen

| Bereich | Inhalt |
|---|---|
| Einrichtung | Medikament auswählen, Spritztag, Startdatum der ersten Spritze (auch rückwirkend), optional Diabetes-Modus |
| Spritze eintragen | Datum und Uhrzeit, Dosis (frei oder aus der Liste der zugelassenen Stärken), Injektionsstelle auf der Körperkarte, Notiz. Nach einem Wechsel schlägt die App das Medikament vor, das am gewählten Tag dran war |
| Einträge bearbeiten | jede Eintragsart über den Stift im Tagebuch |
| Injektionsstellen | Körperkarte mit 8 Feldern, zeigt die zuletzt genutzten Stellen. Rein informativ: „zuletzt hier“ |
| Erinnerungen | Wochentag und Uhrzeit, bei täglichen Spritzen nur Uhrzeit. War das Handy aus, kommt die Erinnerung nach (wöchentlich bis 3 Tage, täglich bis 12 Stunden). Ist die Spritze schon eingetragen, kommt keine. Blockiert Android die Benachrichtigungen, zeigt die App das. Antippen öffnet das Formular. Startseite und Erinnerung halten sich an denselben festen Spritztag, Regel in `docs/aufgaben_v2.md` |
| Medikamentenwechsel | mehrere Medikamente mit Verlauf, z. B. erst Ozempic, dann Mounjaro |
| Körper | Gewicht, Bauchumfang, Verlaufskurve |
| Nebenwirkungen | Übelkeit, Verstopfung, Durchfall usw. mit Stärke 1–3 und Notiz |
| Diabetes-Modus | Blutzucker, HbA1c, Feld „Unterzucker gehabt?“, Hinweistext bei Kombination mit Insulin oder Sulfonylharnstoffen |
| Vorrat und Lagerung | Pen geöffnet am …, ungekühlt seit …, Haltbarkeit laut Packungsbeilage selbst eintragen. Die Startseite zeigt, wie lange der Pen offen ist |
| Wissen | FAQ und Tipps (siehe unten), Notfall-Warnzeichen, Quellenlinks |
| Bericht | PDF für die Arztpraxis: Dosen, Gewicht, Nebenwirkungen, ggf. Blutzucker |
| Sicherung | Export und Import als Datei (JSON) mit Prüfung vor dem Import, auch schon bei der Einrichtung. Hinweis auf der Startseite, wenn nach 30 Tagen Neues ungesichert ist. Daten vollständig löschbar |
| Sprache | Deutsch und Englisch, folgt der Systemsprache, umstellbar |

## Bewusst nicht enthalten

- Dosisrechner oder Hinweis „jetzt erhöhen“
- Rechner für vergessene Dosis (nur der Fachinfo-Text plus „frag deine Ärztin oder deinen Arzt“)
- Cloud-Sync, Konto, Werbung, Tracking
- Kalorienzähler, KI-Coach

## FAQ und Tipps (Version 1)

1. Was tun bei vergessener Dosis? (je Wirkstoff laut Fachinformation)
2. Wie steigert sich die Dosis normalerweise? (Info-Tabelle, keine Empfehlung)
3. Wie lagere ich den Pen, auch auf Reisen?
4. Injektionsstellen wechseln: warum und wie?
5. Übelkeit, Verstopfung, Durchfall: was hilft im Alltag?
6. Genug trinken: warum das wichtig ist
7. Eiweiß und Muskeln: allgemeiner Hinweis, Ernährungsberatung fragen
8. Pille und Mounjaro: was die Behörden sagen
9. Schwangerschaft und Kinderwunsch
10. OP oder Narkose geplant: vorher Bescheid sagen
11. Unterzucker zusammen mit Insulin oder Sulfonylharnstoffen
12. Warnzeichen: wann sofort zum Arzt (Pankreatitis, Gallenblase, Sehstörungen)
13. Fälschungen erkennen: nur in der Apotheke kaufen
14. Wer zahlt? Kasse bei Diabetes, Selbstzahlung bei Adipositas
15. Was die App kann und was nicht (Hinweis „ersetzt keine ärztliche Beratung“)

Noch offen, vor Veröffentlichung prüfen: Alkohol, Absetzen und Jojo-Effekt, aktuelle Preise.

## Technik

- Kotlin, Jetpack Compose, Material 3
- Speicherung als eine JSON-Datei im privaten App-Speicher (atomar geschrieben), dazu eine Zweitschrift. Eine beschädigte Datei wird aufgehoben und nie überschrieben. Statt Room, weil die Datenmenge klein ist und Export/Import so direkt möglich sind
- AlarmManager (nicht exakt, ohne Sonderberechtigung) für Erinnerungen, neu geplant nach Neustart und Zeitumstellung
- Android 8.0+ (API 26), Ziel Android 16 (API 36)
- Android-Cloud-Backup **aus** (`allowBackup=false`), damit keine Gesundheitsdaten unbemerkt hochgeladen werden
- Keine Internet-Berechtigung nötig
- APK-Build über GitHub Actions bei jedem Push (Test-APK)
- Tests mit Robolectric (`app/src/test`), dazu ein Gerätetest im Emulator auf GitHub (`tools/geraetetest.py`)
- Release-Version mit R8 verkleinert

## Bildschirme

1. Einrichtung (3 Schritte)
2. Start: nächste Spritze, letzte Stelle, Gewichtstrend
3. Tagebuch (Liste)
4. Neuer Eintrag
5. Verlauf (Kurven)
6. Wissen (FAQ und Tipps)
7. Einstellungen (Sprache, Erinnerungen, Sicherung, Löschen, Datenschutz)

## Gestaltung und Icon

- ruhig, freundlich, medizinisch, aber nicht klinisch kalt
- Farben: Salbei als Hauptfarbe, Koralle als Akzent, siehe `docs/design_v1.md`
- Icon: „p“ mit Pen als Stamm und Tropfen. Keine Nadel, keine Hersteller-Farben

## Vor dem Release

- Markenrecherche „Pendia“ (USPTO, EUIPO, DPMA)
- Datenschutzerklärung
- FAQ-Texte fachlich gegenlesen lassen (Ärztin/Arzt oder Apotheke)
- Google Play: Health-Apps-Deklaration, Kategorie Medizin

## Änderungen gegenüber v3

- Neu in 0.4.0: Erinnerung öffnet das Formular, gemeinsamer Spritztag für Startseite und Erinnerung, Einspielen bei der Einrichtung, Sicherungshinweis
