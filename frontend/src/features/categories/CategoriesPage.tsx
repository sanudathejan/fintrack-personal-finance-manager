import { useState } from 'react'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Dialog } from '../../components/ui/Dialog'
import { ErrorNotice, LoadingSkeleton } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import { labelFor } from '../ledger/format'
import { FormActions, PageHeading, RemoveDialog } from '../ledger/LedgerUI'
import { notifyLedgerChange } from '../ledger/notifyLedgerChange'
import { categoriesApi, directions } from '../ledger/ledgerApi'
import type { Category, Direction } from '../ledger/ledgerApi'
import { categorySchema } from '../ledger/ledgerForms'
import { useLedgerForm } from '../ledger/useLedgerForm'
import { useResource } from '../ledger/useResource'
import { CategoryGlyph, CategoryIconOptions } from './CategoryGlyph'

const palette = [
  { name: 'Emerald', hex: '#10B981' }, { name: 'Blue', hex: '#3B82F6' }, { name: 'Violet', hex: '#8B5CF6' },
  { name: 'Amber', hex: '#F59E0B' }, { name: 'Rose', hex: '#E11D48' }, { name: 'Slate', hex: '#64748B' },
]

function CategoryEditor({ category, close, onSaved }: { category?: Category; close: () => void; onSaved: () => void }) {
  const { register, submit, failure, setValue, watch, formState: { errors, isSubmitting } } = useLedgerForm(
    categorySchema,
    { name: category?.name ?? '', type: category?.type ?? 'EXPENSE', color: category?.color?.toUpperCase() ?? '', icon: category?.icon ?? '' },
    ({ name, type, color, icon }) => {
      const request = { name, type, color: color || null, icon: icon || null }
      return category ? categoriesApi.update(category.id, request) : categoriesApi.create(request)
    },
    onSaved,
    'A category with this name and type already exists. Choose a different name.',
  )
  const selectedIcon = watch('icon')
  const selectedColor = watch('color')

  return (
    <Dialog open title={category ? 'Edit category' : 'New category'} onClose={() => { if (!isSubmitting) close() }}>
      <form noValidate onSubmit={submit} className="space-y-4">
        <TextField id="category-name" label="Category name" autoComplete="off" {...register('name')} error={errors.name?.message} />
        {category
          ? <p className="rounded-xl bg-canvas p-3 text-sm">Category type <strong>{labelFor(category.type)}</strong></p>
          : <SelectField label="Category type" {...register('type')} error={errors.type?.message}>
            {directions.map((type) => <option key={type} value={type}>{labelFor(type)}</option>)}
          </SelectField>}
        <div className="flex items-end gap-3">
          <SelectField label="Icon" className="flex-1" {...register('icon')} error={errors.icon?.message}>
            <CategoryIconOptions current={category?.icon} />
          </SelectField>
          <span className="grid size-12 shrink-0 place-items-center rounded-xl bg-tint text-highlight"><CategoryGlyph id={selectedIcon} /></span>
        </div>
        <fieldset>
          <legend className="mb-2 text-sm font-semibold">Color</legend>
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" aria-pressed={!selectedColor} onClick={() => setValue('color', '')}>Default</Button>
            {palette.map(({ name, hex }) => <Button key={hex} variant="secondary" className="size-11 px-0" aria-label={name}
              aria-pressed={selectedColor === hex} onClick={() => setValue('color', hex)}>
              <span aria-hidden="true" className={'size-5 rounded-full ' + (selectedColor === hex ? 'ring-2 ring-highlight ring-offset-2 ring-offset-surface' : '')}
                style={{ backgroundColor: hex }} />
            </Button>)}
            <label className="flex min-h-11 items-center gap-2 rounded-xl border border-line px-2 text-xs font-semibold">
              Custom <input type="color" aria-label="Custom color" className="size-7 cursor-pointer" value={selectedColor || '#10B981'}
                onChange={(event) => setValue('color', event.target.value.toUpperCase())} />
            </label>
          </div>
          {errors.color?.message && <p role="alert" className="mt-2 text-sm text-danger">{errors.color.message}</p>}
        </fieldset>
        {failure && <ErrorNotice message={failure} />}
        <FormActions close={close} pending={isSubmitting} text={category ? 'Save category' : 'Create category'} />
      </form>
    </Dialog>
  )
}

