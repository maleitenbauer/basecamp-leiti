export type Clef = 'TREBLE' | 'BASS';
export type ClefChoice = Clef | 'BOTH';
/** GERMAN: B is "H" and B flat is "B"; sharps and flats are Cis, Es, … */
export type NoteNaming = 'ENGLISH' | 'GERMAN';

export interface LinkedRoutine {
	id: number;
	name: string | null;
	/** The routine was deleted; passing ticks nothing off. */
	missing: boolean;
}

export interface PianoSettings {
	clef: ClefChoice;
	/** 0-3: notes needing at most this many ledger lines */
	ledgerLines: number;
	accidentals: boolean;
	noteNaming: NoteNaming;
	challengeLength: number;
	challengePassPercent: number;
	challengeRoutine: LinkedRoutine | null;
}

export interface SaveSettings {
	clef: ClefChoice;
	ledgerLines: number;
	accidentals: boolean;
	noteNaming: NoteNaming;
	challengeLength: number;
	challengePassPercent: number;
	challengeRoutineId: number | null;
}

export interface RoutineOption {
	id: number;
	name: string;
}

/** A note as written: "F#4" on the treble staff. */
export interface NoteDto {
	clef: Clef;
	note: string;
}

/** answer is a MIDI note number; exactOctave false judges only the pitch class. */
export interface Attempt {
	answer: number;
	exactOctave: boolean;
	ms: number;
}

export interface PracticeAttempt extends Attempt, NoteDto {}

export interface SessionResult {
	notes: number;
	correct: number;
	averageMs: number;
	results: boolean[];
}

export interface Challenge {
	date: string;
	notes: NoteDto[];
	passPercent: number;
	toPass: number;
	attempts: number;
	bestCorrect: number | null;
	passed: boolean;
	streak: number;
	routine: LinkedRoutine | null;
	/** Has practised or tried a challenge before. */
	active: boolean;
}

export interface ChallengeResult {
	result: SessionResult;
	passed: boolean;
	newlyPassed: boolean;
	routineTicked: boolean;
	routineName: string | null;
	streak: number;
	challenge: Challenge;
}

export interface NoteStat {
	clef: Clef;
	note: string;
	attempts: number;
	correct: number;
	averageMs: number;
}

export interface PianoStats {
	totalSessions: number;
	notes: NoteStat[];
	days: { date: string; notes: number; correct: number; challengePassed: boolean }[];
	streak: number;
	bestStreak: number;
}
