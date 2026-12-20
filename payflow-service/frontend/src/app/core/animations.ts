import {
  animate,
  query,
  sequence,
  stagger,
  style,
  transition,
  trigger,
} from '@angular/animations';

/* ── page enter — used as host animation on every route component ── */
export const pageEnter = trigger('pageEnter', [
  transition(':enter', [
    style({ opacity: 0, transform: 'translateY(12px)' }),
    animate('380ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'translateY(0)' })),
  ]),
]);

/* ── staggered list — parent trigger, children must have [@listItem] ── */
export const listStagger = trigger('listStagger', [
  transition('* => *', [
    query(':enter', [
      style({ opacity: 0, transform: 'translateY(10px)' }),
      stagger('45ms', [
        animate('320ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'translateY(0)' })),
      ]),
    ], { optional: true }),
  ]),
]);

export const listItem = trigger('listItem', [
  transition(':enter', [
    style({ opacity: 0, transform: 'translateY(10px)' }),
    animate('320ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'translateY(0)' })),
  ]),
  transition(':leave', [
    animate('180ms ease-in', style({ opacity: 0, transform: 'translateY(-6px)' })),
  ]),
]);

/* ── card reveal with stagger — for summary cards, widgets ── */
export const cardStagger = trigger('cardStagger', [
  transition('* => *', [
    query(':enter', [
      style({ opacity: 0, transform: 'translateY(14px) scale(0.97)' }),
      stagger('60ms', [
        animate('360ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'translateY(0) scale(1)' })),
      ]),
    ], { optional: true }),
  ]),
]);

export const cardReveal = trigger('cardReveal', [
  transition(':enter', [
    style({ opacity: 0, transform: 'translateY(14px) scale(0.97)' }),
    animate('360ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'translateY(0) scale(1)' })),
  ]),
]);

/* ── alert / toast pop ── */
export const alertPop = trigger('alertPop', [
  transition(':enter', [
    style({ opacity: 0, transform: 'scale(0.92) translateY(-6px)' }),
    animate('260ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'scale(1) translateY(0)' })),
  ]),
  transition(':leave', [
    animate('180ms ease-in', style({ opacity: 0, transform: 'scale(0.95) translateY(-4px)' })),
  ]),
]);

/* ── success checkmark scale ── */
export const successPop = trigger('successPop', [
  transition(':enter', [
    sequence([
      style({ opacity: 0, transform: 'scale(0.5)' }),
      animate('400ms cubic-bezier(.34,1.56,.64,1)', style({ opacity: 1, transform: 'scale(1)' })),
    ]),
  ]),
]);

/* ── verified badge slide-in ── */
export const badgeSlide = trigger('badgeSlide', [
  transition(':enter', [
    style({ opacity: 0, transform: 'translateX(-8px)' }),
    animate('260ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, transform: 'translateX(0)' })),
  ]),
  transition(':leave', [
    animate('160ms ease-in', style({ opacity: 0, transform: 'translateX(-6px)' })),
  ]),
]);

/* ── hero balance number swap ── */
export const balanceSwap = trigger('balanceSwap', [
  transition(':enter', [
    style({ opacity: 0, filter: 'blur(6px)', transform: 'translateY(4px)' }),
    animate('280ms cubic-bezier(.22,1,.36,1)', style({ opacity: 1, filter: 'blur(0)', transform: 'translateY(0)' })),
  ]),
  transition(':leave', [
    animate('160ms ease-in', style({ opacity: 0, filter: 'blur(4px)', transform: 'translateY(-4px)' })),
  ]),
]);

/* ── skeleton → content fade ── */
export const skeletonFade = trigger('skeletonFade', [
  transition(':leave', [
    animate('220ms ease-out', style({ opacity: 0 })),
  ]),
  transition(':enter', [
    style({ opacity: 0 }),
    animate('300ms 80ms ease-out', style({ opacity: 1 })),
  ]),
]);
