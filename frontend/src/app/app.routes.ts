import {Routes} from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./domains/dashboard/dashboard/dashboard.component').then(m => m.DashboardComponent)
  },
  { path: 'person', loadChildren: () => import('./domains/person/person.routes').then(m => m.PERSON_ROUTES) },
  { path: 'ausgabe', loadChildren: () => import('./domains/ausgabe/ausgabe.routes').then(m => m.AUSGABE_ROUTES) },
  { path: 'ausgabe-vorschlag', loadChildren: () => import('./domains/ausgabe-vorschlag/ausgabe-vorschlag.routes').then(m => m.AUSGABE_VORSCHLAG_ROUTES) },
  { path: 'vergabung', loadChildren: () => import('./domains/vergabung/vergabung.routes').then(m => m.VERGABUNG_ROUTES) },
  { path: 'schuld', loadChildren: () => import('./domains/schuld/schuld.routes').then(m => m.SCHULD_ROUTES) },
  { path: 'kosten', loadChildren: () => import('./domains/kosten/kosten.routes').then(m => m.KOSTEN_ROUTES) },
  { path: 'beruf', loadChildren: () => import('./domains/beruf/beruf.routes').then(m => m.BERUF_ROUTES) },
  { path: 'erbschaft', loadChildren: () => import('./domains/erbschaft/erbschaft.routes').then(m => m.ERBSCHAFT_ROUTES) },
  { path: 'grundstueckunterhalt', loadChildren: () => import('./domains/grundstueckunterhalt/grundstueckunterhalt.routes').then(m => m.GRUNDSTUECKUNTERHALT_ROUTES) },
  { path: 'vermoegenswert', loadChildren: () => import('./domains/vermoegenswert/vermoegenswert.routes').then(m => m.VERMOEGENSWERT_ROUTES) },
  {
    path: 'reporting',
    loadComponent: () => import('./domains/reporting/reporting/reporting.component').then(m => m.ReportingComponent)
  },
];
