# Designvorschlag: JSON-Import als Ausgabe-Vorschläge mit Freigabe

KI-Agenten (z.B. Claude oder ChatGPT) analysieren Belege wie PDFs und erstellen daraus JSON-Dateien. Ein Scheduler liest diese Dateien von einem Host-Laufwerk und speichert sie als Vorschläge in einer separaten Tabelle. Der Benutzer prüft die Vorschläge in einem eigenen UI und genehmigt sie für die definitive Verbuchung in `ausgabe`.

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
        │   └─► ImportDokumentVerarbeiter (Transaktion/Datei)│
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
   Host-Laufwerk (Bind-Mount)      Tabelle ausgabe_vorschlag
```

Grundidee: Der Scheduler ist **ein treibender Adapter wie der REST-Controller**. Er ruft nur einen In-Port auf und enthält selbst keine Logik. Das Dateisystem ist **ein getriebener Adapter wie die Datenbank**. Der Service weiss nicht, dass die Daten aus JSON-Dateien kommen.

## 2. Pakete und Klassen

```
modules/finanzen/
├── application/
│   ├── domain/
│   │   ├── AusgabeVorschlagBo.java          // Daten + Status + Regeln
│   │   ├── AusgabeVorschlagStatusBo.java    // OFFEN, GENEHMIGT, ABGELEHNT
│   │   └── ImportResultatBo.java            // importiert, uebersprungen, fehlerhaft
│   ├── port/in/
│   │   ├── AusgabeVorschlagImportPort.java  // ImportResultatBo importieren(mindestalter)
│   │   └── AusgabeVorschlagServicePort.java // lesen, korrigieren, genehmigen, ablehnen
│   ├── port/out/
│   │   ├── fileimport/AusgabeVorschlagQuellePort.java + ImportDokument.java (record)
│   │   └── persistence/AusgabeVorschlagPersistencePort.java
│   └── service/
│       ├── AusgabeVorschlagImportService.java   // Ablauf über alle Dateien, Sperre
│       ├── ImportDokumentVerarbeiter.java       // eine Datei = eine Transaktion
│       └── AusgabeVorschlagService.java
└── adapter/
    ├── in/scheduler/AusgabeVorschlagImportScheduler.java
    ├── in/web/AusgabeVorschlagController.java + AusgabeVorschlagWebMapper.java
    ├── out/fileimport/AusgabeVorschlagJsonImportAdapter.java + AusgabeVorschlagJsonDto.java (record)
    └── out/persistence/ausgabevorschlag/ (Entity, JpaRepository, Mapper, Adapter)
