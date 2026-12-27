import {ChangeDetectionStrategy, Component, computed, DestroyRef, effect, inject, input, signal} from '@angular/core';
import {rxResource, takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {FormBuilder, FormControl, FormGroup, ReactiveFormsModule, Validators} from '@angular/forms';
import {MatAnchor, MatButton} from '@angular/material/button';
import {MatCard, MatCardActions, MatCardContent, MatCardTitle} from '@angular/material/card';
import {MatOption} from '@angular/material/core';
import {MatDatepicker, MatDatepickerInput, MatDatepickerToggle} from '@angular/material/datepicker';
import {MatDialog} from '@angular/material/dialog';
import {MatError, MatFormField, MatHint, MatLabel, MatPrefix, MatSuffix} from '@angular/material/form-field';
import {MatIcon} from '@angular/material/icon';
import {MatInput} from '@angular/material/input';
import {MatProgressBar} from '@angular/material/progress-bar';
import {MatSelect} from '@angular/material/select';
import {Router, RouterLink} from '@angular/router';
import {filter, finalize, map, Observable, of, switchMap} from 'rxjs';
import {
  AusgabeKategorieDto,
  AusgabeVorschlagControllerApi,
  AusgabeVorschlagDto,
  AusgabeVorschlagKorrekturDto,
  AusgabeVorschlagStatusDto
} from '../../../generated';
import {parseBackendDate, toBackendDate} from '../../../shared/date-utils';
import {NotificationService} from '../../../shared/notification.service';
import {PageHeaderComponent} from '../../../shared/page-header/page-header.component';
import {injectPersonOptions} from '../../../shared/person-options';
import {kategorieMeta} from '../../ausgabe/ausgabe-kategorie-meta';
import {bestaetigeAblehnen$, bestaetigeDuplikat$, fehlerText} from '../ausgabe-vorschlag-dialoge';

const MAX_TEXT_LENGTH = 255;

type VorschlagForm = FormGroup<{
  datum: FormControl<Date | null>;
  zahlender: FormControl<string | null>;
  empfaenger: FormControl<string>;
  kategorie: FormControl<AusgabeKategorieDto | null>;
  text: FormControl<string>;
  betrag: FormControl<number | null>;
}>;

@Component({
  selector: 'app-ausgabe-vorschlag-edit',
  imports: [
    MatAnchor,
    MatButton,
    MatCard,
    MatCardActions,
    MatCardContent,
    MatCardTitle,
    MatDatepicker,
    MatDatepickerInput,
    MatDatepickerToggle,
    MatError,
    MatFormField,
    MatHint,
    MatIcon,
    MatInput,
    MatLabel,
    MatOption,
    MatPrefix,
    MatProgressBar,
    MatSelect,
    MatSuffix,
    PageHeaderComponent,
    ReactiveFormsModule,
    RouterLink
  ],
  templateUrl: './ausgabe-vorschlag-edit.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'cc-page' }
})
export class AusgabeVorschlagEditComponent {
  readonly vorschlagId = input.required<string>();

  private readonly fb = inject(FormBuilder);
  private readonly vorschlagController = inject(AusgabeVorschlagControllerApi);
  private readonly router = inject(Router);
  private readonly notification = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly destroyRef = inject(DestroyRef);

  private readonly vorschlagResource = rxResource({
    request: () => this.vorschlagId(),
    loader: ({ request: id }) => this.vorschlagController.getAusgabeVorschlagById(id)
  });

  private readonly personOptions = injectPersonOptions();

  protected readonly kategorien = Object.values(AusgabeKategorieDto);
  protected readonly zahlender = this.personOptions.options;
  protected readonly zahlenderError = this.personOptions.error;

  protected readonly vorschlag = computed(() => this.vorschlagResource.value());
  protected readonly isLoading = this.vorschlagResource.isLoading;
  protected readonly isSaving = signal(false);
  protected readonly loadError = computed(() =>
    this.vorschlagResource.error() ? 'Der Vorschlag konnte nicht geladen werden.' : null
  );
  /** Genehmigte und abgelehnte Vorschläge lassen sich nur noch ansehen. */
  protected readonly istOffen = computed(() => this.vorschlag()?.status === AusgabeVorschlagStatusDto.Offen);
  protected readonly gesperrt = computed(() => this.isSaving() || this.isLoading() || !this.istOffen());

  protected readonly maxTextLength = MAX_TEXT_LENGTH;
  protected readonly form: VorschlagForm = this.buildForm();
  protected readonly meta = kategorieMeta;

  constructor() {
    // Bridge: Resource-Signal -> imperatives Reactive-Forms-API
    effect(() => {
      const vorschlag = this.vorschlag();
      if (!vorschlag) return;
      this.resetFormFromDto(vorschlag);
      if (this.istOffen()) {
        this.form.enable();
      } else {
        this.form.disable();
      }
    });
  }

  /** Ein Vorschlag darf unvollständig gespeichert werden, ungültige Werte aber nicht. */
  save(): void {
    if (this.gesperrt()) return;
    if (this.hatUngueltigeWerte()) {
      this.form.markAllAsTouched();
      return;
    }
    this.ausfuehren(this.korrigiere$(), 'Vorschlag wurde gespeichert.', 'Fehler beim Speichern des Vorschlags.');
  }

  saveUndGenehmigen(): void {
    if (this.gesperrt()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const id = this.vorschlagId();
    const genehmigt$ = this.korrigiere$().pipe(
      // Erst nach dem Speichern prüfen: Die Korrektur kann ein Duplikat ergeben oder beheben
      switchMap(() => this.vorschlagController.getAusgabeVorschlagById(id)),
      switchMap(({ moeglichesDuplikat }) => moeglichesDuplikat ? bestaetigeDuplikat$(this.dialog) : of(true)),
      filter(bestaetigt => {
        if (!bestaetigt) this.notification.success('Vorschlag wurde gespeichert, aber nicht genehmigt.');
        return bestaetigt;
      }),
      switchMap(() => this.vorschlagController.genehmigenAusgabeVorschlag(id))
    );
    this.ausfuehren(genehmigt$, 'Ausgabe wurde verbucht.', 'Fehler beim Genehmigen des Vorschlags.');
  }

  ablehnen(): void {
    if (this.gesperrt()) return;

    const abgelehnt$ = bestaetigeAblehnen$(this.dialog).pipe(
      filter(bestaetigt => bestaetigt),
      switchMap(() => this.vorschlagController.ablehnenAusgabeVorschlag(this.vorschlagId()))
    );
    this.ausfuehren(abgelehnt$, 'Vorschlag wurde abgelehnt.', 'Fehler beim Ablehnen des Vorschlags.');
  }

  // -----------------------
  // private Methoden
  // -----------------------

  private ausfuehren(aktion$: Observable<unknown>, erfolg: string, fehler: string): void {
    this.isSaving.set(true);
    aktion$
      .pipe(
        finalize(() => this.isSaving.set(false)),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: () => {
          this.notification.success(erfolg);
          this.router.navigate(['/ausgabe-vorschlag']);
        },
        error: (e: unknown) => this.notification.error(fehlerText(e, fehler))
      });
  }

  private korrigiere$(): Observable<true> {
    return this.vorschlagController
      .updateAusgabeVorschlag(this.vorschlagId(), this.buildDtoFromForm())
      .pipe(map(() => true as const));
  }

  private hatUngueltigeWerte(): boolean {
    return Object.values(this.form.controls)
      .some(control => Object.keys(control.errors ?? {}).some(fehler => fehler !== 'required'));
  }

  private buildForm(): VorschlagForm {
    return this.fb.group({
      datum: this.fb.control<Date | null>(null, [Validators.required]),
      zahlender: this.fb.control<string | null>(null),
      empfaenger: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(MAX_TEXT_LENGTH)]),
      kategorie: this.fb.control<AusgabeKategorieDto | null>(null, [Validators.required]),
      text: this.fb.nonNullable.control('', [Validators.maxLength(MAX_TEXT_LENGTH)]),
      betrag: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.01)])
    });
  }

  private resetFormFromDto(vorschlag: AusgabeVorschlagDto): void {
    this.form.reset({
      datum: parseBackendDate(vorschlag.datum),
      zahlender: vorschlag.zahlender ?? null,
      empfaenger: vorschlag.empfaenger ?? '',
      kategorie: vorschlag.kategorie ?? null,
      text: vorschlag.text ?? '',
      betrag: vorschlag.betrag ?? null
    });
  }

  /** Das Backend ersetzt alle Felder, darum immer alle mitschicken. */
  private buildDtoFromForm(): AusgabeVorschlagKorrekturDto {
    const raw = this.form.getRawValue();

    return {
      datum: toBackendDate(raw.datum),
      zahlender: raw.zahlender ?? undefined,
      empfaenger: raw.empfaenger.trim() || undefined,
      kategorie: raw.kategorie ?? undefined,
      text: raw.text.trim(),
      betrag: raw.betrag === null ? undefined : Number(raw.betrag)
    };
  }
}
