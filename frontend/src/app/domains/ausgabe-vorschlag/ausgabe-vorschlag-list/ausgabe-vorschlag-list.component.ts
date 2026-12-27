import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  input,
  output,
  viewChild
} from '@angular/core';
import {DatePipe, DecimalPipe} from '@angular/common';
import {MatButton} from '@angular/material/button';
import {MatIcon} from '@angular/material/icon';
import {MatPaginator} from '@angular/material/paginator';
import {MatSort, MatSortHeader} from '@angular/material/sort';
import {
  MatCell,
  MatCellDef,
  MatColumnDef,
  MatHeaderCell,
  MatHeaderCellDef,
  MatHeaderRow,
  MatHeaderRowDef,
  MatNoDataRow,
  MatRow,
  MatRowDef,
  MatTable,
  MatTableDataSource
} from '@angular/material/table';
import {AusgabeKategorieDto, AusgabeVorschlagDto} from '../../../generated';
import {SelectOption} from '../../../shared/person-options';
import {kategorieMeta} from '../../ausgabe/ausgabe-kategorie-meta';

@Component({
  selector: 'app-ausgabe-vorschlag-list',
  imports: [
    DatePipe,
    DecimalPipe,
    MatButton,
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatHeaderRow,
    MatHeaderRowDef,
    MatIcon,
    MatNoDataRow,
    MatPaginator,
    MatRow,
    MatRowDef,
    MatSort,
    MatSortHeader,
    MatTable
  ],
  templateUrl: './ausgabe-vorschlag-list.component.html',
  styleUrl: './ausgabe-vorschlag-list.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AusgabeVorschlagListComponent implements AfterViewInit {
  readonly items = input.required<AusgabeVorschlagDto[]>();
  readonly personen = input<SelectOption[]>([]);
  readonly disabled = input(false);
  readonly vorschlagSelected = output<string>();
  readonly genehmigen = output<AusgabeVorschlagDto>();
  readonly ablehnen = output<AusgabeVorschlagDto>();

  private readonly paginator = viewChild.required(MatPaginator);
  private readonly sort = viewChild.required(MatSort);
  private readonly personNamen = computed(() => new Map(this.personen().map(p => [p.value, p.viewValue])));

  protected readonly displayedColumns: string[] = ['datum', 'empfaenger', 'zahlender', 'kategorie', 'betrag', 'aktionen'];
  protected readonly dataSource = new MatTableDataSource<AusgabeVorschlagDto>([]);

  constructor() {
    // Sortierung nach angezeigtem Namen statt nach Personen-ID
    this.dataSource.sortingDataAccessor = (row, column) =>
      column === 'zahlender'
        ? this.personName(row.zahlender).toLowerCase()
        : (row as unknown as Record<string, string | number>)[column] ?? '';

    // Bridge: Signal -> imperatives API von MatTableDataSource
    effect(() => {
      this.dataSource.data = this.items();
    });
  }

  ngAfterViewInit(): void {
    this.dataSource.paginator = this.paginator();
    this.dataSource.sort = this.sort();
  }

  protected meta(kategorie: AusgabeKategorieDto | undefined) {
    return kategorieMeta(kategorie);
  }

  protected personName(id: string | undefined): string {
    return id ? this.personNamen().get(id) ?? '' : '';
  }

  /** Gleiche Regel wie im Formular: Beträge <= 0 müssen zuerst korrigiert werden. */
  protected kannGenehmigen(vorschlag: AusgabeVorschlagDto): boolean {
    return vorschlag.vollstaendig && (vorschlag.betrag ?? 0) > 0;
  }

  protected selectRow(vorschlag: AusgabeVorschlagDto): void {
    this.vorschlagSelected.emit(vorschlag.id);
  }
}
