import {Component, HostBinding, signal} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormBuilder, FormGroup, ReactiveFormsModule, Validators} from '@angular/forms';
import {Router, RouterLink} from '@angular/router';
import {TransactionService} from '../../../core/service/transaction/transaction-service';
import {WalletService} from '../../../core/service/wallet/wallet-service';
import {ThemeService} from '../../../core/service/theme/theme';
import {alertPop, pageEnter, successPop} from '../../../core/animations';

@Component({
  selector: 'app-topup',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './topup.html',
  styleUrl: './topup.css',
  animations: [pageEnter, alertPop, successPop],
})
export class Topup {
  @HostBinding('@pageEnter') readonly pageAnim = true;
  loading = signal(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);

  form : FormGroup;

  sources = ['UPI', 'CARD', 'BANK_TRANSFER'];

  constructor(
    private fb: FormBuilder,
    private transactionService: TransactionService,
    private walletService: WalletService,
    private router: Router,
    public themeService: ThemeService
  ) {
    this.form = this.fb.group({
      amount: [null, [Validators.required, Validators.min(1)]],
      source: ['UPI', [Validators.required]]
    });
  }

  onSubmit() : void{
    if(this.form.invalid){
      this.form.markAsTouched();
      return;
    }

    const walletId = this.walletService.walletId();;
    if(!walletId){
      this.errorMessage.set("No Wallet Found");
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);

    this.transactionService.topup({
      walletId,
      amount: this.form.value.amount,
      currency: 'INR',
      source: this.form.value.source
    }).subscribe({
      next: () => {
        this.loading.set(false);
        this.successMessage.set('Money added successfully!');
        setTimeout(() => this.router.navigate(['/dashboard']), 1200);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(typeof err.error === 'string' ? err.error : 'Top-up failed');
      }
    });
  }

}
