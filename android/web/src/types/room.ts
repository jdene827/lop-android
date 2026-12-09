export type PenaltyWhat = 'FINE' | 'TREAT' | 'PRESET' | 'CUSTOM';
export type PenaltyHow = 'SPLIT' | 'RANK' | 'ROULETTE' | 'DICE' | 'LADDER' | 'SOLO';
export type PenaltyWho = 'ALL_EXCEPT_FIRST' | 'LATE_ONLY' | 'LAST_ONLY';
export type TreatAgree = 'SPLIT' | 'RANK' | 'DRAW';

export interface Participant {
  id: string;
  nickname: string;
  isMe: boolean;
  plannedOffsetMin: number;
  baseDistanceMeters: number;
  arrivedAtMillis: number | null;
  lastDistanceMeters: number | null;
  lastLat: number | null;
  lastLng: number | null;
  lastLocationUpdatedAtMillis: number | null;
  agreedAtMillis: number | null;
}

export interface Place {
  name: string;
  address: string;
  lat: number | null;
  lng: number | null;
}

export interface Penalty {
  what: PenaltyWhat;
  who: PenaltyWho;
  how: PenaltyHow;
  finePer10Min: number;
  fineCapWon: number;
  treatKind: string;
  treatLabel: string;
  treatAgree: TreatAgree;
  treatActual: number;
  tierPreset: string;
  tierPercent: number[];
  presetTitle: string;
  presetRule: string;
  customTitle: string;
  customRule: string;
}

export interface Room {
  id: string;
  code: string;
  title: string;
  atMillis: number;
  place: Place;
  graceMinutes: number;
  penalty: Penalty;
  members: Participant[];
  createdAtMillis: number;
  settled: boolean;
}
