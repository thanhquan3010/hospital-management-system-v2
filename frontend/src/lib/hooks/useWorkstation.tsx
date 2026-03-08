import type { PropsWithChildren } from 'react'
import { createContext, useContext, useEffect, useState } from 'react'
import type { ActorContext } from '@/lib/api/types.ts'

const STORAGE_KEY = 'hms-workstation'

const defaultActor: ActorContext = {
  actorId: 'usr_doc_1',
  role: 'DOCTOR',
  departmentId: 'dep_er',
}

interface WorkstationContextValue {
  actor: ActorContext
  setActor: (actor: ActorContext) => void
}

const WorkstationContext = createContext<WorkstationContextValue | undefined>(
  undefined,
)

export function WorkstationProvider({ children }: PropsWithChildren) {
  const [actor, setActor] = useState<ActorContext>(() => {
    const storedActor = window.localStorage.getItem(STORAGE_KEY)
    if (storedActor) {
      return JSON.parse(storedActor) as ActorContext
    }
    return defaultActor
  })

  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(actor))
  }, [actor])

  return (
    <WorkstationContext.Provider value={{ actor, setActor }}>
      {children}
    </WorkstationContext.Provider>
  )
}

export function useWorkstation() {
  const context = useContext(WorkstationContext)

  if (!context) {
    throw new Error('useWorkstation must be used inside WorkstationProvider')
  }

  return context
}
