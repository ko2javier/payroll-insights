// Mirrors CurrentUser in backend/.../security.

export type Role = 'HR_MANAGER' | 'VIEWER';

export interface CurrentUser {
  username: string;
  role: Role;
}
