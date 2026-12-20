import { Injectable } from '@angular/core';
import {HttpClient, HttpParams} from '@angular/common/http';
import {
  PagedResponse, PayRequest,
  RefundRequest,
  TopupRequest,
  TransactionResponse,
  TransferRequest
} from '../../models/transaction.model';
import {Observable} from 'rxjs';
import {ServerSideTransactionResultStatus} from 'ag-grid-community';

@Injectable({
  providedIn: 'root',
})
export class TransactionService {
  private readonly apiUrl = 'http://localhost:8080/api/v1/transactions';

  constructor(private http : HttpClient) {}

  private idempotencyHeaders(){
    return { 'Idempotency-Key': crypto.randomUUID()};
  }

  topup(request : TopupRequest) : Observable<TransactionResponse>{
    return this.http.post<TransactionResponse>(`${this.apiUrl}/topup`, request, {
      headers : this.idempotencyHeaders()
    });
  }

  transfer(request : TransferRequest) : Observable<TransactionResponse>{
    return this.http.post<TransactionResponse>(`${this.apiUrl}/transfer`, request, {
      headers : this.idempotencyHeaders()
    });
  }

  pay(request: PayRequest): Observable<TransactionResponse> {
    return this.http.post<TransactionResponse>(`${this.apiUrl}/pay`, request, {
      headers: this.idempotencyHeaders()
    });
  }

  refund(transactionId: string, request: RefundRequest): Observable<TransactionResponse> {
    return this.http.post<TransactionResponse>(
      `${this.apiUrl}/${transactionId}/refund`,
      request,
      { headers: this.idempotencyHeaders() }
    );
  }

  getHistory(walletId: string, page = 0, size=20, type ?: string, status ?: string) : Observable<PagedResponse<TransactionResponse>>{
    let params = new HttpParams()
      .set('walletId', walletId)
      .set('page', page)
      .set('size', size);

    if(type) params = params.set('type', type);
    if(status) params = params.set('status', status);

    return this.http.get<PagedResponse<TransactionResponse>>(this.apiUrl, {params});
  }
}