```

`ImportDokumentVerarbeiter` ist eine eigene Bean, weil `@Transactional` über einen Proxy wirkt. Ein Aufruf innerhalb derselben Klasse liefe ohne Transaktion.

### Ports

```java
// port/out: abstrakte Quelle, kein File/Path in der Signatur
public interface AusgabeVorschlagQuellePort {
    List<ImportDokument> findeNeueDokumente(Duration mindestalter); // nur gültige Dokumente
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

### JSON-Format (Vorgabe für die Agenten)

Eine Datei enthält genau **ein JSON-Objekt**, kein Array:

```json
{
  "datum": "2026-10-26",
  "empfaenger": "SERAFE AG",
  "kategorie": "KOMMUNIKATION_MEDIEN",
  "zahlender": "Hans Muster",
  "text": "Radio- und Fernsehabgabe",
  "betrag": 321.60
}
```

Der vollständige Prompt für die Agenten steht in [PROMPT-ausgabe-vorschlag.md](PROMPT-ausgabe-vorschlag.md). Ändern sich das Format oder die Kategorien in `AusgabeKategorieBo`, muss er nachgeführt werden. Die wichtigsten Regeln:

- Pro Ausgabe eine eigene Datei mit der Endung `.json`, Zeichensatz UTF-8, ohne Text um das JSON herum.
- **Was nicht eindeutig aus dem Beleg hervorgeht, weglassen und nicht raten.** Alle Felder dürfen fehlen, der Benutzer ergänzt sie im UI.
- `datum`: Rechnungs- oder Belegdatum als `YYYY-MM-DD`.
- `betrag`: Zahl mit Dezimalpunkt, ohne Währung und Tausendertrennzeichen.
- `kategorie`: genau einer dieser Codes: `VERKEHR_AUTO_TRANSPORT`, `HAUSHALT`, `FERIEN`, `KOMMUNIKATION_MEDIEN`, `UNFALL_KRANKHEIT`, `PERSOENLICHE_AUSGABEN`, `SPAREN_VORSORGE`, `STEUERN`, `SPENDEN`, `KRANKENKASSE`, `BERUF`, `BANKGEBUEHREN`, `LIEGENSCHAFT_BETRIEB`, `DIVERSES`.
- `zahlender`: Name der Person, falls er auf dem Beleg steht. Damit sucht der Import die Person, und das UI zeigt ihn als Hinweis.
- `empfaenger` und `text`: höchstens 255 Zeichen.

### Domain-Objekt mit Regeln

`AusgabeVorschlagBo` enthält die fachlichen Felder von `AusgabeBo` (inklusive `zahlender`) und zusätzlich `id`, `status`, `kategorieFreitext`, `zahlenderFreitext`, `dateiname`, `contentHash`, `importiertAm`, `bearbeitetAm` und `ausgabeId`. `importiertAm` und `bearbeitetAm` sind `LocalDateTime`. `bearbeitetAm` hält den Zeitpunkt der letzten Korrektur, Genehmigung oder Ablehnung fest. Die Regeln gehören ins BO, nicht in den Service:

- Korrigieren, `genehmigen(ausgabeId)` und `ablehnen()` sind nur im Status `OFFEN` erlaubt, sonst gibt es eine Exception.
- `isVollstaendig()` prüft die Pflichtfelder einer Ausgabe: `datum`, `betrag`, `empfaenger`, `kategorie` und `text`. `zahlender` ist wie bei `ausgabe` optional.
- `pruefeGenehmigbar()` wirft eine Exception, wenn der Vorschlag nicht mehr offen (409) oder unvollständig (422) ist.
- `toAusgabeBo()` erzeugt die definitive Ausgabe, inklusive `zahlender`.

## 3. Ablauf

### Import (Scheduler oder manuell)

1. `@Scheduled(cron = "${cashcontrol.import.cron}")` ruft `importPort.importieren(mindestalter)` auf. Läuft bereits ein Import, gibt es eine `ImportLaeuftBereitsException`. Der Scheduler loggt sie nur, der REST-Aufruf antwortet mit 409.
2. Der Service holt die Dokumente aus der Quelle. Dateien mit ungültigem JSON oder falschem Aufbau (Array, ungültiges Datum, ungültiger Betrag) hat der Adapter bereits mit Log-Eintrag nach `fehler/` verschoben. Pro Dokument:
   - Ist `contentHash` schon in der DB, wird das Dokument nur noch als verarbeitet markiert (keine Duplikate, siehe Kapitel 4).
   - Sonst wird der Vorschlag mit Status `OFFEN` gespeichert, und zwar **in einer eigenen Transaktion pro Datei**. Eine fehlerhafte Datei blockiert so die anderen nicht.
   - Erst nach dem Commit wird die Datei nach `verarbeitet/` verschoben. Schlägt das Verschieben fehl, verhindert der Hash beim nächsten Lauf ein Duplikat.
   - Schlägt das Speichern fehl, bleibt die Datei liegen und wird beim nächsten Lauf erneut versucht.
3. Das Ergebnis (`importiert`, `uebersprungen`, `fehlerhaft`) wird geloggt und zurückgegeben. `fehlerhaft` zählt die Dateien, die nicht gespeichert werden konnten. Dateien in `fehler/` stehen im Log.
4. Fehlt das Import-Verzeichnis oder ist es nicht lesbar, schlägt der Import mit einer Fehlermeldung fehl. Er meldet nicht «0 Dateien importiert».

Dateien werden nicht gelöscht, sondern verschoben. So ist jeder Import nachvollziehbar.

### Kategorie und Zahlender

- **Kategorie:** Der Agent schlägt einen Code von `AusgabeKategorieBo` vor. Ein gültiger Code wird übernommen, unabhängig von Gross-/Kleinschreibung. Ein unbekannter Wert ist kein Fehler: Die Kategorie **bleibt leer**, die Datei landet nicht in `fehler/`.
- **Zahlender:** Verbucht wird die ID einer Person, der Agent kennt aber höchstens den Namen. Der Import sucht deshalb die Person mit diesem Vor- und Nachnamen (Reihenfolge, Gross-/Kleinschreibung, Umlaut-Schreibweise und Anrede sind egal) und erfasst ihre ID vor. Bei keinem oder mehreren Treffern **bleibt das Feld leer**, und der Benutzer wählt die Person im UI aus. Ähnliche Namen zählen nicht als Treffer.
- Die gelieferten Werte bleiben in `kategorie_freitext` und `zahlender_freitext` erhalten. Das UI zeigt sie als Hinweis an.

Alles, was fehlt oder falsch ist, wird im UI erfasst oder korrigiert.

### Genehmigen (UI)

```java
@Transactional
public String genehmigen(String id) {
    var vorschlag = persistencePort.getByIdForUpdate(id);   // sperrt die Zeile
    vorschlag.pruefeGenehmigbar();
    var ausgabeId = ausgabeServicePort.createAusgabe(vorschlag.toAusgabeBo());
    vorschlag.genehmigen(ausgabeId);
    persistencePort.updateAusgabeVorschlag(vorschlag);
    return ausgabeId;
}
```

**Wichtig:** Die Verbuchung läuft über `AusgabeServicePort.createAusgabe` und nicht direkt über die Persistenz. Nur so wird das `AusgabeCreatedEvent` ausgelöst, auf das `KostenEventConsumerAdapter` und `VergabungEventConsumerAdapter` im Modul `steuern` reagieren. Ausgabe und Statuswechsel laufen in derselben Transaktion. Die Zeilensperre verhindert, dass ein Doppelklick auf «Genehmigen» zwei Ausgaben erzeugt.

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
   - **nein**: Vorschlag speichern.

