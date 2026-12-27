# Designvorschlag: JSON-Import als Ausgabe-Vorschläge mit Freigabe

Ein Scheduler liest JSON-Dateien von einem Host-Laufwerk und speichert sie als Vorschläge in einer separaten Tabelle. Der Benutzer prüft die Vorschläge in einem eigenen UI und genehmigt sie für die definitive Verbuchung in `ausgabe`.

Der Vorschlag hält sich an die bestehende Struktur in `modules/finanzen` (`application/domain|service|port`, `adapter/in|out`). Er passt zur jetzigen Ausgabe-Logik und zum Betrieb in Docker.

## 1. Überblick

```
                 ┌──────────────── adapter/in ───────────────┐
                 │                                           │
  @Scheduled ──► │ AusgabeVorschlagImportScheduler           │
  (cron)         │        │                                  │
                 │        ▼                                  │
  Angular UI ──► │ AusgabeVorschlagController (REST)         │
                 └────────┬──────────────────────────────────┘
                          │  port/in
                          ▼
        ┌─────────────── application ────────────────────────┐
        │ AusgabeVorschlagImportService                      │
        │   ├─► ImportDokumentVerarbeiter (Transaktion/Datei)│
        │   └─► AusgabeVorschlagZuordner (Regeltabelle)      │
        │ AusgabeVorschlagService ──► AusgabeServicePort ────┼──► bestehende Verbuchung
        │ AusgabeVorschlagBo (Status, Regeln)                │    (inkl. AusgabeCreatedEvent
        └────────┬───────────────────────────┬───────────────┘     → steuern-Consumer)
                 │ port/out                  │ port/out
                 ▼                           ▼
   AusgabeVorschlagQuellePort      AusgabeVorschlagPersistencePort
                 │                           │
   ┌─────────────▼─────────┐     ┌───────────▼──────────────┐
   │ AusgabeVorschlagJson- │     │ AusgabeVorschlag-        │
   │ ImportAdapter         │     │ PersistenceAdapter (JPA) │
   └─────────────┬─────────┘     └───────────┬──────────────┘
                 ▼                           ▼
   Host-Laufwerk (Bind-Mount)      Tabellen ausgabe_vorschlag
                                   und ausgabe_vorschlag_regel
```

Grundidee: Der Scheduler ist **ein treibender Adapter wie der REST-Controller**. Er ruft nur einen In-Port auf und enthält selbst keine Logik. Das Dateisystem ist **ein getriebener Adapter wie die Datenbank**. Der Service weiss nicht, dass die Daten aus JSON-Dateien kommen.

## 2. Pakete und Klassen

```
modules/finanzen/
├── application/
│   ├── domain/
│   │   ├── AusgabeVorschlagBo.java          // Daten + Status + Regeln
│   │   ├── AusgabeVorschlagStatusBo.java    // OFFEN, GENEHMIGT, ABGELEHNT
│   │   ├── AusgabeVorschlagRegelBo.java     // Zuordnung Freitext → Kategorie/Person
│   │   └── ImportResultatBo.java            // importiert, uebersprungen, fehlerhaft
│   ├── port/in/
│   │   ├── AusgabeVorschlagImportPort.java  // ImportResultatBo importieren()
│   │   └── AusgabeVorschlagServicePort.java // lesen, korrigieren, genehmigen, ablehnen
│   ├── port/out/
│   │   ├── fileimport/AusgabeVorschlagQuellePort.java + ImportDokument.java (record)
│   │   ├── persistence/AusgabeVorschlagPersistencePort.java
│   │   └── persistence/AusgabeVorschlagRegelPersistencePort.java
│   └── service/
│       ├── AusgabeVorschlagImportService.java   // Ablauf über alle Dateien, Sperre
│       ├── ImportDokumentVerarbeiter.java       // eine Datei = eine Transaktion
│       ├── AusgabeVorschlagZuordner.java        // Freitext → Kategorie/Zahlender
│       └── AusgabeVorschlagService.java
└── adapter/
    ├── in/scheduler/AusgabeVorschlagImportScheduler.java
    ├── in/web/AusgabeVorschlagController.java + AusgabeVorschlagWebMapper.java
    ├── out/fileimport/AusgabeVorschlagJsonImportAdapter.java + AusgabeVorschlagJsonDto.java (record)
    └── out/persistence/ausgabevorschlag/ (Entity, JpaRepository, Mapper, Adapter, auch für die Regeln)
```

