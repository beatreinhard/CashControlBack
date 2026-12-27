import {HttpErrorResponse} from '@angular/common/http';
import {ComponentFixture, TestBed} from '@angular/core/testing';
import {provideNativeDateAdapter} from '@angular/material/core';
import {MatDialog} from '@angular/material/dialog';
import {provideNoopAnimations} from '@angular/platform-browser/animations';
import {provideRouter, Router} from '@angular/router';
import {of, throwError} from 'rxjs';

import {AusgabeVorschlagComponent} from './ausgabe-vorschlag.component';
import {
  AusgabeKategorieDto,
  AusgabeVorschlagControllerApi,
  AusgabeVorschlagDto,
  AusgabeVorschlagStatusDto,
  PersonControllerApi
} from '../../../generated';
import {NotificationService} from '../../../shared/notification.service';
import {buttonByText, el, rows, stabilize} from '../../../testing/dom-helpers';

describe('AusgabeVorschlagComponent', () => {
  let fixture: ComponentFixture<AusgabeVorschlagComponent>;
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
      imports: [AusgabeVorschlagComponent],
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

  async function render(...vorschlaege: AusgabeVorschlagDto[]): Promise<void> {
    api.getAllAusgabeVorschlag.and.returnValue(of(vorschlaege) as never);
    fixture = TestBed.createComponent(AusgabeVorschlagComponent);
    await stabilize(fixture);
  }

  function importButton(): HTMLButtonElement {
    return el(fixture).querySelector<HTMLButtonElement>('app-page-header button')!;
  }

  it('lädt die offenen Vorschläge und öffnet einen zum Bearbeiten', async () => {
    await render(vorschlag);

    expect(api.getAllAusgabeVorschlag).toHaveBeenCalledOnceWith(AusgabeVorschlagStatusDto.Offen);
    rows(fixture)[0].click();
    expect(router.navigate).toHaveBeenCalledWith(['/ausgabe-vorschlag/edit', 'v1']);
  });

  it('genehmigt ohne Rückfrage und lädt neu', async () => {
    await render(vorschlag);

    buttonByText(fixture, 'Genehmigen')!.click();
    await stabilize(fixture);

    expect(dialog.open).not.toHaveBeenCalled();
    expect(api.genehmigenAusgabeVorschlag).toHaveBeenCalledOnceWith('v1');
    expect(api.getAllAusgabeVorschlag).toHaveBeenCalledTimes(2);
  });

  it('fragt bei einem möglichen Duplikat nach', async () => {
    await render({ ...vorschlag, moeglichesDuplikat: true });
    bestaetigt = false;

    buttonByText(fixture, 'Genehmigen')!.click();
    expect(dialog.open).toHaveBeenCalled();
    expect(api.genehmigenAusgabeVorschlag).not.toHaveBeenCalled();

    bestaetigt = true;
    buttonByText(fixture, 'Genehmigen')!.click();
    expect(api.genehmigenAusgabeVorschlag).toHaveBeenCalledOnceWith('v1');
  });

  it('lehnt nur nach Bestätigung ab', async () => {
    await render(vorschlag);
    bestaetigt = false;
    buttonByText(fixture, 'Ablehnen')!.click();
    expect(api.ablehnenAusgabeVorschlag).not.toHaveBeenCalled();

    bestaetigt = true;
    buttonByText(fixture, 'Ablehnen')!.click();
    expect(api.ablehnenAusgabeVorschlag).toHaveBeenCalledOnceWith('v1');
  });

  it('meldet einen bereits bearbeiteten Vorschlag', async () => {
    await render(vorschlag);
    api.genehmigenAusgabeVorschlag.and.returnValue(throwError(() => new HttpErrorResponse({ status: 409 })));

    buttonByText(fixture, 'Genehmigen')!.click();

    expect(notification.error).toHaveBeenCalledWith('Der Vorschlag wurde bereits genehmigt oder abgelehnt.');
  });

  it('liest Dateien ein, meldet das Resultat und lädt neu', async () => {
    await render();
    api.importAusgabeVorschlag.and.returnValue(of({ importiert: 2, uebersprungen: 1, fehlerhaft: 0 }) as never);

    importButton().click();
    await stabilize(fixture);

    expect(notification.success).toHaveBeenCalledWith('Neu: 2, bereits importiert: 1');
    expect(api.getAllAusgabeVorschlag).toHaveBeenCalledTimes(2);
  });

  it('meldet Dateien, die nicht gespeichert werden konnten, als Fehler', async () => {
    await render();
    api.importAusgabeVorschlag.and.returnValue(of({ importiert: 0, uebersprungen: 0, fehlerhaft: 1 }) as never);

    importButton().click();

    expect(notification.error).toHaveBeenCalled();
  });
});
