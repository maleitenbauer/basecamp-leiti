import { http } from '$lib/api/http';
import type {
	Attempt,
	Challenge,
	ChallengeResult,
	PianoSettings,
	PianoStats,
	PracticeAttempt,
	RoutineOption,
	SaveSettings,
	SessionResult
} from './types';

const base = '/api/music/piano';

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) });

export const pianoApi = {
	settings: () => http<PianoSettings>(`${base}/settings`),
	saveSettings: (body: SaveSettings) => http<PianoSettings>(`${base}/settings`, json('PUT', body)),

	routines: () => http<RoutineOption[]>(`${base}/routines`),
	/** Creates an "every day" routine and links it to the daily challenge. */
	createRoutine: (name: string, date: string) => http<PianoSettings>(`${base}/routines`, json('POST', { name, date })),

	recordPractice: (date: string, attempts: PracticeAttempt[]) =>
		http<SessionResult>(`${base}/sessions`, json('POST', { date, attempts })),

	challenge: (date: string) => http<Challenge>(`${base}/daily/${date}`),
	submitChallenge: (date: string, attempts: Attempt[]) =>
		http<ChallengeResult>(`${base}/daily/${date}/attempts`, json('POST', { attempts })),

	stats: (date: string) => http<PianoStats>(`${base}/stats?date=${date}`)
};

/** Query keys, shared by the pages, the dashboard tile and its progress hook. */
export const pianoKeys = {
	all: ['music', 'piano'] as const,
	settings: ['music', 'piano', 'settings'] as const,
	routines: ['music', 'piano', 'routines'] as const,
	challenge: (date: string) => ['music', 'piano', 'challenge', date] as const,
	stats: (date: string) => ['music', 'piano', 'stats', date] as const
};