`ImportDokumentVerarbeiter` ist eine eigene Bean, weil `@Transactional` über einen Proxy wirkt. Ein Aufruf innerhalb derselben Klasse liefe ohne Transaktion.

### Ports

```java
// port/out: abstrakte Quelle, kein File/Path in der Signatur
public interface AusgabeVorschlagQuellePort {
    List<ImportDokument> findeNeueDokumente();          // nur gültige Dokumente
    void markiereVerarbeitet(ImportDokument dokument);  // → Ordner verarbeitet/
}

// port/in
public interface AusgabeVorschlagServicePort {
    List<AusgabeVorschlagBo> getAll(AusgabeVorschlagStatusBo status);
    AusgabeVorschlagBo getById(String id);
    void korrigieren(AusgabeVorschlagBo vorschlag);
    String genehmigen(String id);        // gibt die ID der neuen Ausgabe zurück
    void ablehnen(String id);
}
```

`ImportDokument` ist ein kleines Record: `dateiname`, `hash` und `AusgabeVorschlagBo vorschlag`. Eine Datei enthält genau eine Ausgabe. Ungültige Dokumente legt die Quelle selbst in `fehler/` ab und liefert sie nicht zurück, darum braucht der Port kein `markiereFehlerhaft`. Der Service funktioniert später auch mit einer anderen Quelle, zum Beispiel einem Upload oder einem Mail-Postfach.

### JSON-Format

Eine Datei enthält genau **ein JSON-Objekt**, kein Array:

```json
{
  "datum": "2026-10-26",
  "empfaenger": "SERAFE AG",
  "kategorie": "Radio/TV",
  "zahlender": "Hans",
  "text": "Radio- und Fernsehabgabe",
  "betrag": 321.60
}
```

`kategorie` und `zahlender` sind **Freitext** und werden über die Regeltabelle zugeordnet (Kapitel 3). Alle Felder dürfen fehlen, der Benutzer ergänzt sie im UI.

### Domain-Objekt mit Regeln

`AusgabeVorschlagBo` enthält die fachlichen Felder von `AusgabeBo` (inklusive `zahlender`) und zusätzlich `id`, `status`, `kategorieFreitext`, `zahlenderFreitext`, `dateiname`, `contentHash`, `importiertAm`, `bearbeitetAm` und `ausgabeId`. `importiertAm` und `bearbeitetAm` sind `LocalDateTime`. `bearbeitetAm` hält den Zeitpunkt der letzten Korrektur, Genehmigung oder Ablehnung fest. Die Regeln gehören ins BO, nicht in den Service:

- Korrigieren, `genehmigen(ausgabeId)` und `ablehnen()` sind nur im Status `OFFEN` erlaubt, sonst gibt es eine Exception.
- `isVollstaendig()` prüft die Pflichtfelder einer Ausgabe: `datum`, `betrag`, `empfaenger`, `kategorie` und `text`. `zahlender` ist wie bei `ausgabe` optional.
- `pruefeVollstaendig()` wirft eine Exception, wenn `isVollstaendig()` `false` liefert. Die REST-API antwortet dann mit 422.
- `toAusgabeBo()` erzeugt die definitive Ausgabe, inklusive `zahlender`.

## 3. Ablauf

### Import (Scheduler oder manuell)

1. `@Scheduled(cron = "${cashcontrol.import.cron}")` ruft `importPort.importieren()` auf. Läuft bereits ein Import, gibt es eine `ImportLaeuftBereitsException`. Der Scheduler loggt sie nur, der REST-Aufruf antwortet mit 409.
2. Der Service holt die Dokumente aus der Quelle. Dateien mit ungültigem JSON oder falschem Aufbau (Array, ungültiges Datum, ungültiger Betrag) hat der Adapter bereits mit Log-Eintrag nach `fehler/` verschoben. Pro Dokument:
   - Ist `contentHash` schon in der DB, wird das Dokument nur noch als verarbeitet markiert (keine Duplikate, siehe Kapitel 4).
   - Sonst werden Kategorie und Zahlender zugeordnet, und der Vorschlag wird mit Status `OFFEN` gespeichert, und zwar **in einer eigenen Transaktion pro Datei**. Eine fehlerhafte Datei blockiert so die anderen nicht.
   - Erst nach dem Commit wird die Datei nach `verarbeitet/` verschoben. Schlägt das Verschieben fehl, verhindert der Hash beim nächsten Lauf ein Duplikat.
   - Schlägt das Speichern fehl, bleibt die Datei liegen und wird beim nächsten Lauf erneut versucht.
