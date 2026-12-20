export interface TopupRequest{
  walletId : string;
  amount : number;
  currency : string;
  source : string;
}

export interface TransferRequest{
  sourceWalletId : string;
  destWalletId : string;
  amount : number;
  currency : string;
}

export interface PayRequest{
  walletId : string;
  merchantId : string;
  amount : number;
  currency : string;
  note ?: string;
}

export interface RefundRequest{
  amount ?: number;
  reason ?: string;
}

export interface TransactionResponse{
  transactionId : string;
  type: string;
  status: string;
  amount: number;
  currency: string;
  sourceWalletId: string | null;
  destWalletId: string | null;
  sourceUserName: string | null;
  sourceUserEmail: string | null;
  destUserName: string | null;
  destUserEmail: string | null;
  createdAt: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
