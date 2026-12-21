import type { PianoSettings, SaveSettings } from './types';

/** The full PUT body from what's saved, with some fields changed (the endpoint replaces everything). */
export function withChanges(settings: PianoSettings, changes: Partial<SaveSettings>): SaveSettings {
	return {
		clef: settings.clef,
		ledgerLines: settings.ledgerLines,
		accidentals: settings.accidentals,
		noteNaming: settings.noteNaming,
		challengeLength: settings.challengeLength,
		challengePassPercent: settings.challengePassPercent,
		challengeRoutineId: settings.challengeRoutine?.id ?? null,
		...changes
	};
}

const EXACT_OCTAVE_KEY = 'piano.exactOctaveOnMidi';

/** Per device, since it only matters where a MIDI keyboard is plugged in. */
export const exactOctavePref = {
	get: (): boolean => {
		try {
			return localStorage.getItem(EXACT_OCTAVE_KEY) === 'true';
		} catch {
			return false;
		}
	},
	set: (value: boolean) => {
		try {
			localStorage.setItem(EXACT_OCTAVE_KEY, String(value));
		} catch {
			// private mode: just not remembered
		}
	}
};
