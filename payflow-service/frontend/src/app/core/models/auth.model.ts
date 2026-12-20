export interface RegisterRequest{
  name:string;
  email:string;
  password:string;
}

export interface LoginRequest{
  email:string;
  password:string;
}

export interface UserResponse{
  userId:string;
  name:string;
  email:string;
  role:string;
  createdAt:string;
}

export interface AuthResponse{
  accessToken:string;
  user:UserResponse;
}
