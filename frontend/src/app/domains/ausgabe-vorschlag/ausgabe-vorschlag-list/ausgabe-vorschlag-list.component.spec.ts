import {ComponentFixture, TestBed} from '@angular/core/testing';
import {provideNoopAnimations} from '@angular/platform-browser/animations';

import {AusgabeVorschlagListComponent} from './ausgabe-vorschlag-list.component';
import {AusgabeKategorieDto, AusgabeVorschlagDto, AusgabeVorschlagStatusDto} from '../../../generated';
import {rows} from '../../../testing/dom-helpers';

describe('AusgabeVorschlagListComponent', () => {
  let component: AusgabeVorschlagListComponent;
  let fixture: ComponentFixture<AusgabeVorschlagListComponent>;

  const vollstaendig: AusgabeVorschlagDto = {
    id: 'v1',
    status: AusgabeVorschlagStatusDto.Offen,
    datum: '2026-10-26',
    empfaenger: 'SERAFE AG',
    kategorie: AusgabeKategorieDto.KommunikationMedien,
    text: 'Abgabe',
    betrag: 321.6,
    zahlenderFreitext: 'Hans Muster',
    dateiname: 'serafe.json',
    importiertAm: '2026-12-27T10:00:00+01:00',
    vollstaendig: true,
    moeglichesDuplikat: false
  };
  const items: AusgabeVorschlagDto[] = [
    { ...vollstaendig, zahlender: 'p1' },
    { id: 'v2', status: AusgabeVorschlagStatusDto.Offen, dateiname: 'leer.json', importiertAm: '2026-12-27T10:00:00+01:00',
      vollstaendig: false, moeglichesDuplikat: false },
    { ...vollstaendig, id: 'v3', betrag: 0, moeglichesDuplikat: true }
  ];

  const knopf = (zeile: number, text: string) =>
    Array.from(rows(fixture)[zeile].querySelectorAll('button')).find(b => b.textContent?.trim() === text)!;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AusgabeVorschlagListComponent],
      providers: [provideNoopAnimations()]
    }).compileComponents();

    fixture = TestBed.createComponent(AusgabeVorschlagListComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('items', items);
    fixture.componentRef.setInput('personen', [{ value: 'p1', viewValue: 'Muster Hans' }]);
    fixture.detectChanges();
  });

  it('zeigt Werte, Herkunft und Zahlenden', () => {
    expect(rows(fixture).length).toBe(3);
    expect(rows(fixture)[0].textContent).toContain('SERAFE AG');
    expect(rows(fixture)[0].textContent).toContain('serafe.json');
    expect(rows(fixture)[0].textContent).toContain('Muster Hans');
  });

  it('markiert unvollständige Vorschläge, Beträge <= 0 und mögliche Duplikate', () => {
    expect(rows(fixture)[0].querySelector('.warnung')).toBeNull();
    expect(rows(fixture)[1].textContent).toContain('Unvollständig');
    expect(rows(fixture)[2].textContent).toContain('Betrag prüfen');
    expect(rows(fixture)[2].textContent).toContain('Möglicherweise schon erfasst');
  });

  it('lässt nur vollständige Vorschläge mit Betrag > 0 genehmigen', () => {
    expect(knopf(0, 'Genehmigen').disabled).toBeFalse();
    expect(knopf(1, 'Genehmigen').disabled).toBeTrue();
    expect(knopf(2, 'Genehmigen').disabled).toBeTrue();
    expect(knopf(1, 'Ablehnen').disabled).toBeFalse();
  });

  it('öffnet bei Klick auf eine Aktion nicht zusätzlich die Zeile', () => {
    const selected: string[] = [];
    const genehmigt: string[] = [];
    component.vorschlagSelected.subscribe(id => selected.push(id));
    component.genehmigen.subscribe(v => genehmigt.push(v.id));

    knopf(0, 'Genehmigen').click();
    knopf(0, 'Genehmigen').dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
    expect(genehmigt).toEqual(['v1']);
    expect(selected).toEqual([]);

    rows(fixture)[1].click();
    expect(selected).toEqual(['v2']);
  });
});
