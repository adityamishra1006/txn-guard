import {Component, HostBinding, signal} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormBuilder, FormGroup, ReactiveFormsModule, Validators} from '@angular/forms';
import {Router, RouterLink} from '@angular/router';
import {AuthService} from '../../../../core/service/auth/auth-service';
import {ThemeService} from '../../../../core/service/theme/theme';
import {alertPop, pageEnter} from '../../../../core/animations';

@Component({
  selector: 'app-login',
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './login.html',
  styleUrl: './login.css',
  animations: [pageEnter, alertPop],
})
export class Login {
  @HostBinding('@pageEnter') readonly pageAnim = true;
  loading = signal(false);
  errorMessage = signal<string | null> (null);

  form : FormGroup;

  constructor(
    private fb : FormBuilder,
    private authService: AuthService,
    private router : Router,
    public themeService: ThemeService
  ) {
    this.form = this.fb.group({
      email : ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required]]
    })
  }

  onSubmit() : void {
    if(this.form.invalid){
      this.form.markAllAsTouched();
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);

    this.authService.login(this.form.getRawValue() as {email : string, password: string}).subscribe({
      next:() => {
        this.router.navigate(['/dashboard']);
      },
      error:(err) => {
        this.loading.set(false);
        this.errorMessage.set(
          typeof err.error === 'string' ? err.error : 'Invalid email or password'
        );
      }
    });
  }
}