3. Das Ergebnis (`importiert`, `uebersprungen`, `fehlerhaft`) wird geloggt und zurückgegeben. `fehlerhaft` zählt die Dateien, die nicht gespeichert werden konnten. Dateien in `fehler/` stehen im Log.
4. Fehlt das Import-Verzeichnis oder ist es nicht lesbar, schlägt der Import mit einer Fehlermeldung fehl. Er meldet nicht «0 Dateien importiert».

Dateien werden nicht gelöscht, sondern verschoben. So ist jeder Import nachvollziehbar.

### Zuordnung von Kategorie und Zahlender (Regeltabelle)

Die Tabelle `ausgabe_vorschlag_regel` ordnet einem Freitext eine Kategorie oder eine Person zu:

| feld | suchtext | kategorie | zahlender |
|---|---|---|---|
| KATEGORIE | radio/tv | KOMMUNIKATION_MEDIEN | |
| KATEGORIE | lebensmittel | HAUSHALT | |
| ZAHLENDER | hans | | (ID der Person) |

1. Der Freitext wird normalisiert (Leerzeichen am Rand entfernt, Kleinschreibung) und mit `suchtext` verglichen. Es zählt nur die **exakte Übereinstimmung**, keine Teiltreffer. So gibt es nie zwei passende Regeln.
2. Entspricht die Kategorie bereits einem Code von `AusgabeKategorieBo` (z.B. `HAUSHALT`), wird sie ohne Regel übernommen.
3. Ohne passende Regel **bleibt das Feld leer**, und der Benutzer ergänzt es im UI. Eine unbekannte Kategorie ist kein Fehler, die Datei landet nicht in `fehler/`.
4. Der ursprüngliche Freitext bleibt in `kategorie_freitext` und `zahlender_freitext` erhalten. Das UI zeigt ihn als Hinweis an.

Die Zuordnung ist Fachlogik und liegt im `AusgabeVorschlagZuordner`, nicht im JSON-Adapter. Der Adapter liefert nur die Freitexte. Regeln wirken beim Import; bereits importierte Vorschläge ändern sich nicht mehr.

### Genehmigen (UI)

```java
@Transactional
public String genehmigen(String id) {
    var vorschlag = persistencePort.getById(id);
    vorschlag.pruefeVollstaendig();
    var ausgabeId = ausgabeServicePort.createAusgabe(vorschlag.toAusgabeBo());
    vorschlag.genehmigen(ausgabeId);
    persistencePort.update(vorschlag);
    return ausgabeId;
}
```

**Wichtig:** Die Verbuchung läuft über `AusgabeServicePort.createAusgabe` und nicht direkt über die Persistenz. Nur so wird das `AusgabeCreatedEvent` ausgelöst, auf das `KostenEventConsumerAdapter` und `VergabungEventConsumerAdapter` im Modul `steuern` reagieren. Ausgabe und Statuswechsel laufen in derselben Transaktion.

## 4. Content-Hash und Duplikaterkennung

### Was ist der Content-Hash?

Der Content-Hash ist ein **SHA-256-Fingerabdruck des Dateiinhalts**. Er wird über die rohen Bytes der JSON-Datei berechnet und als Hex-String mit 64 Zeichen gespeichert, zum Beispiel:

```
datei:  2026-11-07_migros.json
inhalt: {"datum":"2026-11-05","betrag":84.30,"empfaenger":"Migros", ...}
hash:   3f9a1c...e07b   (64 Hex-Zeichen)
```

Gleicher Inhalt ergibt immer den gleichen Hash. Schon ein geändertes Byte ergibt einen ganz anderen Hash. Der Dateiname spielt keine Rolle.

### Wozu braucht es ihn?

Die Hauptaufgabe ist die **Idempotenz**: Wird dieselbe Datei mehrfach eingelesen, entstehen trotzdem keine doppelten Vorschläge. Das kann in diesen Fällen passieren:

