import {Component, HostBinding, signal} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormBuilder, FormGroup, ReactiveFormsModule, Validators} from '@angular/forms';
import {Router, RouterLink} from '@angular/router';
import {TransactionService} from '../../../core/service/transaction/transaction-service';
import {WalletService} from '../../../core/service/wallet/wallet-service';
import {ThemeService} from '../../../core/service/theme/theme';
import {alertPop, badgeSlide, pageEnter, successPop} from '../../../core/animations';

@Component({
  selector: 'app-transfer',
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './transfer.html',
  styleUrl: './transfer.css',
  animations: [pageEnter, alertPop, successPop, badgeSlide],
})
export class Transfer {
  @HostBinding('@pageEnter') readonly pageAnim = true;
  loading = signal(false);
  lookingUp = signal(false);
  errorMessage = signal<string | null> (null);
  successMessage = signal<string | null> (null);
  recipientWalletId = signal<string | null> (null);
  recipientVerified = signal(false);

  form : FormGroup;

  constructor(
    private fb : FormBuilder,
    private transactionService : TransactionService,
    private walletService : WalletService,
    private router : Router,
    public themeService: ThemeService
  ) {
    this.form = this.fb.group({
      recipientEmail : ['', [Validators.required, Validators.email]],
      amount : ['', [Validators.required, Validators.min(1)]]
    });

    this.form.get('recipientEmail')?.valueChanges?.subscribe(() => {
      this.recipientVerified.set(false);
      this.recipientWalletId.set(null);
    });
  }

  onLookUp(): void{
    const emailControl = this.form.get('recipientEmail');
    if(emailControl?.invalid){
      emailControl.markAsTouched();
      return;
    }

    this.lookingUp.set(true);
    this.errorMessage.set(null);

    this.walletService.getWalletByEmail(emailControl!.value).subscribe({
      next : (wallet) => {
        this.recipientWalletId.set(wallet.walletId);
        this.recipientVerified.set(true);
        this.lookingUp.set(false);
      },
      error : (err) => {
        this.lookingUp.set(false);
        this.errorMessage.set(
          typeof err.error === 'string' ? err.error : 'Recipient not found'
        );
      }
    });
  }

  onSubmit() : void {
    if(this.form.invalid || !this.recipientVerified()){
      this.form.markAllAsTouched();
      return;
    }

    const sourceWalletId = this.walletService.walletId();
    const destWalletId = this.recipientWalletId();

    if(!sourceWalletId || !destWalletId){
      this.errorMessage.set('Missing wallet information');
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);

    this.transactionService.transfer({
      sourceWalletId,
      destWalletId,
      amount: this.form.value.amount,
      currency: 'INR',
    }).subscribe({
      next : () => {
        this.loading.set(false);
        this.successMessage.set('Transfer successful!');
        setTimeout(() => this.router.navigate(['/dashboard']), 1200);
      },
      error : (err) => {
        this.loading.set(false);
        this.errorMessage.set(typeof err.error === 'string' ? err.error : 'Transaction failed');
      }
    })
  }
}
