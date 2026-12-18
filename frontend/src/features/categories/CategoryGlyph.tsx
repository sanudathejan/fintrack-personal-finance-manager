import { BookOpen, Bus, Ellipsis, Film, Gift, HeartPulse, House, Laptop, Receipt, ShoppingBag, Tag, TrendingUp, Utensils, Wallet } from 'lucide-react'
import { labelFor } from '../ledger/format'

const props = { 'aria-hidden': true, className: 'size-4' } as const

const categoryIcons = {
  'book-open': <BookOpen {...props} />,
  bus: <Bus {...props} />,
  ellipsis: <Ellipsis {...props} />,
  film: <Film {...props} />,
  gift: <Gift {...props} />,
  'heart-pulse': <HeartPulse {...props} />,
  house: <House {...props} />,
  laptop: <Laptop {...props} />,
  receipt: <Receipt {...props} />,
  'shopping-bag': <ShoppingBag {...props} />,
  tag: <Tag {...props} />,
  'trending-up': <TrendingUp {...props} />,
  utensils: <Utensils {...props} />,
  wallet: <Wallet {...props} />,
}

export function CategoryGlyph({ id }: { id: string | null }) {
  return id && Object.hasOwn(categoryIcons, id) ? categoryIcons[id as keyof typeof categoryIcons] : categoryIcons.tag
}

export function CategoryIconOptions({ current }: { current?: string | null }) {
  return <>
    <option value="">Default tag</option>
    {current && !Object.hasOwn(categoryIcons, current) && <option value={current}>Keep current icon</option>}
    {Object.keys(categoryIcons).map((id) => <option key={id} value={id}>{labelFor(id.replaceAll('-', ' '))}</option>)}
  </>
}
