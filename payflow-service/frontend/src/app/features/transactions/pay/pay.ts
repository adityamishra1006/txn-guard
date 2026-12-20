import { Component, HostBinding, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { TransactionService } from '../../../core/service/transaction/transaction-service';
import { WalletService } from '../../../core/service/wallet/wallet-service';
import { AuthService } from '../../../core/service/auth/auth-service';
import { ThemeService } from '../../../core/service/theme/theme';
import {alertPop, badgeSlide, pageEnter, successPop} from '../../../core/animations';

@Component({
  selector: 'app-pay',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './pay.html',
  animations: [pageEnter, alertPop, successPop, badgeSlide],
})
export class Pay {
  @HostBinding('@pageEnter') readonly pageAnim = true;
  loading = signal(false);
  lookingUp = signal(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);
  merchantId = signal<string | null>(null);
  merchantName = signal<string | null>(null);
  merchantVerified = signal(false);

  form: FormGroup;

  constructor(
    private fb: FormBuilder,
    private transactionService: TransactionService,
    private walletService: WalletService,
    private authService: AuthService,
    private router: Router,
    public themeService: ThemeService
  ) {
    this.form = this.fb.group({
      merchantEmail: ['', [Validators.required, Validators.email]],
      amount: [null, [Validators.required, Validators.min(1)]],
      note: ['']
    });

    this.form.get('merchantEmail')?.valueChanges.subscribe(() => {
      this.merchantVerified.set(false);
      this.merchantId.set(null);
      this.merchantName.set(null);
    });
  }

  onLookup(): void {
    const emailControl = this.form.get('merchantEmail');
    if (emailControl?.invalid) {
      emailControl.markAsTouched();
      return;
    }

    this.lookingUp.set(true);
    this.errorMessage.set(null);

    this.authService.lookupMerchant(emailControl!.value).subscribe({
      next: (merchant) => {
        this.merchantId.set(merchant.userId);
        this.merchantName.set(merchant.name);
        this.merchantVerified.set(true);
        this.lookingUp.set(false);
      },
      error: (err) => {
        this.lookingUp.set(false);
        this.errorMessage.set(
          typeof err.error === 'string' ? err.error : 'Merchant not found'
        );
      }
    });
  }

  onSubmit(): void {
    if (this.form.invalid || !this.merchantVerified()) {
      this.form.markAllAsTouched();
      return;
    }

    const walletId = this.walletService.walletId();
    const merchantId = this.merchantId();

    if (!walletId || !merchantId) {
      this.errorMessage.set('Missing wallet information');
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);

    this.transactionService.pay({
      walletId,
      merchantId,
      amount: this.form.value.amount,
      currency: 'INR',
      note: this.form.value.note || undefined
    }).subscribe({
      next: () => {
        this.loading.set(false);
        this.successMessage.set('Payment successful!');
        setTimeout(() => this.router.navigate(['/dashboard']), 1200);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(typeof err.error === 'string' ? err.error : 'Payment failed');
      }
    });
  }
}
