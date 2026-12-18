import { useId } from 'react'
import type { FieldErrors, UseFormRegister } from 'react-hook-form'
import { TextField } from '../../components/ui/TextField'
import type { DateRange } from './dateRange'

export function DateRangeFields({ register, errors }: {
  register: UseFormRegister<DateRange>; errors: FieldErrors<DateRange>
}) {
  const id = useId()
  return <div className="grid gap-3 sm:grid-cols-2">
    <TextField id={id + '-from'} label="From date" type="date" min="0001-01-01" max="9999-12-31"
      {...register('from')} error={errors.from?.message} />
    <TextField id={id + '-to'} label="Before date" type="date" min="0001-01-01" max="9999-12-31"
      {...register('to')} hint="The final date is excluded." error={errors.to?.message} />
  </div>
}
