export const ORG_TYPES = [
  'MANUFACTURER',
  'RAW_MATERIAL_SUPPLIER',
  'DISTRIBUTOR',
  'WAREHOUSE',
  'LOGISTICS_PROVIDER',
  'RETAILER',
  'PRODUCT_VERIFIER',
];

export const PRODUCT_STATUSES = [
  'DRAFT',
  'REGISTERED',
  'IN_PRODUCTION',
  'IN_TRANSIT',
  'IN_WAREHOUSE',
  'DELIVERED',
  'VERIFIED',
  'RECALLED',
];

export const LIFECYCLE_STAGES = [
  'RAW_MATERIAL_PROCUREMENT',
  'MANUFACTURING',
  'QUALITY_INSPECTION',
  'PACKAGING',
  'WAREHOUSE_ENTRY',
  'SHIPMENT_DISPATCH',
  'DISTRIBUTOR_RECEIPT',
  'RETAILER_RECEIPT',
  'FINAL_VERIFICATION',
];

export const SHIPMENT_STATUSES = [
  'CREATED',
  'DISPATCHED',
  'IN_TRANSIT',
  'DELIVERED',
  'DELAYED',
  'CANCELLED',
];

export const ALERT_STATUSES = ['OPEN', 'ACKNOWLEDGED', 'RESOLVED', 'DISMISSED'];

export const ALERT_SEVERITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

export const PO_STATUSES = [
  'DRAFT',
  'ISSUED',
  'ACKNOWLEDGED',
  'PARTIALLY_RECEIVED',
  'RECEIVED',
  'CANCELLED',
];

export const ROLE_NAMES = [
  'PLATFORM_ADMIN',
  'ORG_ADMIN',
  'SUPPLY_CHAIN_OPERATOR',
  'AUDITOR',
  'VERIFIER',
];

export const SUPPLIER_STATUSES = ['PENDING', 'VERIFIED', 'SUSPENDED'];

export function label(value?: string): string {
  if (!value) {
    return '—';
  }
  return value
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}
