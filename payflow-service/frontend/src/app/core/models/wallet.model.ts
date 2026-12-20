export interface CreateWalletRequest {
  currency: string;
}

export interface WalletResponse {
  walletId: string;
  userId: string;
  currency: string;
  balance: number;
  createdAt: string;
}

export interface BalanceResponse {
  walletId: string;
  amount: number;
  currency: string;
  asOf: string;
}
