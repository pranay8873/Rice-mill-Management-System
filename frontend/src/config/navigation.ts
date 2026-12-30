import type { LucideIcon } from 'lucide-react';
import {
  BarChart3,
  BookOpen,
  Boxes,
  Cog,
  LayoutDashboard,
  ShoppingCart,
  Tractor,
  UserCog,
  Users,
  Wheat,
} from 'lucide-react';
import type { RoleName } from '../types/auth';

export interface NavItemConfig {
  id: string;
  label: string;
  path: string;
  icon: LucideIcon;
  section: 'overview' | 'operations' | 'finance' | 'administration';
  allowedRoles: RoleName[];
  apiBasePath?: string;
  phaseStatus: 'live' | 'planned';
  description: string;
  permissionsSummary?: string;
}

export const NAV_SECTION_LABELS: Record<NavItemConfig['section'], string> = {
  overview: 'Overview',
  operations: 'Mill Operations',
  finance: 'Finance & Insights',
  administration: 'Administration',
};

const ALL_ROLES: RoleName[] = ['ADMIN', 'MANAGER', 'ACCOUNTANT', 'OPERATOR'];
const FINANCE_ROLES: RoleName[] = ['ADMIN', 'MANAGER', 'ACCOUNTANT'];
const ADMIN_ONLY: RoleName[] = ['ADMIN'];

/**
 * Role-based navigation aligned with docs/api_integration_reference.md Section 6.
 */
export const NAVIGATION_ITEMS: NavItemConfig[] = [
  {
    id: 'dashboard',
    label: 'Dashboard',
    path: '/dashboard',
    icon: LayoutDashboard,
    section: 'overview',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/dashboard',
    phaseStatus: 'live',
    description: 'Live operational KPIs and recent activity across mill modules.',
    permissionsSummary: 'All roles (Accounting KPIs restricted to Admin, Manager, Accountant)',
  },
  {
    id: 'farmers',
    label: 'Farmers',
    path: '/farmers',
    icon: Tractor,
    section: 'operations',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/farmers',
    phaseStatus: 'live',
    description: 'Farmer directory, contact profiles, and procurement linkage.',
    permissionsSummary: 'Read: All roles · Write: Admin, Manager, Operator',
  },
  {
    id: 'procurements',
    label: 'Procurements',
    path: '/procurements',
    icon: Wheat,
    section: 'operations',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/procurements',
    phaseStatus: 'live',
    description: 'Paddy inward entries, gross/tare weights, pricing, and farmer dues.',
    permissionsSummary: 'Read: All roles · Write: Admin, Manager, Operator',
  },
  {
    id: 'milling',
    label: 'Milling Batches',
    path: '/milling',
    icon: Cog,
    section: 'operations',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/milling-batches',
    phaseStatus: 'live',
    description: 'Direct procurement and custom milling yield tracking.',
    permissionsSummary: 'Read: All roles · Write: Admin, Manager, Operator',
  },
  {
    id: 'inventory',
    label: 'Inventory',
    path: '/inventory',
    icon: Boxes,
    section: 'operations',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/inventory/items',
    phaseStatus: 'live',
    description: 'Stock levels, low-stock alerts, stock movements, and milling batch posting.',
    permissionsSummary: 'Read: All roles · Write/Stock ops: Admin, Manager',
  },
  {
    id: 'customers',
    label: 'Customers',
    path: '/customers',
    icon: Users,
    section: 'operations',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/customers',
    phaseStatus: 'live',
    description: 'Wholesale, retail, and distributor customer accounts.',
    permissionsSummary: 'Read: All roles · Write: Admin, Manager, Operator',
  },
  {
    id: 'sales',
    label: 'Sales Orders',
    path: '/sales',
    icon: ShoppingCart,
    section: 'operations',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/sales/orders',
    phaseStatus: 'live',
    description: 'Draft, confirmed, completed sales orders, and payment recording.',
    permissionsSummary: 'Read: All roles · Write/Lifecycle: Admin, Manager, Operator',
  },
  {
    id: 'accounting',
    label: 'Accounting',
    path: '/accounting',
    icon: BookOpen,
    section: 'finance',
    allowedRoles: FINANCE_ROLES,
    apiBasePath: '/api/v1/accounting',
    phaseStatus: 'live',
    description: 'Chart of accounts, expenses, financial transactions, and journal entries.',
    permissionsSummary: 'Access: Admin, Manager, Accountant',
  },
  {
    id: 'reports',
    label: 'Reports',
    path: '/reports',
    icon: BarChart3,
    section: 'finance',
    allowedRoles: ALL_ROLES,
    apiBasePath: '/api/v1/reports',
    phaseStatus: 'live',
    description: 'Milling, procurement, inventory, sales, farmer, and provisional financial reports.',
    permissionsSummary: 'Access: All roles (Accounting reports restricted to Admin, Manager, Accountant)',
  },
  {
    id: 'users',
    label: 'User Management',
    path: '/users',
    icon: UserCog,
    section: 'administration',
    allowedRoles: ADMIN_ONLY,
    apiBasePath: '/api/v1/users',
    phaseStatus: 'live',
    description: 'Provision staff accounts, reset temporary passwords, and deactivate access.',
    permissionsSummary: 'Access: Admin only (creates MANAGER, ACCOUNTANT, OPERATOR accounts)',
  },
];

export const ROUTE_LABELS: Record<string, string> = {
  '/dashboard': 'Dashboard',
  '/farmers': 'Farmers',
  '/procurements': 'Procurements',
  '/milling': 'Milling Batches',
  '/inventory': 'Inventory',
  '/customers': 'Customers',
  '/sales': 'Sales Orders',
  '/accounting': 'Accounting',
  '/reports': 'Reports',
  '/users': 'User Management',
  '/profile': 'Account & Security',
  '/unauthorized': 'Access Denied',
};

export function hasAnyAllowedRole(userRoles: RoleName[], allowedRoles: RoleName[]): boolean {
  if (allowedRoles.length === 0) return true;
  return userRoles.some((role) => allowedRoles.includes(role));
}

export function getNavItemsForRoles(userRoles: RoleName[]): NavItemConfig[] {
  return NAVIGATION_ITEMS.filter((item) => hasAnyAllowedRole(userRoles, item.allowedRoles));
}
