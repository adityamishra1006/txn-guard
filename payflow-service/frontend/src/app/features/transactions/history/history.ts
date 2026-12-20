import {Component, HostBinding, OnInit, signal} from '@angular/core';
import {TransactionResponse} from '../../../core/models/transaction.model';
import {CommonModule} from '@angular/common';
import {RouterLink} from '@angular/router';
import {AgGridAngular} from 'ag-grid-angular';
import {ColDef} from 'ag-grid-community';
import {TransactionService} from '../../../core/service/transaction/transaction-service';
import {WalletService} from '../../../core/service/wallet/wallet-service';
import {ThemeService} from '../../../core/service/theme/theme';
import {alertPop, pageEnter, skeletonFade, successPop} from '../../../core/animations';

@Component({
  selector: 'app-history',
  standalone: true,
  imports: [CommonModule, RouterLink, AgGridAngular],
  templateUrl: './history.html',
  styleUrl: './history.css',
  animations: [pageEnter, alertPop, successPop, skeletonFade],
})
export class History implements OnInit{
  @HostBinding('@pageEnter') readonly pageAnim = true;
  loading = signal(true);
  errorMessage = signal<string | null>(null);
  successMessage  = signal<string | null>(null);
  rowData = signal<TransactionResponse[]>([]);
  refundingId  = signal<string | null>(null);

  colDefs: ColDef[] = [
    {
      field: 'createdAt',
      headerName: 'Date',
      flex: 1.2,
      valueFormatter: (params) => new Date(params.value).toLocaleString('en-IN')
    },
    { field: 'type', headerName: 'Type', flex: 0.8 },
    {
      field: 'status',
      headerName: 'Status',
      flex: 0.8,
      cellRenderer: (params: any) => {
        const status = params.value;
        const colorMap: Record<string, string> = {
          SUCCESS: '#34d399',
          PENDING: '#fbbf24',
          FAILED: '#f87171',
          REVERSED: '#9ca3af'
        };
        return `<span style="color: ${colorMap[status] || '#f4f4f5'}; font-weight: 600;">${status}</span>`;
      }
    },
    {
      field: 'amount',
      headerName: 'Amount (₹)',
      flex: 1,
      valueFormatter: (params) => Number(params.value).toLocaleString('en-IN', { minimumFractionDigits: 2 })
    },
    {
      headerName: 'From',
      flex: 1.3,
      valueGetter: (params) => params.data.sourceUserName || params.data.sourceUserEmail || 'External'
    },
    {
      headerName: 'To',
      flex: 1.3,
      valueGetter: (params) => params.data.destUserName || params.data.destUserEmail || '—'
    },
    {
      headerName: 'Action', flex: 1,
      cellRenderer : (params: any) => {
        const txn = params.data as TransactionResponse;
        const myWalletId = this.walletService.walletId();
        const eligible = (txn.type === 'PAYMENT' || txn.type === 'TRANSFER') &&
          txn.status === 'SUCCESS' && txn.destWalletId === myWalletId;

        if(!eligible) return '';
        const btn = document.createElement('button');
        btn.textContent = this.refundingId() === txn.transactionId ? 'Refunding...' : 'Refund';
        btn.disabled = this.refundingId() === txn.transactionId;
        btn.style.cssText = 'background:#34d399;color:#000;font-weight:600;padding:4px 12px;border-radius:8px;font-size:12px;border:none;cursor:pointer;';
        btn.onclick = () => this.onRefund(txn.transactionId);
        return btn;
      }
    }
  ];

  defaultColDef: ColDef = {
    sortable: true,
    filter: true,
    resizable: true
  };

  constructor(
    private transactionService: TransactionService,
    public walletService: WalletService,
    public themeService: ThemeService
  ){}

  ngOnInit(): void {
    this.loadHistory();
  }

  loadHistory() : void {
    const walletId = this.walletService.walletId();
    if (!walletId) {
      this.errorMessage.set('No wallet found');
      this.loading.set(false);
      return;
    }

    this.transactionService.getHistory(walletId, 0, 100).subscribe({
      next: (res) => {
        this.rowData.set(res.content);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Could not load transaction history');
        this.loading.set(false);
      }
    });
  }

  onRefund(transactionId : string) : void{
    this.refundingId.set(transactionId);
    this.errorMessage.set(null);
    this.successMessage.set(null);

    this.transactionService.refund(transactionId, {}).subscribe({
      next: () => {
        this.refundingId.set(null);
        this.successMessage.set('Refund successful!');
        this.loadHistory();
      },
      error: (err) => {
        this.refundingId.set(null);
        this.errorMessage.set(typeof err.error === 'string' ? err.error : 'Refund failed');
      }
    });
  }
}
