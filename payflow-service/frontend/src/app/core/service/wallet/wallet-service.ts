import {Injectable, signal} from '@angular/core';
import {HttpClient} from '@angular/common/http';
import {BalanceResponse, CreateWalletRequest, WalletResponse} from '../../models/wallet.model';
import {Observable, tap} from 'rxjs';

@Injectable({
  providedIn: 'root',
})
export class WalletService {
  private readonly apiUrl = 'http://localhost:8080/api/v1/wallets';
  private readonly walletIdKey = 'payflow_wallet_id';

  walletId = signal<string | null>(localStorage.getItem(this.walletIdKey));

  constructor(private http : HttpClient) {}

  createWallet(request: CreateWalletRequest): Observable<WalletResponse> {
    return this.http.post<WalletResponse>(this.apiUrl, request).pipe(
      tap((response) => {
        localStorage.setItem(this.walletIdKey, response.walletId);
        this.walletId.set(response.walletId);
      })
    );
  }

  getBalance(walletId: string): Observable<BalanceResponse> {
    return this.http.get<BalanceResponse>(`${this.apiUrl}/${walletId}/balance`);
  }

  getMyWallet() : Observable<WalletResponse> {
    return this.http.get<WalletResponse>(`${this.apiUrl}/me`);
  }

  getWalletByEmail(email : string) : Observable<WalletResponse>{
    return this.http.get<WalletResponse>(`${this.apiUrl}/lookup`,{
      params : {email}
    });
  }

  clearWallet(): void {
    localStorage.removeItem(this.walletIdKey);
    this.walletId.set(null);
  }
}
