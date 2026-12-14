export type UtilityType = 'ELECTRICITY' | 'WATER'

export type UtilityTierLine = {
  tierOrder: number
  from: number | string
  to: number | string | null
  quantity: number | string
  unitPrice: number | string
  amount: number | string
}

export type UtilityTierBreakdown = {
  previousReading: number | string
  currentReading: number | string
  consumption: number | string
  isMeterReset: boolean
  tiers: UtilityTierLine[]
  subtotal: number | string
  vatRate: number | string
  vatAmount: number | string
  envFeeRate: number | string
  envFeeAmount: number | string
  totalAmount: number | string
}

export type UtilityTariffTierDto = {
  id: number
  tierOrder: number
  fromValue: number
  toValue: number | null
  unitPrice: number
}

export type UtilityTariffGroup = {
  utilityType: UtilityType
  label: string
  unit: string
  vatRate: number
  envFeeRate: number
  effectiveFrom: string | null
  tiers: UtilityTariffTierDto[]
}

export type UtilityReadingRow = {
  id: string
  apartmentId: string
  apartmentCode: string
  householdId: string
  headName: string
  utilityType: UtilityType
  previousReading: number
  currentReading: number
  consumption: number
  meterReset: boolean
  note: string | null
  recordedAt: string
  invoiceId: string | null
  invoiceStatus: string | null
  totalAmount: number | null
  breakdown: UtilityTierBreakdown | null
}

export type UtilityPreviewIssue = {
  rowNumber: number
  apartmentCode: string
  message: string
}

export type UtilityPreviewRow = {
  rowNumber: number
  apartmentId: string
  apartmentCode: string
  householdId: string
  headName: string
  electricityPrevious: number
  electricityCurrent: number
  electricityConsumption: number
  electricityMeterReset: boolean
  electricityAmount: number
  electricityBreakdown: UtilityTierBreakdown
  waterPrevious: number
  waterCurrent: number
  waterConsumption: number
  waterMeterReset: boolean
  waterAmount: number
  waterBreakdown: UtilityTierBreakdown
  totalAmount: number
  note: string | null
}

export type UtilityPreviewResponse = {
  valid: boolean
  errors: UtilityPreviewIssue[]
  warnings: UtilityPreviewIssue[]
  previewRows: UtilityPreviewRow[]
  totalElectricityAmount: number
  totalWaterAmount: number
  grandTotalAmount: number
}

export type ConfirmUtilityReadingsResponse = {
  savedApartments: number
  createdInvoices: number
  updatedInvoices: number
  totalElectricityAmount: number
  totalWaterAmount: number
  readings: UtilityReadingRow[]
}
