import {Component, HostBinding, signal} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormBuilder, FormGroup, ReactiveFormsModule, Validators} from '@angular/forms';
import {Router, RouterLink} from '@angular/router';
import {AuthService} from '../../../core/service/auth/auth-service';
import {ThemeService} from '../../../core/service/theme/theme';
import {alertPop, pageEnter, successPop} from '../../../core/animations';

@Component({
  selector: 'app-register',
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './register.html',
  styleUrl: './register.css',
  animations: [pageEnter, alertPop, successPop],
})
export class Register {
  @HostBinding('@pageEnter') readonly pageAnim = true;
  loading = signal(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);

  form : FormGroup;

  constructor(
    private fb : FormBuilder,
    private authService : AuthService,
    private router : Router,
    public themeService: ThemeService
  ) {
    this.form = this.fb.group({
      name : ['', [Validators.required, Validators.minLength(2)]],
      email : ['', [Validators.required, Validators.email]],
      password : ['', [Validators.required, Validators.minLength(8)]]
    });
  }

  onSubmit() : void {
    if(this.form.invalid){
      this.form.markAllAsTouched();
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);

    this.authService.register(this.form.getRawValue()).subscribe({
      next : () => {
        this.loading.set(false);
        this.successMessage.set("Account Created! Redirecting to login...");
        setTimeout(() => this.router.navigate(['/login']), 1500)
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(
          typeof err.error === 'string' ? err.error : 'Registration failed'
        );
      }
    });
  }


}
