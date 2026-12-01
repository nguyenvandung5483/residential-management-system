type Props = { name: 'eye' | 'pencil' | 'building' | 'people' | 'door' | 'history' | 'plus' }

export function ApartmentIcon({ name }: Props) {
  const paths = {
    eye: <><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" /></>,
    pencil: <><path d="m15 5 4 4M4 20l4-1L20 7a2.8 2.8 0 0 0-4-4L4 15l-1 6Z" /></>,
    building: <><rect x="5" y="3" width="14" height="18" rx="2" /><path d="M9 7h1m4 0h1M9 11h1m4 0h1M10 21v-6h4v6" /></>,
    people: <><circle cx="9" cy="7" r="3" /><path d="M2 21v-3a7 7 0 0 1 14 0v3M17 4a3 3 0 0 1 0 6m2 4a6 6 0 0 1 3 5v2" /></>,
    door: <><path d="M4 21h16M6 21V4l12-2v19M14 12h.01" /></>,
    history: <><path d="M3 10a9 9 0 1 1 1 8M3 4v6h6M12 7v5l3 2" /></>,
    plus: <path d="M12 4v16M4 12h16" />,
  }
  return <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
}
