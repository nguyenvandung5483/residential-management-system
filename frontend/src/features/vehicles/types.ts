export type VehicleType = 'MOTORBIKE' | 'CAR'
export type VehicleStatus = 'ACTIVE' | 'INACTIVE'
export type VehicleResultNotification = { requestId: string; message: string; createdAt: string; status: 'APPROVED' | 'REJECTED'; reviewNote: string | null }
export type Vehicle = {
  id: string; householdId: string; apartmentCode: string; headName: string | null
  licensePlate: string; vehicleType: VehicleType; status: VehicleStatus
  startDate: string | null; endDate: string | null
}
export type VehiclePage = { items: Vehicle[]; page: number; size: number; totalElements: number; totalPages: number }
export type ParkingHistory = {
  id: string; householdId: string; apartmentCode: string; licensePlate: string
  vehicleType: VehicleType; status: VehicleStatus; startDate: string; endDate: string | null
}
export const typeLabels: Record<VehicleType, string> = { MOTORBIKE: 'Xe máy (gồm xe máy điện)', CAR: 'Ô tô' }
export const statusLabels: Record<VehicleStatus, string> = { ACTIVE: 'Đang gửi xe', INACTIVE: 'Đã ngừng gửi' }
export function today() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
}
