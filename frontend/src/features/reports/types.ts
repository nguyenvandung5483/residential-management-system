import type { InvoiceTotals } from '../invoice-statistics/types'

export type DonationCampaignReportRow = {
  id: string
  code: string
  name: string
  startsOn: string
  endsOn: string
  status: 'OPEN' | 'CLOSED'
  totalAmount: string
  distinctHouseholdCount: number
  donationCount: number
}

export type DonationReportResponse = {
  fromDate: string | null
  toDate: string | null
  status: string | null
  totalAmount: string
  distinctHouseholdCount: number
  donationCount: number
  campaignCount: number
  campaigns: DonationCampaignReportRow[]
}

export type ResidencyRecentEvent = {
  id: string
  eventType: string
  effectiveDate: string
  apartmentCode: string
  residentName: string
  reason: string
  recordedAt: string
}

export type ResidencyReportResponse = {
  asOfDate: string
  fromDate: string
  toDate: string
  apartments: { total: number; occupied: number; vacant: number }
  residingHouseholds: number
  activeResidents: number
  registrations: {
    permanentResidence: number
    temporaryResidence: number
    temporaryAbsence: number
    totalActive: number
  }
  events: {
    totalEvents: number
    moveIn: number
    moveOut: number
    transferHousehold: number
    transferApartment: number
    updateInfo: number
    changeRepresentative: number
    registerResidence: number
    endRegistration: number
  }
  recentEvents: ResidencyRecentEvent[]
}

export type DashboardResponse = {
  role: 'ADMIN' | 'STAFF' | 'RESIDENT'
  scope: 'MANAGEMENT' | 'RESIDENT'
  asOfDate: string
  management: {
    pendingRequests: number
    overallOverdueCount: number
    notStartedPeriods: number
    openReconciliationCount: number
    apartments: { total: number; occupied: number; vacant: number }
    residency: {
      residingHouseholds: number
      activeResidents: number
      activeRegistrations: number
      temporaryAbsenceCount: number
    }
    monthlyInvoices: InvoiceTotals
    monthlyCashFlow: {
      fromDate: string
      toDate: string
      totalCollected: string
      cashAmount: string
      qrAmount: string
      receiptCount: number
    }
    monthlyDonations: {
      totalAmount: string
      distinctHouseholdCount: number
      donationCount: number
      openCampaignCount: number
    }
    recentEvents: ResidencyRecentEvent[]
  } | null
  resident: {
    hasActiveHousehold: boolean
    householdId: string | null
    apartmentCode: string | null
    moveInDate: string | null
    activeMemberCount: number
    activeRegistrationCount: number
    pendingRequestCount: number
    unpaidInvoiceCount: number
    unpaidInvoiceAmount: string
    overdueInvoiceCount: number
    overdueInvoiceAmount: string
    openCampaignCount: number
    recentReceipts: {
      id: string
      receiptCode: string
      receiptType: 'INVOICE' | 'DONATION'
      paymentMethod: 'CASH' | 'QR'
      title: string
      amount: string
      paidAt: string
    }[]
  } | null
}
