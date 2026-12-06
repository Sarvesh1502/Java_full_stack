export type Role = 'STUDENT' | 'TPO' | 'COMPANY';

export interface AuthResponse {
  token: string;
  email: string;
  role: Role;
  studentId?: number;
  /** Set for COMPANY accounts: the company they publish posts for. */
  companyId?: number;
}

export interface RegisterRequest {
  email: string;
  password: string;
  role: Role;
  studentId?: number;
  name?: string;
  /** Required when a TPO creates a COMPANY account. */
  companyId?: number;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface CompleteProfileRequest {
  name: string;
  branch?: string;
  rollNumber?: string;
}
