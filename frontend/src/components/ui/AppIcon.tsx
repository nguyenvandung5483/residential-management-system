import { Bell, Coins, UserRoundCheck, Motorbike, SquareParking, CarFront, ChartPie, FolderUsers, MapPinned, SlidersHorizontal, ReceiptText, UserRoundCog, HousePlus, ClipboardCheck, Eye, Pencil, ShieldCheck, LockKeyhole, LockKeyholeOpen, KeyRound, UserRoundPlus, UserRoundMinus,
  Trash2, CircleCheck, CircleX, History, Search, ListFilter, FilterX, RefreshCw, LogOut, Settings, CalendarDays, CalendarCheck, CalendarCog, CircleMinus,
  QrCode, Banknote, Receipt, Building2, Plus, Ellipsis, ArrowLeft, X, LayoutDashboard, House,
  UsersRound, ClipboardList, UserRound, Wallet, HandHeart, ChartNoAxesColumn, Newspaper, GitCompareArrows,
  ArrowRight, DoorOpen, ChevronDown, ChevronLeft, ChevronRight, PanelLeftClose, PanelLeftOpen, Menu, Check, EyeOff, Save, CirclePause, CirclePlay, Printer, Flag, FileCheck, FileClock, FileSpreadsheet, Clock, CircleAlert, Download, Upload, Zap, Droplets, Layers } from 'lucide-react'
import type { LucideProps } from 'lucide-react'
import './icons.css'

// A shared transport symbol distinguishes the vehicle group from car-only data.
function VehiclesIcon(props: LucideProps) {
  return <svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" {...props}>
    <path d="m2 7 1.5-4h8L13 7M2 7h11v5H2zM3.5 12v1.5m8-1.5v1.5M4.5 9.5h.5m5 0h.5" />
    <circle cx="10" cy="20" r="2" /><circle cx="21" cy="20" r="2" />
    <path d="m10 20 4-5h4l3 5m-7-5 3 5h-7m7-5-1-3h2m-7 3h3" />
  </svg>
}

const icons = {
  bell: Bell,
  motorbike: Motorbike,
  parking: SquareParking,
  vehicle: VehiclesIcon,
  car: CarFront,
  residentActive: UserRoundCheck,
  collectionShare: ChartPie, residentRecords: FolderUsers, residencyManagement: MapPinned, feeSetup: SlidersHorizontal,
  paymentReceipt: ReceiptText, accounts: UserRoundCog, residenceRegistration: HousePlus, residenceRequest: ClipboardCheck,
  eye: Eye, pencil: Pencil, role: ShieldCheck, lock: LockKeyhole, unlock: LockKeyholeOpen,
  key: KeyRound, createUser: UserRoundPlus, addMember: UserRoundPlus, moveOut: UserRoundMinus,
  delete: Trash2, approve: CircleCheck, reject: CircleX, history: History, search: Search,
  filter: ListFilter, clearFilters: FilterX, refresh: RefreshCw, logout: LogOut, settings: Settings,
  qr: QrCode, cash: Banknote, invoice: Receipt, building: Building2, plus: Plus, more: Ellipsis,
  back: ArrowLeft, close: X, dashboard: LayoutDashboard, house: House, people: UsersRound,
  requests: ClipboardList, registrations: FileCheck, profile: UserRound, wallet: Wallet,
  contributions: HandHeart, statistics: ChartNoAxesColumn, next: ArrowRight, vacant: DoorOpen,
  news: Newspaper, feeTypes: Coins, reconciliation: GitCompareArrows,
  chevronDown: ChevronDown, chevronLeft: ChevronLeft, chevronRight: ChevronRight, menu: Menu,
  sidebarCollapse: PanelLeftClose, sidebarExpand: PanelLeftOpen,
  check: Check, passwordShow: Eye, passwordHide: EyeOff, save: Save,
  pause: CirclePause, play: CirclePlay,
  calendar: CalendarDays, calendarCheck: CalendarCheck, calendarCog: CalendarCog, minusCircle: CircleMinus, print: Printer,
  flag: Flag, fileCheck: FileCheck, fileClock: FileClock, excel: FileSpreadsheet, clock: Clock, alert: CircleAlert, download: Download,
  upload: Upload, electricity: Zap, water: Droplets, layers: Layers,
} as const
export type IconName = keyof typeof icons

export function AppIcon({ name, className = '', ...props }: Omit<LucideProps, 'name'> & { name: IconName }) {
  const Icon = icons[name]
  return <Icon aria-hidden="true" focusable="false" {...props} className={`ui-icon ${className}`} />
}
