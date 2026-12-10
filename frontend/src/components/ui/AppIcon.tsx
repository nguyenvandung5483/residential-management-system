import { CarFront, ChartPie, FolderUsers, MapPinned, SlidersHorizontal, ReceiptText, UserRoundCog, HousePlus, ClipboardCheck, Eye, Pencil, ShieldCheck, LockKeyhole, LockKeyholeOpen, KeyRound, UserRoundPlus, UserRoundMinus,
  Trash2, CircleCheck, CircleX, History, Search, ListFilter, FilterX, RefreshCw, LogOut, Settings, CalendarDays, CalendarCheck, CalendarCog, CircleMinus,
  QrCode, Banknote, Receipt, Building2, Plus, Ellipsis, ArrowLeft, X, LayoutDashboard, House,
  UsersRound, ClipboardList, ContactRound, UserRound, Wallet, HandHeart, ChartNoAxesColumn, Newspaper, ListTree, GitCompareArrows,
  ArrowRight, DoorOpen, ChevronDown, ChevronLeft, ChevronRight, PanelLeftClose, PanelLeftOpen, Menu, Check, EyeOff, Save, CirclePause, CirclePlay, Printer, Flag, FileCheck, FileClock, Clock, CircleAlert, Download } from 'lucide-react'
import type { LucideProps } from 'lucide-react'
import './icons.css'

// Only statically imported, verified Lucide exports. No second icon set or runtime icon loading.
const icons = {
  vehicle: CarFront,
  collectionShare: ChartPie, residentRecords: FolderUsers, residencyManagement: MapPinned, feeSetup: SlidersHorizontal,
  paymentReceipt: ReceiptText, accounts: UserRoundCog, residenceRegistration: HousePlus, residenceRequest: ClipboardCheck,
  eye: Eye, pencil: Pencil, role: ShieldCheck, lock: LockKeyhole, unlock: LockKeyholeOpen,
  key: KeyRound, createUser: UserRoundPlus, addMember: UserRoundPlus, moveOut: UserRoundMinus,
  delete: Trash2, approve: CircleCheck, reject: CircleX, history: History, search: Search,
  filter: ListFilter, clearFilters: FilterX, refresh: RefreshCw, logout: LogOut, settings: Settings,
  qr: QrCode, cash: Banknote, invoice: Receipt, building: Building2, plus: Plus, more: Ellipsis,
  back: ArrowLeft, close: X, dashboard: LayoutDashboard, house: House, people: UsersRound,
  requests: ClipboardList, registrations: ContactRound, profile: UserRound, wallet: Wallet,
  contributions: HandHeart, statistics: ChartNoAxesColumn, next: ArrowRight, vacant: DoorOpen,
  news: Newspaper, feeTypes: ListTree, reconciliation: GitCompareArrows,
  chevronDown: ChevronDown, chevronLeft: ChevronLeft, chevronRight: ChevronRight, menu: Menu,
  sidebarCollapse: PanelLeftClose, sidebarExpand: PanelLeftOpen,
  check: Check, passwordShow: Eye, passwordHide: EyeOff, save: Save,
  pause: CirclePause, play: CirclePlay,
  calendar: CalendarDays, calendarCheck: CalendarCheck, calendarCog: CalendarCog, minusCircle: CircleMinus, print: Printer,
  flag: Flag, fileCheck: FileCheck, fileClock: FileClock, clock: Clock, alert: CircleAlert, download: Download,
} as const
export type IconName = keyof typeof icons

export function AppIcon({ name, className = '', ...props }: Omit<LucideProps, 'name'> & { name: IconName }) {
  const Icon = icons[name]
  return <Icon aria-hidden="true" focusable="false" {...props} className={`ui-icon ${className}`} />
}
