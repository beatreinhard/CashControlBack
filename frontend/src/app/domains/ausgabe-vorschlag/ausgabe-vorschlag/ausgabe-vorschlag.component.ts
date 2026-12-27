import {HttpErrorResponse} from '@angular/common/http';
import {ChangeDetectionStrategy, Component, computed, DestroyRef, inject, signal} from '@angular/core';
import {rxResource, takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {MatButton} from '@angular/material/button';
import {MatDialog} from '@angular/material/dialog';
import {MatIcon} from '@angular/material/icon';
import {MatProgressSpinner} from '@angular/material/progress-spinner';
import {Router} from '@angular/router';
import {filter, finalize, Observable, of, switchMap} from 'rxjs';
import {
  AusgabeVorschlagControllerApi,
  AusgabeVorschlagDto,
  AusgabeVorschlagStatusDto,
  ImportResultatDto
} from '../../../generated';
import {NotificationService} from '../../../shared/notification.service';
import {PageHeaderComponent} from '../../../shared/page-header/page-header.component';
import {injectPersonOptions} from '../../../shared/person-options';
import {bestaetigeAblehnen$, bestaetigeDuplikat$, fehlerText} from '../ausgabe-vorschlag-dialoge';
import {AusgabeVorschlagListComponent} from '../ausgabe-vorschlag-list/ausgabe-vorschlag-list.component';

@Component({
  selector: 'app-ausgabe-vorschlag',
  imports: [
    AusgabeVorschlagListComponent,
    MatButton,
    MatIcon,
    MatProgressSpinner,
    PageHeaderComponent
  ],
  templateUrl: './ausgabe-vorschlag.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'cc-page' }
})
export class AusgabeVorschlagComponent {
  private readonly vorschlagController = inject(AusgabeVorschlagControllerApi);
  private readonly router = inject(Router);
  private readonly notification = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);

  private readonly vorschlaegeResource = rxResource({
    loader: () => this.vorschlagController.getAllAusgabeVorschlag(AusgabeVorschlagStatusDto.Offen)
  });

  protected readonly personen = injectPersonOptions().options;
  protected readonly vorschlaege = computed(() => this.vorschlaegeResource.value() ?? []);
  /** Nur beim ersten Laden: Beim Aktualisieren bleibt die Tabelle stehen. */
  protected readonly loading = computed(() =>
    this.vorschlaegeResource.isLoading() && !this.vorschlaegeResource.value()
  );
  protected readonly error = computed(() =>
    this.vorschlaegeResource.error() ? 'Konnte Vorschläge nicht laden.' : null
  );
  protected readonly isImporting = signal(false);
  protected readonly isSaving = signal(false);

  protected importieren(): void {
    if (this.isImporting()) return;
    this.isImporting.set(true);

    this.vorschlagController.importAusgabeVorschlag()
      .pipe(
        finalize(() => this.isImporting.set(false)),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: resultat => {
          this.meldeResultat(resultat);
          this.vorschlaegeResource.reload();
        },
        error: (e: unknown) => this.notification.error(
          e instanceof HttpErrorResponse && e.status === 409
            ? 'Es läuft bereits ein Import.'
            : 'Die Dateien konnten nicht eingelesen werden. Ist das Import-Verzeichnis vorhanden?'
        )
      });
  }

  protected bearbeiten(id: string): void {
    this.router.navigate(['/ausgabe-vorschlag/edit', id]);
  }

  protected genehmigen(vorschlag: AusgabeVorschlagDto): void {
    const bestaetigt$ = vorschlag.moeglichesDuplikat ? bestaetigeDuplikat$(this.dialog) : of(true);
    this.ausfuehren(
      bestaetigt$,
      () => this.vorschlagController.genehmigenAusgabeVorschlag(vorschlag.id),
      'Ausgabe wurde verbucht.',
      'Fehler beim Genehmigen des Vorschlags.'
    );
  }

  protected ablehnen(vorschlag: AusgabeVorschlagDto): void {
    this.ausfuehren(
      bestaetigeAblehnen$(this.dialog),
      () => this.vorschlagController.ablehnenAusgabeVorschlag(vorschlag.id),
      'Vorschlag wurde abgelehnt.',
      'Fehler beim Ablehnen des Vorschlags.'
    );
  }

  private ausfuehren(bestaetigt$: Observable<boolean>, aktion: () => Observable<unknown>,
                     erfolg: string, fehler: string): void {
    if (this.isSaving()) return;

    bestaetigt$
      .pipe(
        filter(bestaetigt => bestaetigt),
        switchMap(() => {
          this.isSaving.set(true);
          return aktion().pipe(finalize(() => this.isSaving.set(false)));
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: () => {
          this.notification.success(erfolg);
          this.vorschlaegeResource.reload();
        },
        error: (e: unknown) => {
          this.notification.error(fehlerText(e, fehler));
          this.vorschlaegeResource.reload();
        }
      });
  }

  private meldeResultat({ importiert, uebersprungen, fehlerhaft }: ImportResultatDto): void {
    const text = `Neu: ${importiert}, bereits importiert: ${uebersprungen}`;
    if (fehlerhaft > 0) {
      this.notification.error(`${text}, nicht gespeichert: ${fehlerhaft} (siehe Log)`);
    } else {
      this.notification.success(text);
    }
  }
}
