import {Routes} from '@angular/router';

export const AUSGABE_VORSCHLAG_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./ausgabe-vorschlag/ausgabe-vorschlag.component').then(m => m.AusgabeVorschlagComponent)
  },
  {
    path: 'edit/:vorschlagId',
    loadComponent: () => import('./ausgabe-vorschlag-edit/ausgabe-vorschlag-edit.component').then(m => m.AusgabeVorschlagEditComponent)
  }
];
