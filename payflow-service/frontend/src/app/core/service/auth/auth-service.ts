import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { AuthResponse, LoginRequest, RegisterRequest, UserResponse } from '../../models/auth.model';
import {WalletService} from '../wallet/wallet-service';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly apiUrl = 'http://localhost:8080/api/v1/users';
  private readonly tokenKey = 'payflow_token';
  private readonly userKey = 'payflow_user';

  currentUser = signal<UserResponse | null>(this.getStoredUser());

  constructor(private http: HttpClient, private router : Router, private walletService : WalletService) {}

  register(request : RegisterRequest) : Observable<UserResponse> {
    return this.http.post<UserResponse>(`${this.apiUrl}/register`, request);
  }

  login(request : LoginRequest) : Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/login`, request).pipe(
      tap((response) => {
        this.walletService.clearWallet();// -> Fix : so that wallet gets loaded for new users as well
        localStorage.setItem(this.tokenKey, response.accessToken);
        localStorage.setItem(this.userKey, JSON.stringify(response.user));
        this.currentUser.set(response.user);
      })
    );
  }


  logout() : void{
    localStorage.removeItem(this.tokenKey);
    localStorage.removeItem(this.userKey);
    this.currentUser.set(null);
    this.walletService.clearWallet();
    this.router.navigate(['/login']);
  }

  getToken() : string | null {
    return localStorage.getItem(this.tokenKey);
  }

  lookupMerchant(email : string) : Observable<UserResponse> {
    return this.http.get<UserResponse>(`${this.apiUrl}/merchant-lookup`,{
      params : {email}
    })
  }

  isLoggedIn() : boolean {
    return !!this.getToken();
  }

  private getStoredUser() : UserResponse | null {
    const stored = localStorage.getItem(this.userKey);
    return stored ? JSON.parse(stored) : null;
  }
}