export function CategoriesPage() {
  const [search, setSearch] = useState('')
  const [type, setType] = useState<Direction | ''>('')
  const [editor, setEditor] = useState<Category | 'new'>()
  const [removing, setRemoving] = useState<Category>()
  const result = useResource(categoriesApi.list)
  const matches = result.data?.filter((category) => category.name.toLocaleLowerCase().includes(search.trim().toLocaleLowerCase()))

  return (
    <div className="space-y-6">
      <PageHeading title="Categories" subtitle="Organize income and expenses with labels, colors, and icons."
        action={<Button onClick={() => setEditor('new')}><Plus aria-hidden="true" className="size-4" /> Add category</Button>} />
      <div className="grid max-w-2xl gap-4 sm:grid-cols-2">
        <TextField id="category-search" label="Search categories" type="search" value={search} onChange={(event) => setSearch(event.target.value)} />
        <SelectField label="Filter category type" value={type} onChange={(event) => setType(event.target.value as Direction | '')}>
          <option value="">All categories</option>
          {directions.map((direction) => <option key={direction} value={direction}>{labelFor(direction)}</option>)}
        </SelectField>
      </div>
      {result.loading && <LoadingSkeleton label="Loading categories…" />}
      {result.failed && <ErrorNotice message="Categories could not be loaded." retry={result.refresh} />}
      {matches && directions.filter((direction) => !type || direction === type).map((direction) => {
        const rows = matches.filter((category) => direction === category.type)
        return (
          <Card key={direction} aria-label={labelFor(direction) + ' categories'}>
            <h2 className="text-lg font-semibold">{labelFor(direction)} categories <span className="ml-1 text-sm font-medium text-muted">({rows.length})</span></h2>
            {rows.length === 0 ? <p className="mt-4 text-sm text-muted">No {direction.toLowerCase()} categories match.</p>
              : <ul className="mt-3 grid gap-2 md:grid-cols-2 2xl:grid-cols-3">{rows.map((category) => {
                const color = category.color && /^#[\da-f]{6}$/i.test(category.color) ? category.color : undefined
                return <li key={category.id} className="flex min-w-0 items-center gap-2 rounded-xl border border-line px-2.5 py-1.5 sm:gap-3 sm:px-3">
                  <span className="relative grid size-9 shrink-0 place-items-center rounded-lg bg-tint text-highlight">
                    <CategoryGlyph id={category.icon} />
                    {color && <span aria-hidden="true" className="absolute right-0 bottom-0 size-2.5 rounded-full ring-1 ring-surface" style={{ backgroundColor: color }} />}
                  </span>
                  <span className="min-w-0 flex-1 break-words text-sm font-semibold">{category.name}</span>
                  <Button variant="quiet" className="size-11 shrink-0 px-0" aria-label={'Edit ' + category.name + ' ' + direction.toLowerCase()} onClick={() => setEditor(category)}>
                    <Pencil aria-hidden="true" className="size-4" />
                  </Button>
                  <Button variant="quiet" className="size-11 shrink-0 px-0 text-danger" aria-label={'Delete ' + category.name + ' ' + direction.toLowerCase()} onClick={() => setRemoving(category)}>
                    <Trash2 aria-hidden="true" className="size-4" />
                  </Button>
                </li>
              })}</ul>}
          </Card>
        )
      })}
      {editor && <CategoryEditor category={editor === 'new' ? undefined : editor} close={() => setEditor(undefined)}
        onSaved={() => { notifyLedgerChange(editor === 'new' ? 'Category created.' : 'Category updated.'); setEditor(undefined); result.refresh() }} />}
      {removing && <RemoveDialog title="Delete category?" name={removing.name} message="Categories used by transactions or budgets are kept."
        conflict="This category is used by transactions or budgets and cannot be deleted."
        remove={() => categoriesApi.remove(removing.id)} close={() => setRemoving(undefined)}
        onRemoved={() => { notifyLedgerChange('Category deleted.'); setRemoving(undefined); result.refresh() }} />}
    </div>
  )
}
