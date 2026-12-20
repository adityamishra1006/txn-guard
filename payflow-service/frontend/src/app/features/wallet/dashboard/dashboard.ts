import {Component, HostBinding, OnDestroy, OnInit, signal, computed} from '@angular/core';
import {CommonModule} from '@angular/common';
import {RouterLink} from '@angular/router';
import {FormsModule} from '@angular/forms';
import {AuthService} from '../../../core/service/auth/auth-service';
import {WalletService} from '../../../core/service/wallet/wallet-service';
import {ThemeService} from '../../../core/service/theme/theme';
import {TransactionService} from '../../../core/service/transaction/transaction-service';
import {TransactionResponse} from '../../../core/models/transaction.model';
import {
  alertPop, balanceSwap, cardReveal, cardStagger,
  listItem, listStagger, pageEnter, successPop,
} from '../../../core/animations';

@Component({
  selector: 'app-dashboard',
  imports: [CommonModule, RouterLink, FormsModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
  animations: [pageEnter, listStagger, listItem, cardStagger, cardReveal, alertPop, successPop, balanceSwap],
})
export class Dashboard implements OnInit, OnDestroy {
  @HostBinding('@pageEnter') readonly pageAnim = true;
  readonly Math = Math;
  loading         = signal(true);
  errorMessage    = signal<string | null>(null);
  balance         = signal<number | null>(null);
  currency        = signal<string>('INR');
  creatingWallet  = signal(false);
  recentTxns      = signal<TransactionResponse[]>([]);
  balanceVisible  = signal(true);
  copied          = signal(false);
  lastUpdated     = signal<Date | null>(null);
  displayValues   = signal<number[]>([0, 0, 0, 0]);

  // Nav state
  navSearch       = '';
  searchFocused   = signal(false);
  notifOpen       = signal(false);
  profileOpen     = signal(false);

  // Notifications
  notifications = [
    { id:1, icon:'💸', title:'₹500 received from Rahul', time:'2 min ago',  color:'#10b981', read:false },
    { id:2, icon:'🔔', title:'Bill payment due tomorrow',  time:'1 hr ago',  color:'#f59e0b', read:false },
    { id:3, icon:'✅', title:'Transfer of ₹1,200 success', time:'3 hrs ago', color:'#6366f1', read:true  },
  ];
  get unreadNotifs() { return this.notifications.filter(n => !n.read).length; }
  clearNotifs() { this.notifications = this.notifications.map(n => ({...n, read:true})); }

  // Savings goal
  readonly savingsGoalTarget  = 50000;
  readonly savingsGoalCurrent = 32500;
  get savingsGoalPct() { return Math.round((this.savingsGoalCurrent / this.savingsGoalTarget) * 100); }

  // Security score
  readonly securityItems = [
    { label:'2FA Enabled',        ok:true  },
    { label:'Strong Password',    ok:true  },
    { label:'Email Verified',     ok:true  },
    { label:'Device Trusted',     ok:false },
  ];
  get securityScore() { return Math.round((this.securityItems.filter(i => i.ok).length / this.securityItems.length) * 100); }
  get securityLabel() { return this.securityScore >= 80 ? 'Strong' : this.securityScore >= 60 ? 'Good' : 'Weak'; }

  // Upcoming bills
  readonly upcomingBills = [
    { name:'Netflix',     icon:'🎬', color:'#ef4444', due:'Jan 28', amount:649,  urgent:true  },
    { name:'Electricity', icon:'⚡', color:'#f59e0b', due:'Feb 2',  amount:1200, urgent:false },
    { name:'Internet',    icon:'🌐', color:'#6366f1', due:'Feb 5',  amount:999,  urgent:false },
    { name:'Gym',         icon:'💪', color:'#10b981', due:'Feb 10', amount:1500, urgent:false },
  ];

  // Rewards
  readonly rewardPoints = 4250;
  readonly rewardItems = [
    { icon:'💰', label:'Cashback earned',  value:'₹212' },
    { icon:'🎁', label:'Referral bonus',   value:'500 pts' },
    { icon:'🏆', label:'Monthly streak',   value:'12 days' },
  ];

  // Beneficiaries
  readonly beneficiaries = [
    { name:'Rahul Sharma',  initials:'RS', color:'#6366f1', lastAmt:2000, lastDate:'2 days ago' },
    { name:'Priya Patel',   initials:'PP', color:'#10b981', lastAmt:500,  lastDate:'5 days ago' },
    { name:'Amit Kumar',    initials:'AK', color:'#f59e0b', lastAmt:1500, lastDate:'1 week ago' },
    { name:'Sneha Reddy',   initials:'SR', color:'#8b5cf6', lastAmt:800,  lastDate:'2 weeks ago'},
  ];

  // Card stats
  readonly cardStats = [
    { label:'Transactions', value:'48' },
    { label:'This Month',   value:'₹12k' },
    { label:'Cashback',     value:'₹212' },
  ];

  private animationFrames: number[] = [];
  private clockInterval: ReturnType<typeof setInterval> | null = null;

  constructor(
    public  authService:        AuthService,
    public  walletService:      WalletService,
    public  themeService:       ThemeService,
    private transactionService: TransactionService
  ) {}

  ngOnInit(): void {
    const walletId = this.walletService.walletId();
    if (walletId) {
      this.fetchBalance(walletId);
    } else {
      this.walletService.getMyWallet().subscribe({
        next: (wallet) => {
          localStorage.setItem('payflow_wallet_id', wallet.walletId);
          this.walletService.walletId.set(wallet.walletId);
          this.balance.set(wallet.balance);
          this.currency.set(wallet.currency);
          this.lastUpdated.set(new Date());
          this.loading.set(false);
          this.startClock();
          this.fetchRecentTxns(wallet.walletId);
        },
        error: () => this.loading.set(false)
      });
    }
  }

  ngOnDestroy(): void {
    this.animationFrames.forEach(id => cancelAnimationFrame(id));
    if (this.clockInterval) clearInterval(this.clockInterval);
  }

  get summaryCards() {
    const txns   = this.recentTxns();
    const id     = this.walletService.walletId();
    const totalIn  = txns.filter(t => t.destWalletId === id && t.status === 'SUCCESS').reduce((s,t) => s + t.amount, 0);
    const totalOut = txns.filter(t => t.sourceWalletId === id && t.status === 'SUCCESS').reduce((s,t) => s + t.amount, 0);
    const net      = totalIn - totalOut;
    const success  = txns.filter(t => t.status === 'SUCCESS').length;
    const total    = txns.length || 1;
    const successPct = Math.round((success / total) * 100);
    const inPct  = totalIn  > 0 ? Math.min(100, Math.round((totalIn  / (totalIn + totalOut || 1)) * 100)) : 0;
    const outPct = totalOut > 0 ? Math.min(100, Math.round((totalOut / (totalIn + totalOut || 1)) * 100)) : 0;
    const netPct = Math.min(100, Math.abs(net) > 0 ? Math.round((Math.abs(net) / (totalIn || 1)) * 100) : 0);
    return [
      { label: 'Money In',     value: totalIn,    pct: inPct,      trend: 'up',                          theme: 'green',  icon: 'in',   suffix: '₹' },
      { label: 'Money Out',    value: totalOut,   pct: outPct,     trend: 'down',                        theme: 'red',    icon: 'out',  suffix: '₹' },
      { label: 'Net Flow',     value: net,        pct: netPct,     trend: net >= 0 ? 'up' : 'down',      theme: net >= 0 ? 'green' : 'red', icon: 'net', suffix: '₹' },
      { label: 'Success Rate', value: successPct, pct: successPct, trend: successPct >= 80 ? 'up' : 'down', theme: 'accent', icon: 'rate', suffix: '%' },
    ];
  }

  get txnTypeBreakdown() {
    const txns = this.recentTxns();
    const total = txns.reduce((s, t) => s + t.amount, 0) || 1;
    return [
      { label: 'Transfers', type: 'TRANSFER', color: 'var(--accent)',  colorRaw: '#6366f1' },
      { label: 'Payments',  type: 'PAYMENT',  color: 'var(--violet)',  colorRaw: '#8b5cf6' },
      { label: 'Top-ups',   type: 'TOPUP',    color: 'var(--green)',   colorRaw: '#10b981' },
      { label: 'Refunds',   type: 'REFUND',   color: 'var(--cyan)',    colorRaw: '#06b6d4' },
    ].map(item => {
      const filtered = txns.filter(t => t.type === item.type);
      const amt = filtered.reduce((s, t) => s + t.amount, 0);
      const count = filtered.length;
      const pct = total > 0 ? (amt / total) * 100 : 0;
      return { ...item, amt, count, pct };
    });
  }

  get walletHealthScore(): number {
    const txns = this.recentTxns();
    if (!txns.length) return 0;
    const successRate = txns.filter(t => t.status === 'SUCCESS').length / txns.length;
    const id = this.walletService.walletId();
    const totalIn  = txns.filter(t => t.destWalletId === id && t.status === 'SUCCESS').reduce((s,t) => s + t.amount, 0);
    const totalOut = txns.filter(t => t.sourceWalletId === id && t.status === 'SUCCESS').reduce((s,t) => s + t.amount, 0);
    const flowScore = totalIn > 0 ? Math.min(1, totalIn / (totalIn + totalOut)) : 0.5;
    return Math.round((successRate * 0.6 + flowScore * 0.4) * 100);
  }

  get healthLabel(): string {
    const s = this.walletHealthScore;
    if (s >= 80) return 'Excellent';
    if (s >= 60) return 'Good';
    if (s >= 40) return 'Fair';
    return 'Needs attention';
  }

  get healthColor(): string {
    const s = this.walletHealthScore;
    if (s >= 80) return 'var(--green-t)';
    if (s >= 60) return 'var(--accent-t)';
    if (s >= 40) return 'var(--amber-t)';
    return 'var(--red-t)';
  }

  get healthBg(): string {
    const s = this.walletHealthScore;
    if (s >= 80) return 'var(--green-m)';
    if (s >= 60) return 'var(--accent-m)';
    if (s >= 40) return 'var(--amber-m)';
    return 'var(--red-m)';
  }

  get avgTxnSize(): number {
    const txns = this.recentTxns().filter(t => t.status === 'SUCCESS');
    if (!txns.length) return 0;
    return txns.reduce((s, t) => s + t.amount, 0) / txns.length;
  }

  get topTxnType(): string {
    const txns = this.recentTxns();
    if (!txns.length) return '—';
    const counts: Record<string, number> = {};
    txns.forEach(t => counts[t.type] = (counts[t.type] || 0) + 1);
    return Object.entries(counts).sort((a, b) => b[1] - a[1])[0]?.[0] ?? '—';
  }

  private animateCounter(index: number, target: number): void {
    if (this.animationFrames[index]) cancelAnimationFrame(this.animationFrames[index]);
    const start    = performance.now();
    const duration = 900;
    const step = (now: number) => {
      const p    = Math.min((now - start) / duration, 1);
      const ease = 1 - Math.pow(1 - p, 3);
      const current = this.displayValues().slice();
      current[index] = (target) * ease;
      this.displayValues.set(current);
      if (p < 1) this.animationFrames[index] = requestAnimationFrame(step);
    };
    this.animationFrames[index] = requestAnimationFrame(step);
  }

  private startClock(): void {
    if (this.clockInterval) clearInterval(this.clockInterval);
    this.clockInterval = setInterval(() => {
      if (this.lastUpdated()) this.lastUpdated.set(new Date(this.lastUpdated()!.getTime()));
    }, 1000);
  }

  toggleBalance(): void { this.balanceVisible.set(!this.balanceVisible()); }

  copyWalletId(): void {
    const id = this.walletService.walletId();
    if (!id) return;
    navigator.clipboard.writeText(id).then(() => {
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 2000);
    });
  }

  fetchBalance(walletId: string): void {
    this.loading.set(true);
    this.walletService.getBalance(walletId).subscribe({
      next: (res) => {
        this.balance.set(res.amount);
        this.currency.set(res.currency);
        this.lastUpdated.set(new Date());
        this.loading.set(false);
        this.startClock();
        this.fetchRecentTxns(walletId);
      },
      error: () => {
        this.walletService.clearWallet();
        this.walletService.getMyWallet().subscribe({
          next: (wallet) => {
            localStorage.setItem('payflow_wallet_id', wallet.walletId);
            this.walletService.walletId.set(wallet.walletId);
            this.balance.set(wallet.balance);
            this.currency.set(wallet.currency);
            this.lastUpdated.set(new Date());
            this.loading.set(false);
            this.startClock();
            this.fetchRecentTxns(wallet.walletId);
          },
          error: () => this.loading.set(false)
        });
      }
    });
  }

  fetchRecentTxns(walletId: string): void {
    this.transactionService.getHistory(walletId, 0, 10).subscribe({
      next: (res) => {
        this.recentTxns.set(res.content);
        setTimeout(() => {
          const cards = this.summaryCards;
          cards.forEach((c, i) => this.animateCounter(i, c.value));
        }, 80);
      },
      error: () => {}
    });
  }

  get totalIn(): number {
    const id = this.walletService.walletId();
    return this.recentTxns().filter(t => t.destWalletId === id && t.status === 'SUCCESS').reduce((s, t) => s + t.amount, 0);
  }

  get totalOut(): number {
    const id = this.walletService.walletId();
    return this.recentTxns().filter(t => t.sourceWalletId === id && t.status === 'SUCCESS').reduce((s, t) => s + t.amount, 0);
  }

  txnIcon(type: string): string {
    const map: Record<string, string> = {
      TOPUP: 'ico-green', TRANSFER: 'ico-accent', PAYMENT: 'ico-violet', REFUND: 'ico-cyan',
    };
    return map[type] ?? 'ico-blue';
  }

  isCredit(txn: TransactionResponse): boolean {
    return txn.destWalletId === this.walletService.walletId();
  }

  txnCounterparty(txn: TransactionResponse): string {
    if (txn.type === 'TOPUP') return 'Top-up';
    if (this.isCredit(txn)) return txn.sourceUserName || txn.sourceUserEmail || 'External';
    return txn.destUserName || txn.destUserEmail || 'External';
  }

  statusColor(status: string): string {
    const map: Record<string, string> = {
      SUCCESS: 'var(--green-t)', PENDING: 'var(--amber-t)', FAILED: 'var(--red-t)', REVERSED: 'var(--ts)'
    };
    return map[status] ?? 'var(--ts)';
  }

  statusBg(status: string): string {
    const map: Record<string, string> = {
      SUCCESS: 'var(--green-m)', PENDING: 'var(--amber-m)', FAILED: 'var(--red-m)', REVERSED: 'var(--surf3)'
    };
    return map[status] ?? 'var(--surf3)';
  }

  get userInitials(): string {
    const name = this.authService.currentUser()?.name ?? '';
    return name.split(' ').map(w => w[0]).join('').slice(0, 2).toUpperCase();
  }

  onCreateWallet(): void {
    this.creatingWallet.set(true);
    this.walletService.createWallet({ currency: 'INR' }).subscribe({
      next: (res) => {
        this.balance.set(res.balance);
        this.currency.set(res.currency);
        this.lastUpdated.set(new Date());
        this.creatingWallet.set(false);
      },
      error: () => {
        this.errorMessage.set('Could not create wallet');
        this.creatingWallet.set(false);
      }
    });
  }

  logout(): void { this.authService.logout(); }

  onActionClick(event: MouseEvent): void {
    const el = (event.currentTarget as HTMLElement);
    const ripple = document.createElement('span');
    ripple.className = 'db-action-ripple';
    const rect = el.getBoundingClientRect();
    ripple.style.left = `${event.clientX - rect.left - 30}px`;
    ripple.style.top  = `${event.clientY - rect.top  - 30}px`;
    el.appendChild(ripple);
    ripple.addEventListener('animationend', () => ripple.remove());
  }
}
