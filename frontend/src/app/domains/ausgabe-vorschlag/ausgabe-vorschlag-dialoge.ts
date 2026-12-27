import {HttpErrorResponse} from '@angular/common/http';
import {MatDialog} from '@angular/material/dialog';
import {map, Observable} from 'rxjs';
import {ConfirmDialogComponent, ConfirmDialogData} from '../../shared/confirm-dialog/confirm-dialog.component';

function bestaetige$(dialog: MatDialog, data: ConfirmDialogData): Observable<boolean> {
  return dialog
    .open<ConfirmDialogComponent, ConfirmDialogData, boolean>(ConfirmDialogComponent, { data })
    .afterClosed()
    .pipe(map(confirmed => confirmed === true));
}

export function bestaetigeAblehnen$(dialog: MatDialog): Observable<boolean> {
  return bestaetige$(dialog, {
    title: 'Vorschlag ablehnen',
    message: 'Soll dieser Vorschlag abgelehnt werden? Das lässt sich nicht rückgängig machen.',
    confirmLabel: 'Ablehnen'
  });
}

export function bestaetigeDuplikat$(dialog: MatDialog): Observable<boolean> {
  return bestaetige$(dialog, {
    title: 'Möglicherweise schon erfasst',
    message: 'Es gibt bereits eine Ausgabe oder einen anderen Vorschlag mit gleichem Datum, Betrag und Empfänger. Trotzdem genehmigen?',
    confirmLabel: 'Trotzdem genehmigen'
  });
}

/** 409 heisst: in der Zwischenzeit genehmigt oder abgelehnt, z.B. in einem anderen Tab. */
export function fehlerText(error: unknown, standard: string): string {
  return error instanceof HttpErrorResponse && error.status === 409
    ? 'Der Vorschlag wurde bereits genehmigt oder abgelehnt.'
    : standard;
}
