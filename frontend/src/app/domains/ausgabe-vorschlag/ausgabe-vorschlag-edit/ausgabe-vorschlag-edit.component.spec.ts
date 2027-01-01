import {HttpErrorResponse} from '@angular/common/http';
import {ComponentFixture, TestBed} from '@angular/core/testing';
import {provideNativeDateAdapter} from '@angular/material/core';
import {MatDialog} from '@angular/material/dialog';
import {provideNoopAnimations} from '@angular/platform-browser/animations';
import {provideRouter, Router} from '@angular/router';
import {of, throwError} from 'rxjs';

import {AusgabeVorschlagEditComponent} from './ausgabe-vorschlag-edit.component';
import {
  AusgabeKategorieDto,
  AusgabeVorschlagControllerApi,
  AusgabeVorschlagDto,
  AusgabeVorschlagStatusDto,
  PersonControllerApi
} from '../../../generated';
import {NotificationService} from '../../../shared/notification.service';
import {buttonByText, el, errorTexts, setInputValue, stabilize, submit} from '../../../testing/dom-helpers';

describe('AusgabeVorschlagEditComponent', () => {
  let fixture: ComponentFixture<AusgabeVorschlagEditComponent>;
  let api: jasmine.SpyObj<AusgabeVorschlagControllerApi>;
  let notification: jasmine.SpyObj<NotificationService>;
  let dialog: { open: jasmine.Spy };
  let bestaetigt: boolean;
  let router: Router;

  const vorschlag: AusgabeVorschlagDto = {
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
  const korrektur = {
    datum: '2026-10-26',
    zahlender: undefined,
    empfaenger: 'SERAFE AG',
    kategorie: AusgabeKategorieDto.KommunikationMedien,
    text: 'Abgabe',
    betrag: 321.6
  };

  beforeEach(async () => {
    api = jasmine.createSpyObj<AusgabeVorschlagControllerApi>('AusgabeVorschlagControllerApi', [
      'getAllAusgabeVorschlag', 'getAusgabeVorschlagById', 'updateAusgabeVorschlag',
      'genehmigenAusgabeVorschlag', 'ablehnenAusgabeVorschlag', 'importAusgabeVorschlag'
    ]);
    api.updateAusgabeVorschlag.and.returnValue(of(undefined) as never);
    api.genehmigenAusgabeVorschlag.and.returnValue(of('a1') as never);
    api.ablehnenAusgabeVorschlag.and.returnValue(of(undefined) as never);
    const personApi = jasmine.createSpyObj<PersonControllerApi>('PersonControllerApi', ['getAllPerson']);
    personApi.getAllPerson.and.returnValue(of([{ id: 'p1', name: 'Muster', vorname: 'Hans', geburtsdatum: '1980-01-01' }]) as never);
    notification = jasmine.createSpyObj<NotificationService>('NotificationService', ['success', 'error']);
    bestaetigt = true;
    dialog = { open: jasmine.createSpy('open').and.callFake(() => ({ afterClosed: () => of(bestaetigt) })) };

    await TestBed.configureTestingModule({
      imports: [AusgabeVorschlagEditComponent],
      providers: [
        provideRouter([]),
        provideNoopAnimations(),
        provideNativeDateAdapter(),
        { provide: AusgabeVorschlagControllerApi, useValue: api },
        { provide: PersonControllerApi, useValue: personApi },
        { provide: NotificationService, useValue: notification },
        { provide: MatDialog, useValue: dialog }
      ]
    }).compileComponents();

    router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.resolveTo(true);
  });

  async function render(dto: AusgabeVorschlagDto = vorschlag): Promise<void> {
    api.getAusgabeVorschlagById.and.returnValue(of(dto) as never);
    fixture = TestBed.createComponent(AusgabeVorschlagEditComponent);
    fixture.componentRef.setInput('vorschlagId', 'v1');
    await stabilize(fixture);
  }

  function genehmigen(): void {
    buttonByText(fixture, 'Speichern & genehmigen')!.click();
    fixture.detectChanges();
  }

  it('zeigt Herkunft und die Werte aus der Datei bei leeren Feldern', async () => {
    await render({ ...vorschlag, kategorie: undefined, kategorieFreitext: 'Radio/TV' });

    expect(el(fixture).textContent).toContain('serafe.json');
    expect(el(fixture).textContent).toContain('In der Datei: «Hans Muster»');
    expect(el(fixture).textContent).toContain('In der Datei: «Radio/TV»');
  });

  it('wählt den beim Import gefundenen Zahlenden vor und zeigt den Wert aus der Datei', async () => {
    await render({ ...vorschlag, zahlender: 'p1' });
    await stabilize(fixture); // mat-select übernimmt die Auswahl erst nach dem Laden der Optionen

    expect(el(fixture).querySelector('mat-select[formControlName="zahlender"]')!.textContent).toContain('Muster Hans');
    expect(el(fixture).textContent).toContain('In der Datei: «Hans Muster»');
  });

  it('speichert Korrekturen und schickt alle Felder mit', async () => {
    await render();
    setInputValue(fixture, 'empfaenger', ' Serafe ');

    submit(fixture);

    expect(api.updateAusgabeVorschlag).toHaveBeenCalledOnceWith('v1', { ...korrektur, empfaenger: 'Serafe' });
    expect(api.genehmigenAusgabeVorschlag).not.toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/ausgabe-vorschlag']);
  });

  it('speichert auch unvollständig, genehmigt aber nicht', async () => {
    await render({ ...vorschlag, kategorie: undefined });

    genehmigen();
    expect(errorTexts(fixture)).toContain('Kategorie ist erforderlich');
    expect(api.updateAusgabeVorschlag).not.toHaveBeenCalled();

    submit(fixture);
    expect(api.updateAusgabeVorschlag).toHaveBeenCalledOnceWith('v1', { ...korrektur, kategorie: undefined });
  });

  it('speichert keine ungültigen Werte', async () => {
    await render();
    setInputValue(fixture, 'betrag', '0');

    submit(fixture);

    expect(errorTexts(fixture)).toContain('Betrag muss grösser als 0 sein');
    expect(api.updateAusgabeVorschlag).not.toHaveBeenCalled();
  });

  it('speichert zuerst und genehmigt danach', async () => {
    await render();

    genehmigen();

    expect(api.updateAusgabeVorschlag).toHaveBeenCalledBefore(api.genehmigenAusgabeVorschlag);
    expect(api.genehmigenAusgabeVorschlag).toHaveBeenCalledOnceWith('v1');
    expect(router.navigate).toHaveBeenCalledWith(['/ausgabe-vorschlag']);
  });

  it('bleibt auf der Seite, wenn ein mögliches Duplikat nicht bestätigt wird', async () => {
    await render({ ...vorschlag, moeglichesDuplikat: true });
    bestaetigt = false;

    genehmigen();

    expect(dialog.open).toHaveBeenCalled();
    expect(api.genehmigenAusgabeVorschlag).not.toHaveBeenCalled();
    expect(router.navigate).not.toHaveBeenCalled();
    expect(buttonByText(fixture, 'Speichern')!.disabled).toBeFalse();
  });

  it('lehnt nach Bestätigung ab', async () => {
    await render();

    buttonByText(fixture, 'Ablehnen')!.click();

    expect(api.ablehnenAusgabeVorschlag).toHaveBeenCalledOnceWith('v1');
    expect(api.updateAusgabeVorschlag).not.toHaveBeenCalled();
  });

  it('meldet einen bereits bearbeiteten Vorschlag und bleibt auf der Seite', async () => {
    await render();
    api.updateAusgabeVorschlag.and.returnValue(throwError(() => new HttpErrorResponse({ status: 409 })));

    submit(fixture);

    expect(notification.error).toHaveBeenCalledWith('Der Vorschlag wurde bereits genehmigt oder abgelehnt.');
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('sperrt das Formular, wenn der Vorschlag nicht mehr offen ist', async () => {
    await render({ ...vorschlag, status: AusgabeVorschlagStatusDto.Genehmigt });

    expect(el(fixture).textContent).toContain('lässt sich nicht mehr ändern');
    expect(buttonByText(fixture, 'Speichern & genehmigen')!.disabled).toBeTrue();
    expect(fixture.componentInstance['form'].disabled).toBeTrue();
  });
});
