export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface User {
  id: number;
  email: string;
  fullName: string;
  phone?: string;
  status: string;
  organizationId?: number;
  organizationName?: string;
  roles: string[];
  lastLoginAt?: string;
  createdAt?: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface MeResponse {
  id: number;
  email: string;
  fullName: string;
  organizationId?: number;
  organizationName?: string;
  organizationType?: string;
  roles: string[];
  status: string;
  lastLoginAt?: string;
}

export interface Category {
  id: number;
  name: string;
  description?: string;
  parentId?: number;
  parentName?: string;
  active: boolean;
}

export interface Product {
  id: number;
  publicId: string;
  sku?: string;
  name: string;
  description?: string;
  categoryId?: number;
  categoryName?: string;
  manufacturerId?: number;
  manufacturerName?: string;
  currentCustodianId?: number;
  currentCustodianName?: string;
  status: string;
  unitOfMeasure?: string;
  specifications?: string;
  originLocation?: string;
  imageUrl?: string;
  expirationApplicable: boolean;
  defaultShelfLifeDays?: number;
  currentStage?: string;
  registeredAt?: string;
  createdAt?: string;
}

export interface Batch {
  id: number;
  batchCode: string;
  productId: number;
  productPublicId: string;
  productName: string;
  manufacturerId?: number;
  manufacturerName?: string;
  productionDate?: string;
  expiryDate?: string;
  quantity: number;
  remainingQuantity: number;
  status: string;
  notes?: string;
  createdAt?: string;
}

export interface Serial {
  id: number;
  serialNumber: string;
  productId: number;
  productPublicId: string;
  batchId?: number;
  batchCode?: string;
  status: string;
  assignedAt?: string;
  createdAt?: string;
}

export interface QrCode {
  id: number;
  code: string;
  productId: number;
  productPublicId: string;
  batchId?: number;
  batchCode?: string;
  serialId?: number;
  serialNumber?: string;
  verificationUrl: string;
  imageDataUri: string;
  active: boolean;
  createdAt?: string;
}

export interface ProductDetail {
  product: Product;
  batches: Batch[];
  serials: Serial[];
  timeline: SupplyChainEvent[];
  qrCodes: QrCode[];
}

export interface SupplyChainEvent {
  id: number;
  productId: number;
  productPublicId: string;
  productName: string;
  batchId?: number;
  batchCode?: string;
  stage: string;
  sequenceNumber: number;
  previousLocation?: string;
  newLocation?: string;
  responsibleOrgId?: number;
  responsibleOrgName?: string;
  eventTimestamp: string;
  metadata?: string;
  notes?: string;
  blockchainTxId?: string;
  blockchainStatus?: string;
  simulated: boolean;
  recordedBy?: string;
  createdAt?: string;
}

export interface CustodyTransfer {
  id: number;
  productId: number;
  productPublicId: string;
  productName: string;
  fromOrganizationId?: number;
  fromOrganizationName?: string;
  toOrganizationId?: number;
  toOrganizationName?: string;
  status: string;
  transferredAt: string;
  notes?: string;
  blockchainTxId?: string;
  recordedBy?: string;
}

export interface Organization {
  id: number;
  name: string;
  legalName?: string;
  type: string;
  status: string;
  registrationNumber?: string;
  taxId?: string;
  email?: string;
  phone?: string;
  addressLine?: string;
  city?: string;
  country?: string;
  website?: string;
  contactPerson?: string;
  description?: string;
  verifiedAt?: string;
  verifiedBy?: string;
  createdAt?: string;
}

export interface OrganizationVerification {
  id: number;
  organizationId: number;
  organizationName: string;
  status: string;
  documentsReference?: string;
  notes?: string;
  requestedBy?: string;
  reviewer?: string;
  submittedAt?: string;
  decidedAt?: string;
}

export interface Shipment {
  id: number;
  trackingNumber: string;
  productId?: number;
  productPublicId?: string;
  productName?: string;
  originOrgId?: number;
  originOrgName?: string;
  destinationOrgId?: number;
  destinationOrgName?: string;
  carrierName?: string;
  carrierReference?: string;
  originLocation?: string;
  destinationLocation?: string;
  status: string;
  dispatchDate?: string;
  expectedDeliveryDate?: string;
  actualDeliveryDate?: string;
  quantity?: number;
  delayReason?: string;
  notes?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface ShipmentEvent {
  id: number;
  shipmentId: number;
  eventType: string;
  location?: string;
  eventTimestamp: string;
  description?: string;
  latitude?: number;
  longitude?: number;
  recordedBy?: string;
}

export interface ShipmentDetail {
  shipment: Shipment;
  events: ShipmentEvent[];
}

export interface Supplier {
  id: number;
  name: string;
  organizationId?: number;
  status: string;
  contactEmail?: string;
  contactPhone?: string;
  materialCategory?: string;
  address?: string;
  rating?: number;
  onTimeDeliveryRate?: number;
  totalOrders: number;
  verifiedAt?: string;
  createdAt?: string;
}

export interface SupplierPerformance {
  supplierId: number;
  supplierName: string;
  totalOrders: number;
  receivedOrders: number;
  onTimeOrders: number;
  onTimeDeliveryRate: number;
  status: string;
}

export interface RawMaterial {
  id: number;
  code: string;
  name: string;
  description?: string;
  originCountry?: string;
  originRegion?: string;
  supplierId?: number;
  supplierName?: string;
  unit?: string;
  hazardClass?: string;
  specifications?: string;
  createdAt?: string;
}

export interface PurchaseOrder {
  id: number;
  poNumber: string;
  supplierId?: number;
  supplierName?: string;
  buyerOrganizationId?: number;
  buyerOrganizationName?: string;
  status: string;
  orderDate?: string;
  expectedDate?: string;
  receivedDate?: string;
  totalAmount?: number;
  currency?: string;
  materialId?: number;
  materialName?: string;
  quantity?: number;
  notes?: string;
  createdAt?: string;
}

export interface BlockchainTransaction {
  id: number;
  txId: string;
  txType: string;
  status: string;
  productPublicId?: string;
  batchCode?: string;
  payload?: string;
  payloadHash?: string;
  previousHash?: string;
  transactionHash?: string;
  blockNumber: number;
  network: string;
  channelName?: string;
  simulated: boolean;
  submittedAt?: string;
  committedAt?: string;
  errorMessage?: string;
}

export interface TxVerification {
  txId: string;
  valid: boolean;
  simulated: boolean;
  status: string;
  message: string;
  transactionHash?: string;
  expectedHash?: string;
  blockNumber: number;
  network: string;
}

export interface LedgerInfo {
  mode: string;
  simulated: boolean;
  network: string;
  channel?: string;
  transactionCount: number;
  confirmedCount: number;
  simulatedCount: number;
  failedCount: number;
  latestBlock?: number;
}

export interface ChainIntegrity {
  mode: string;
  simulated: boolean;
  checkedTransactions: number;
  intact: boolean;
  issues: string[];
}

export interface FraudAlert {
  id: number;
  fingerprint: string;
  type: string;
  severity: string;
  status: string;
  productId?: number;
  productPublicId?: string;
  productName?: string;
  riskScore: number;
  reasons?: string;
  details?: string;
  detectedAt: string;
  acknowledgedAt?: string;
  resolvedAt?: string;
  resolvedBy?: string;
  resolutionNotes?: string;
}

export interface RiskSummary {
  openAlerts: number;
  criticalAlerts: number;
  highAlerts: number;
  mediumAlerts: number;
  lowAlerts: number;
  averageRiskScore: number;
}

export interface FraudScanResponse {
  productsScanned: number;
  alertsCreated: number;
  alertsExisting: number;
  alerts: FraudAlert[];
}

export interface NameCount {
  name: string;
  value: number;
}

export interface TimeSeriesPoint {
  date: string;
  count: number;
}

export interface DashboardMetrics {
  totalProducts: number;
  totalOrganizations: number;
  verifiedOrganizations: number;
  pendingOrganizations: number;
  totalUsers: number;
  totalSuppliers: number;
  totalBatches: number;
  totalSerialNumbers: number;
  totalShipments: number;
  activeShipments: number;
  deliveredShipments: number;
  delayedShipments: number;
  verifiedProducts: number;
  suspiciousProducts: number;
  openFraudAlerts: number;
  pendingApprovals: number;
  blockchainTransactions: number;
  simulatedTransactions: number;
  confirmedTransactions: number;
  failedTransactions: number;
  totalVerifications: number;
  suspiciousVerifications: number;
  averageRiskScore: number;
  productsByStage: NameCount[];
  productsByStatus: NameCount[];
  shipmentStatusBreakdown: NameCount[];
  blockchainByType: NameCount[];
  riskIndicators: NameCount[];
  movementTrend: TimeSeriesPoint[];
  generatedAt: string;
}

export interface VerificationActivity {
  id: number;
  qrCode: string;
  productPublicId?: string;
  productName?: string;
  result: string;
  riskScore: number;
  reasons?: string;
  ipAddress?: string;
  country?: string;
  userAgent?: string;
  verifiedAt: string;
}

export interface VerificationStats {
  totalVerifications: number;
  authentic: number;
  suspicious: number;
  notFound: number;
  last24Hours: number;
}

export interface PublicTimelineItem {
  stage: string;
  location?: string;
  timestamp: string;
}

export interface PublicVerification {
  qrCode: string;
  result: string;
  authentic: boolean;
  suspicious: boolean;
  message: string;
  productName?: string;
  category?: string;
  manufacturer?: string;
  sku?: string;
  productStatus?: string;
  currentStage?: string;
  manufacturingDate?: string;
  expiryDate?: string;
  registeredAt?: string;
  history: PublicTimelineItem[];
  blockchain: {
    transactionCount: number;
    simulated: boolean;
    latestTransactionId?: string;
    network: string;
    historyVerified: boolean;
  };
  riskScore: number;
  alerts: string[];
  verifiedAt: string;
}

export interface SystemInfo {
  application: string;
  version: string;
  environment: string;
  blockchainMode: string;
  blockchainSimulated: boolean;
  blockchainNetwork: string;
  blockchainChannel?: string;
  fabricConfigured: boolean;
  rateLimitEnabled: boolean;
  publicVerifyLimitPerMinute: number;
  loginLimitPerMinute: number;
  corsOrigins: string[];
  serverTime: string;
  database: string;
  javaVersion: string;
}

export interface AuditLog {
  id: number;
  actorEmail?: string;
  actorId?: number;
  organizationId?: number;
  action: string;
  entityType?: string;
  entityId?: string;
  description?: string;
  ipAddress?: string;
  userAgent?: string;
  metadata?: string;
  occurredAt: string;
}
