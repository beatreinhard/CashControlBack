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