| Situation | Ohne Hash | Mit Hash |
|---|---|---|
| Der Vorschlag ist gespeichert, aber das Verschieben nach `verarbeitet/` schlägt fehl (z.B. fehlende Rechte am Bind-Mount, App-Absturz) | Der nächste Lauf importiert die Datei nochmals | Der nächste Lauf erkennt sie und verschiebt sie nur noch |
| Der Benutzer legt eine Datei aus `verarbeitet/` versehentlich zurück | Doppelter Import | Wird erkannt |
| Die gleiche Datei wird unter anderem Namen nochmals geliefert | Doppelter Import | Wird erkannt |

Der Dateiname allein reicht dafür nicht. Er kann sich ändern, und verschiedene Lieferungen können denselben Namen haben (z.B. `export.json`).

### Ablauf

1. Der `AusgabeVorschlagJsonImportAdapter` liest die Datei **einmal** als `byte[]`.
2. Aus diesen Bytes berechnet er den Hash:
   ```java
   byte[] inhalt = Files.readAllBytes(pfad);
   String hash = HexFormat.of().formatHex(
           MessageDigest.getInstance("SHA-256").digest(inhalt));
   ```
3. Dieselben Bytes parst er mit Jackson zu `AusgabeVorschlagJsonDto`. Hash und Inhalt passen so garantiert zusammen, auch wenn jemand die Datei zwischendurch ändert.
4. Er gibt `ImportDokument(dateiname, hash, vorschlag)` zurück. Der Hash ist ein technisches Detail der Quelle, darum berechnet ihn der Adapter. Der Service braucht ihn nur als Schlüssel.
5. Der `ImportDokumentVerarbeiter` prüft mit `persistencePort.existiertContentHash(hash)`, ob die Datei schon importiert wurde:
   - **ja**: nichts speichern, die Datei zählt als «übersprungen».
   - **nein**: Vorschlag zuordnen und speichern.

   In beiden Fällen ruft der Import-Service danach `markiereVerarbeitet(...)` auf.
6. Zusätzlich sichert der Unique-Constraint auf `content_hash` in der DB ab. Laufen zwei Importe trotzdem parallel, scheitert der zweite am Constraint, statt Duplikate zu erzeugen. Der Constraint dient zugleich als Index für die Abfrage.

Weil eine Datei genau eine Ausgabe enthält, reicht der Hash als Schlüssel. Eine Position innerhalb der Datei braucht es nicht. Kommen später doch Sammeldateien, braucht es eine zusätzliche Spalte `position` und einen Constraint auf `(content_hash, position)`.

Abgelehnte Vorschläge bleiben in der Tabelle. Wird dieselbe Datei nochmals geliefert, wird sie darum auch nach einer Ablehnung übersprungen.

### Grenzen

- **Nur inhaltsgleiche Dateien werden erkannt.** Wird eine Datei neu erzeugt und hat dabei andere Formatierung, Reihenfolge oder einen Zeitstempel im Inhalt, ergibt das einen neuen Hash und damit einen neuen Import. Der Hash schützt gegen *technische* Wiederholungen, nicht gegen *fachliche* Duplikate.
- **Fachliche Duplikate** (gleiche Ausgabe in zwei verschiedenen Dateien) lassen sich über einen zweiten Schlüssel aus `datum`, `betrag` und `empfaenger` finden. Dieser Schlüssel soll aber **nur eine Warnung im UI** auslösen («möglicherweise schon erfasst»), keine Sperre. Zwei identische Einkäufe am selben Tag sind durchaus möglich.
- **Halb geschriebene Dateien:** Schreibt der Lieferant noch an der Datei, während der Scheduler läuft, entstehen ein falscher Hash und ungültiges JSON. Die Datei landet dann in `fehler/`. Abhilfe: Der Lieferant schreibt zuerst `*.tmp` und benennt die Datei danach in `*.json` um. Der Adapter liest nur `*.json`. Alternativ liest der Adapter nur Dateien, die seit mindestens einer Minute nicht mehr geändert wurden.

## 5. Datenbank (neue Migration `V002__create_ausgabe_vorschlag.sql`)

