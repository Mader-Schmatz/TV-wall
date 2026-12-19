# Bildschirmschoner einrichten

TVWall bringt einen Bildschirmschoner mit (Android-`DreamService`). Er spielt alle Medien der
Bibliothek ab (ohne Medien den Beispiel-Loop), mit denselben Einstellungen wie der Player.
Jede Taste auf der Fernbedienung beendet ihn. In der App: Startseite › **Bildschirmschoner**.

## Android TV / Google TV (z. B. Sony)

1. TVWall › Bildschirmschoner › **Systemeinstellungen öffnen**.
2. Dort unter „Bildschirmschoner“ **TVWall** auswählen.
3. Fehlt TVWall in der Liste (manche Google-TV-Geräte zeigen nur eigene Schoner), hilft die
   einmalige Freischaltung unten.

## Fire TV (z. B. Fire TV Cube)

Fire OS hat kein Menü für fremde Bildschirmschoner. Mit einer einmaligen Freischaltung darf
TVWall sich selbst als Bildschirmschoner setzen. Ohne Freischaltung funktioniert alles andere.

1. Fernseher: Einstellungen › Mein Fire TV › Info. Den Gerätenamen markieren und 7-mal OK drücken.
2. Einstellungen › Mein Fire TV › Entwickleroptionen › **ADB-Debugging** an.
3. PC: [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) laden
   und entpacken. Im Ordner `platform-tools` in die Adresszeile `cmd` tippen, Enter.
4. `adb connect <IP-des-Fernsehers>` eingeben. Am TV die Debugging-Frage mit „Immer zulassen“ bestätigen.
5. `adb shell pm grant de.senpai234.tvwallapp android.permission.WRITE_SECURE_SETTINGS` eingeben.
6. In TVWall › Bildschirmschoner **TVWall als Bildschirmschoner setzen** wählen. Dort lässt sich
   jetzt auch die Startzeit einstellen und der vorherige Schoner wiederherstellen.

Die Befehle stehen mit der richtigen IP auch im Upload-Portal (am PC im Browser) unter
„Bildschirmschoner einrichten“ zum Kopieren. Die Freischaltung bleibt bei Updates erhalten,
nach einer Neuinstallation Schritt 4 und 5 wiederholen.

Technisch setzt die App `Settings.Secure.screensaver_components` und für die Startzeit
`Settings.System.screen_off_timeout`. Amazons Standard-Schoner ist
`com.amazon.bueller.photos/.daydream.ScreenSaverService`.

## Filter für den ganzen Fernseher

Dieselbe Freischaltung schaltet auch den **Filter für den ganzen Fire TV** frei
(Einstellungen › Filter für den ganzen Fire TV): eigene Helligkeit und Rotlicht über Home,
Apps und Menüs. Technisch ist das ein Bedienungshilfe-Dienst („TVWall Filter“), der nur eine
durchsichtige Fläche zeichnet und nichts vom Bildschirm liest. Die App trägt ihn selbst in
`Settings.Secure.enabled_accessibility_services` ein. Auf Android TV / Google TV geht es auch
ohne Freischaltung: Einstellungen › Bedienungshilfen › TVWall Filter.

Über fremden Apps kann Android nur eine durchsichtige Farbschicht legen, kein echtes Umfärben.
Der Filter wirkt deshalb wie dunkles Rotglas. Im Wallpaper selbst ist der Rotlichtfilter ein
echter Farbfilter (bei 100 % nur noch Rot).

## Noch am Gerät zu prüfen

- Ob Fire OS den Filter-Dienst über Netflix, Prime Video usw. und über den Systemmenüs zeigt.

- Ob die Fire-OS-Version des Cube fremde Schoner aus `screensaver_components` startet
  (ältere Berichte sind gemischt).
- Ob der Sony TVWall in seiner Bildschirmschoner-Liste zeigt.
- Speicher und Ruckeln bei 4K im Bildschirmschoner.
