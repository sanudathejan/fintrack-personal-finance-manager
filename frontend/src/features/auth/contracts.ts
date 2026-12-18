import { z } from 'zod'

export type Theme = 'LIGHT' | 'DARK' | 'SYSTEM'
export type ProfileUpdate = { fullName?: string; theme?: Theme }

export type Profile = {
  id: string
  fullName: string
  email: string
  currency: string
  theme: Theme
  createdAt: string
}

export type LoginResponse = {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
}

const credentialsSchema = z.object({
  email: z.string().trim().toLowerCase().max(254, 'Use at most 254 characters.')
    .pipe(z.email('Enter a valid email address.')),
  password: z.string().refine((value) => {
    const length = Array.from(value).length
    return length >= 15 && length <= 128
  }, 'Use 15 to 128 characters.'),
})

export function authFormSchema(joining: boolean) {
  const name = z.string().trim().min(1, 'Enter your full name.').max(100, 'Use at most 100 characters.')
  return credentialsSchema.extend({ fullName: (joining ? name : z.string()).optional() })
    .refine((values) => !joining || values.fullName !== undefined, { path: ['fullName'], message: 'Enter your full name.' })
}

export type Credentials = z.infer<typeof credentialsSchema>