```sql
SET search_path = cashcontrol;

create table ausgabe_vorschlag (
    id                 varchar(255)  not null primary key,
    status             varchar(20)   not null,       -- OFFEN | GENEHMIGT | ABGELEHNT
    datum              date,                         -- bewusst nullable: Vorschlag darf
    betrag             decimal,                      -- unvollständig sein, der Benutzer
    zahlender          varchar(255),                 -- ergänzt ihn im UI
    empfaenger         varchar(255),
    kategorie          varchar(255),
    text               varchar(255),
    kategorie_freitext varchar(255),                 -- Originalwerte aus der Datei
    zahlender_freitext varchar(255),
    dateiname          varchar(255)  not null,
    content_hash       varchar(64)   not null,       -- SHA-256 des Dateiinhalts, siehe Kapitel 4
    importiert_am      timestamp     not null,
    bearbeitet_am      timestamp,
    ausgabe_id         varchar(255),
    constraint uq_ausgabe_vorschlag_content_hash unique (content_hash),
    constraint fk_ausgabe_vorschlag_ausgabe foreign key (ausgabe_id)
        references ausgabe(id) on delete set null,
    constraint fk_ausgabe_vorschlag_zahlender foreign key (zahlender)
        references person(id) on delete restrict
);
create index idx_ausgabe_vorschlag_status on ausgabe_vorschlag (status);

create table ausgabe_vorschlag_regel (
    id         varchar(255)  not null primary key,
    feld       varchar(20)   not null,               -- KATEGORIE | ZAHLENDER
    suchtext   varchar(255)  not null,               -- normalisiert: getrimmt, klein geschrieben
    kategorie  varchar(255),
    zahlender  varchar(255),
    constraint uq_ausgabe_vorschlag_regel unique (feld, suchtext),
    constraint fk_ausgabe_vorschlag_regel_zahlender foreign key (zahlender)
        references person(id) on delete cascade,
    constraint ck_ausgabe_vorschlag_regel_ziel check (
        (feld = 'KATEGORIE' and kategorie is not null and zahlender is null) or
        (feld = 'ZAHLENDER' and zahlender is not null and kategorie is null))
);
```

Ich schlage eine separate Tabelle mit Status vor, statt einem Flag `entwurf` in `ausgabe`. So bleiben `ausgabe`, die Views in `R__create_views.sql` und das Reporting frei von unbestätigten Daten.

Genehmigte und abgelehnte Vorschläge werden vorerst **nicht gelöscht**. So bleibt nachvollziehbar, was importiert und entschieden wurde.

## 6. Konfiguration und Docker

`application.yml`:

```yaml
cashcontrol:
  import:
    aktiv: true
    verzeichnis: /import
    cron: "0 */15 * * * *"
```

- Eine `SchedulingConfig` mit `@EnableScheduling` und `@ConditionalOnProperty("cashcontrol.import.aktiv")` gehört nach `config/`. In Tests lässt sich der Import so abschalten.
- In `application-local.yml` zeigt `verzeichnis` auf einen Ordner auf dem Mac.
- In `betrieb/docker-compose.yml` kommt beim Service `app` ein Bind-Mount dazu:
  ```yaml
  volumes:
    - ${IMPORT_VERZEICHNIS:?In .env setzen}:/import
  ```
  und `IMPORT_VERZEICHNIS` in `.env.example`. Im Container sind darunter `verarbeitet/` und `fehler/` nötig. Der Adapter legt sie bei Bedarf an.
- Es läuft nur eine App-Instanz. Gegen parallele Läufe (Scheduler und manueller Import) reicht darum ein `AtomicBoolean` im Import-Service, eine verteilte Sperre wie ShedLock braucht es nicht.

## 7. REST-API (contract-first in `api-spec/cashcontrol.yaml`)

| Methode | Pfad | Zweck |
|---|---|---|
| GET | `/api/v1/ausgabevorschlag?status=OFFEN` | Liste |
| GET | `/api/v1/ausgabevorschlag/{id}` | Detail |
| PUT | `/api/v1/ausgabevorschlag/{id}` | Korrigieren (Kategorie, Zahlender usw.) |
| POST | `/api/v1/ausgabevorschlag/{id}/genehmigen` | Verbuchen, gibt Ausgabe-ID zurück |
| POST | `/api/v1/ausgabevorschlag/{id}/ablehnen` | Ablehnen |
| POST | `/api/v1/ausgabevorschlag/import` | Import manuell auslösen (gleicher In-Port wie der Scheduler), gibt das Import-Resultat zurück |

Fehlercodes: 404 bei unbekannter ID, 409 bei laufendem Import oder wenn der Vorschlag nicht mehr `OFFEN` ist, 422 beim Genehmigen eines unvollständigen Vorschlags.

