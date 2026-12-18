import { useState } from 'react'
import { useForm } from 'react-hook-form'
import type { DefaultValues, FieldValues, Path } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { ledgerProblem } from './ledgerForms'

export function useLedgerForm<T extends FieldValues, Result>(
  schema: z.ZodType<T, T>,
  initial: T,
  save: (values: T) => Promise<Result>,
  onSaved: (result: Result) => void,
  conflict: string,
) {
  const form = useForm<T, unknown, T>({ resolver: zodResolver(schema), defaultValues: initial as DefaultValues<T> })
  const [failure, setFailure] = useState('')
  const submit = form.handleSubmit(async (values) => {
    setFailure('')
    try {
      onSaved(await save(values))
    } catch (error) {
      const problem = ledgerProblem(error, conflict)
      let fieldShown = false
      for (const { field } of problem.fields ?? []) {
        if (Object.hasOwn(initial, field)) {
          form.setError(field as Path<T>, { type: 'server', message: 'Check this value and try again.' }, { shouldFocus: !fieldShown })
          fieldShown = true
        }
      }
      if (!fieldShown) setFailure(problem.message)
    }
  })

  return { ...form, failure, submit }
}