   In beiden Fällen ruft der Import-Service danach `markiereVerarbeitet(...)` auf.
6. Zusätzlich sichert der Unique-Constraint auf `content_hash` in der DB ab. Laufen zwei Importe trotzdem parallel, scheitert der zweite am Constraint, statt Duplikate zu erzeugen. Der Constraint dient zugleich als Index für die Abfrage.

Weil eine Datei genau eine Ausgabe enthält, reicht der Hash als Schlüssel. Eine Position innerhalb der Datei braucht es nicht. Kommen später doch Sammeldateien, braucht es eine zusätzliche Spalte `position` und einen Constraint auf `(content_hash, position)`.

Abgelehnte Vorschläge bleiben in der Tabelle. Wird dieselbe Datei nochmals geliefert, wird sie darum auch nach einer Ablehnung übersprungen.

### Grenzen

- **Nur inhaltsgleiche Dateien werden erkannt.** Wird eine Datei neu erzeugt und hat dabei andere Formatierung, Reihenfolge oder einen Zeitstempel im Inhalt, ergibt das einen neuen Hash und damit einen neuen Import. Der Hash schützt gegen *technische* Wiederholungen, nicht gegen *fachliche* Duplikate.
- **Agenten liefern selten zweimal dasselbe JSON.** Wird dasselbe PDF nochmals analysiert, unterscheidet sich meist etwas, z.B. der Text. Der Hash erkennt das nicht, und es entsteht ein zweiter Vorschlag. Darum gehört die folgende Warnung in die erste Version.
- **Fachliche Duplikate** (gleiche Ausgabe in zwei verschiedenen Dateien) lassen sich über einen zweiten Schlüssel aus `datum`, `betrag` und `empfaenger` finden. Dieser Schlüssel soll aber **nur eine Warnung im UI** auslösen («möglicherweise schon erfasst»), keine Sperre. Zwei identische Einkäufe am selben Tag sind durchaus möglich. Verglichen wird mit bestehenden Ausgaben und mit anderen offenen Vorschlägen.
- **Halb geschriebene Dateien:** Schreibt der Lieferant noch an der Datei, während der Scheduler läuft, entstehen ein falscher Hash und ungültiges JSON. Die Datei landet dann in `fehler/`. Darum liest der Scheduler nur Dateien, die seit mindestens einer Minute nicht mehr geändert wurden (`mindestalter`). Der manuelle Import liest alle sofort ein.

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
    mindestalter: 1m
```

- Eine `SchedulingConfig` mit `@EnableScheduling` und `@ConditionalOnProperty("cashcontrol.import.aktiv")` gehört nach `config/`. In Tests und mit dem Profil `local` ist der automatische Import so abgeschaltet. Lokal, damit die Entwicklung dem Betrieb keine Dateien wegnimmt.
- In `application-local.yml` zeigt `verzeichnis` auf einen Ordner auf dem Mac.
- In `betrieb/docker-compose.yml` kommt beim Service `app` ein Bind-Mount dazu:
  ```yaml
  volumes:
    - type: bind
      source: ${IMPORT_VERZEICHNIS:?In .env setzen}
      target: /import
      bind:
        create_host_path: false   # fehlender Ordner = Fehler beim Start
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

Liste und Detail liefern zusätzlich `vollstaendig` und `moeglichesDuplikat` (Warnung aus Kapitel 4). Beide werden beim Lesen berechnet und nicht gespeichert.

Fehlercodes: 404 bei unbekannter ID, 409 bei laufendem Import oder wenn der Vorschlag nicht mehr `OFFEN` ist, 422 beim Genehmigen eines unvollständigen Vorschlags.

Der manuelle Import ist praktisch zum Testen und für einen Button «Jetzt einlesen» im UI.

## 8. Frontend

Ein neuer Bereich `domains/ausgabe-vorschlag/` nach dem bestehenden Muster:

- `ausgabe-vorschlag-list`: Tabelle der offenen Vorschläge. Unvollständige Vorschläge und mögliche Duplikate sind markiert, pro Zeile gibt es «Genehmigen» und «Ablehnen». Optional: Mehrfachauswahl für Sammelfreigabe.
- `ausgabe-vorschlag-edit`: Formular wie `ausgabe-edit`, mit den Buttons «Speichern» und «Speichern & genehmigen». Der Zahlende wird aus den Personen ausgewählt. Ist die Kategorie leer, zeigt das Formular den Wert aus der Datei als Hinweis beim Feld. Beim Zahlenden steht der Hinweis immer, damit sich die Zuordnung prüfen lässt.
- Optional: Ein Badge in der Toolbar zeigt die Zahl der offenen Vorschläge.

## 9. Tests

- `AusgabeVorschlagJsonImportAdapter`: mit `@TempDir`. Testfälle: gültige und ungültige Datei, Verschieben nach `verarbeitet/` und `fehler/`, gleicher Hash bei gleichem Inhalt unter anderem Dateinamen, Array landet in `fehler/`, gültige Kategorie wird übernommen, unbekannte bleibt leer und wird als Freitext geliefert.
- Services: Unit-Tests mit Fakes der Out-Ports. Testfälle: Duplikat per Hash, Statusregeln, Genehmigen ruft `createAusgabe` auf.
- Ende zu Ende mit Testcontainers: Datei ins Verzeichnis legen, Import auslösen, Vorschlag genehmigen. Danach muss es eine `ausgabe` geben und das Event muss in `steuern` angekommen sein.

## 10. Entscheide

1. **JSON-Format:** Eine Datei enthält genau einen Eintrag (ein JSON-Objekt).
2. **Kategorie und Zahlender:** Die Agenten schlagen die Kategorie als Code vor. Der Zahlende wird beim Import über den Namen gesucht und sonst im UI ausgewählt. Was fehlt oder nicht stimmt, wird im UI erfasst oder korrigiert. Eine Regeltabelle für die Zuordnung braucht es nicht.
3. **Abgelehnte Vorschläge:** Werden vorerst behalten, es gibt keine automatische Löschung.
4. **Modulgrenze:** Der Import bleibt im Modul `finanzen`.