Der manuelle Import ist praktisch zum Testen und für einen Button «Jetzt einlesen» im UI.

## 8. Frontend

Ein neuer Bereich `domains/ausgabe-vorschlag/` nach dem bestehenden Muster:

- `ausgabe-vorschlag-list`: Tabelle der offenen Vorschläge. Unvollständige Vorschläge sind markiert, pro Zeile gibt es «Genehmigen» und «Ablehnen». Optional: Mehrfachauswahl für Sammelfreigabe.
- `ausgabe-vorschlag-edit`: Formular wie `ausgabe-edit`, mit den Buttons «Speichern» und «Speichern & genehmigen». Konnte Kategorie oder Zahlender nicht zugeordnet werden, zeigt das Formular den Freitext aus der Datei als Hinweis beim leeren Feld.
- Optional: Ein Badge in der Toolbar zeigt die Zahl der offenen Vorschläge.

## 9. Tests

- `AusgabeVorschlagJsonImportAdapter`: mit `@TempDir`. Testfälle: gültige und ungültige Datei, Verschieben nach `verarbeitet/` und `fehler/`, gleicher Hash bei gleichem Inhalt unter anderem Dateinamen, Array landet in `fehler/`, unbekannte Kategorie wird als Freitext geliefert.
- Services: Unit-Tests mit Fakes der Out-Ports. Testfälle: Duplikat per Hash, Statusregeln, Genehmigen ruft `createAusgabe` auf.
- `AusgabeVorschlagZuordner`: Treffer unabhängig von Gross-/Kleinschreibung, Kategorie-Code ohne Regel, kein Treffer lässt das Feld leer.
- Ende zu Ende mit Testcontainers: Datei ins Verzeichnis legen, Import auslösen, Vorschlag genehmigen. Danach muss es eine `ausgabe` geben und das Event muss in `steuern` angekommen sein.

## 10. Entscheide

1. **JSON-Format:** Eine Datei enthält genau einen Eintrag (ein JSON-Objekt).
2. **Kategorie und Zahlender:** Beide kommen als Freitext und werden über eine Regeltabelle zugeordnet. Was nicht zugeordnet werden kann, bleibt leer und wird im UI ergänzt.
3. **Abgelehnte Vorschläge:** Werden vorerst behalten, es gibt keine automatische Löschung.
4. **Modulgrenze:** Der Import bleibt im Modul `finanzen`.
5. **Umfang der Regeln:** Eine Regel vergleicht nur den Freitext desselben Feldes. Vom Empfänger wird nicht auf die Kategorie geschlossen (z.B. «Migros» → `HAUSHALT`).
6. **Pflege der Regeln:** Vorerst direkt in der Datenbank, ohne Maske im UI.

## 11. Im Code noch anzugleichen

Der bestehende Code weicht in diesen Punkten vom Design ab:

| Stelle | Heute | Soll |
|---|---|---|
| `AusgabeVorschlagService` | enthält den Import-Ablauf | Import nach `AusgabeVorschlagImportService` mit `AusgabeVorschlagImportPort` verschieben |
| `AusgabeVorschlagDateiImport` | Methode `importiere()` | umbenennen in `ImportDokumentVerarbeiter`, Methode `verarbeite()` |
| `AusgabeVorschlagJsonDto` | `kategorie` als Enum, kein `zahlender` | beide als `String` (Freitext) |
| `AusgabeVorschlagJsonImportAdapter` | unbekannte Kategorie → `fehler/` | Freitext übernehmen, Test `unbekannteKategorie_wirdNachFehlerVerschoben` anpassen |
| `AusgabeVorschlagJsonImportAdapter` | fehlendes Verzeichnis wird nur geloggt | Exception |
| `AusgabeVorschlagBo` | ohne `id`, `zahlender` und Freitext-Felder | ergänzen, `zahlender` auch in `toAusgabeBo()` |
| `AusgabeVorschlagBo` | `importiertAm` als `LocalDate` | `LocalDateTime` |
| `AusgabeVorschlagBo` | `genehmigtAm` | `bearbeitetAm` (`LocalDateTime`) |
| `AusgabeVorschlagController` | injiziert die Service-Klasse | In-Ports injizieren |
| `POST /ausgabevorschlag/import` | 204 ohne Inhalt | 200 mit Import-Resultat |
