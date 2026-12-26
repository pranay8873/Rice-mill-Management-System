export type RoleName = 'ADMIN' | 'MANAGER' | 'ACCOUNTANT' | 'OPERATOR' | 'FARMER';
export type StaffRole = 'MANAGER' | 'ACCOUNTANT' | 'OPERATOR';

export interface Role {
  id: number;
  name: RoleName;
  description: string | null;
  createdAt: string;
}

/**
 * Matches com.ricemill.management.security.entity.User returned by GET /api/v1/auth/me.
 * passwordHash is nulled by AuthController and intentionally omitted from UI usage.
 */
export interface UserProfile {
  id: number;
  username: string;
  email: string;
  phoneNumber?: string | null;
  fullName: string | null;
  isActive: boolean;
  mustChangePassword?: boolean;
  createdAt: string;
  updatedAt: string;
  passwordChangedAt: string | null;
  tokenVersion: number;
  roles: Role[];
}

export interface LoginCredentials {
  username: string;
  password: string;
}

export interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
}

export interface CreateStaffPayload {
  fullName: string;
  username: string;
  email: string;
  phoneNumber: string;
  role: StaffRole;
  temporaryPassword: string;
}

export function extractRoleNames(user: UserProfile | null): RoleName[] {
  if (!user || !Array.isArray(user.roles)) return [];
  const validRoles: RoleName[] = ['ADMIN', 'MANAGER', 'ACCOUNTANT', 'OPERATOR', 'FARMER'];
  const normalized: RoleName[] = [];

  for (const role of user.roles) {
    const raw = typeof role === 'string' ? role : role?.name;
    if (!raw) continue;
    const cleaned = raw.replace(/^ROLE_/, '').toUpperCase() as RoleName;
    if (validRoles.includes(cleaned) && !normalized.includes(cleaned)) {
      normalized.push(cleaned);
    }
  }

  return normalized;
}
