/**
 * Notes as written on a staff, mirroring api/.../music/piano/PianoNotes.kt. Practice picks notes here in the browser
 * (instant, and weighted towards your weak notes); the daily challenge comes from the server.
 */
import type { Clef, ClefChoice, NoteDto, NoteNaming, NoteStat } from './types';

export interface StaffNote {
	clef: Clef;
	/** 0 = C … 6 = B */
	step: number;
	/** scientific pitch: C4 is middle C */
	octave: number;
	/** -1 flat, 0 natural, 1 sharp */
	accidental: number;
}

const LETTERS = 'CDEFGAB';
const SEMITONES = [0, 2, 4, 5, 7, 9, 11];

/** Diatonic position, counting every line and space: C4 = 28. */
export const diatonic = (n: StaffNote) => n.octave * 7 + n.step;
export const midiOf = (n: StaffNote) => 12 * (n.octave + 1) + SEMITONES[n.step] + n.accidental;
export const pitchClass = (midi: number) => ((midi % 12) + 12) % 12;

/** "F#4" — the wire format. */
export const spelled = (n: StaffNote) => `${LETTERS[n.step]}${n.accidental === 1 ? '#' : n.accidental === -1 ? 'b' : ''}${n.octave}`;

export function parseNote(clef: Clef, text: string): StaffNote {
	const m = /^([A-G])([#b]?)(-?\d)$/.exec(text);
	if (!m) throw new Error(`Not a note: ${text}`);
	return { clef, step: LETTERS.indexOf(m[1]), octave: Number(m[3]), accidental: m[2] === '#' ? 1 : m[2] === 'b' ? -1 : 0 };
}

export const fromDto = (dto: NoteDto) => parseNote(dto.clef, dto.note);
export const toDto = (n: StaffNote): NoteDto => ({ clef: n.clef, note: spelled(n) });
export const sameNote = (a: StaffNote, b: StaffNote) => a.clef === b.clef && spelled(a) === spelled(b);

function fromDiatonic(clef: Clef, d: number, accidental = 0): StaffNote {
	return { clef, step: ((d % 7) + 7) % 7, octave: Math.floor(d / 7), accidental };
}

/** Bottom and top staff line: treble E4–F5, bass G2–A3. */
export const STAFF_LINES: Record<Clef, [number, number]> = { TREBLE: [30, 38], BASS: [18, 26] };

/** Every note needing at most [ledgerLines] ledger lines; with accidentals also sharp/flat, minus E#, Fb, B#, Cb. */
export function pool(choice: ClefChoice, ledgerLines: number, accidentals: boolean): StaffNote[] {
	const clefs: Clef[] = choice === 'BOTH' ? ['TREBLE', 'BASS'] : [choice];
	return clefs.flatMap((clef) => {
		const [bottom, top] = STAFF_LINES[clef];
		const notes: StaffNote[] = [];
		for (let d = bottom - 1 - 2 * ledgerLines; d <= top + 1 + 2 * ledgerLines; d++) {
			const natural = fromDiatonic(clef, d);
			notes.push(natural);
			if (accidentals) {
				if (natural.step !== 2 && natural.step !== 6) notes.push({ ...natural, accidental: 1 });
				if (natural.step !== 3 && natural.step !== 0) notes.push({ ...natural, accidental: -1 });
			}
		}
		return notes;
	});
}

/** Note-name buttons and the on-screen keyboard answer a pitch class; a MIDI keyboard can be held to the exact key. */
export function isCorrect(shown: StaffNote, answerMidi: number, exactOctave: boolean): boolean {
	return exactOctave ? answerMidi === midiOf(shown) : pitchClass(answerMidi) === pitchClass(midiOf(shown));
}

/**
 * Picks the next practice note, favouring notes you get wrong or read slowly. A note you've never seen counts as
 * half-known, so new notes come up early. Naturals are four times as likely as a given sharp or flat.
 */
export function pickNext(notes: StaffNote[], stats: Map<string, NoteStat>, previous: StaffNote | null): StaffNote {
	const candidates = previous && notes.length > 1 ? notes.filter((n) => !sameNote(n, previous)) : notes;
	const weights = candidates.map((n) => {
		const s = stats.get(statKey(n.clef, spelled(n)));
		const attempts = s?.attempts ?? 0;
		const errorRate = (attempts - (s?.correct ?? 0) + 1) / (attempts + 2);
		const slowness = Math.min(1, (s?.averageMs ?? 2000) / 4000);
		return (n.accidental === 0 ? 4 : 1) * (1 + 3 * errorRate + slowness);
	});
	let r = Math.random() * weights.reduce((a, b) => a + b, 0);
	for (let i = 0; i < candidates.length; i++) {
		r -= weights[i];
		if (r < 0) return candidates[i];
	}
	return candidates[candidates.length - 1];
}

export const statKey = (clef: Clef, note: string) => `${clef}:${note}`;

/** Updates a stats map in place after an answer, so the next pick in the same session already adapts. */
export function addToStats(stats: Map<string, NoteStat>, n: StaffNote, correct: boolean, ms: number) {
	const key = statKey(n.clef, spelled(n));
	const s = stats.get(key) ?? { clef: n.clef, note: spelled(n), attempts: 0, correct: 0, averageMs: 0 };
	const attempts = s.attempts + 1;
	stats.set(key, {
		...s,
		attempts,
		correct: s.correct + (correct ? 1 : 0),
		averageMs: Math.round((s.averageMs * s.attempts + Math.min(ms, 30_000)) / attempts)
	});
}

// ---- names ----

const GERMAN_SHARP = ['Cis', 'Dis', 'Eis', 'Fis', 'Gis', 'Ais', 'His'];
const GERMAN_FLAT = ['Ces', 'Des', 'Es', 'Fes', 'Ges', 'As', 'B'];
const GERMAN_NATURAL = ['C', 'D', 'E', 'F', 'G', 'A', 'H'];

/** "F♯", or "Fis" in German naming; [withOctave] adds "4". */
export function noteName(n: StaffNote, naming: NoteNaming, withOctave = false): string {
	let name: string;
	if (naming === 'GERMAN') {
		name = (n.accidental === 1 ? GERMAN_SHARP : n.accidental === -1 ? GERMAN_FLAT : GERMAN_NATURAL)[n.step];
	} else {
		name = LETTERS[n.step] + (n.accidental === 1 ? '♯' : n.accidental === -1 ? '♭' : '');
	}
	return withOctave ? `${name}${n.octave}` : name;
}

/** Labels for the white keys C…B. */
export const whiteKeyLabels = (naming: NoteNaming) => (naming === 'GERMAN' ? GERMAN_NATURAL : LETTERS.split(''));

/** The name of a pitch class as a key, e.g. for "you pressed C♯". Black keys get both spellings. */
export function pitchClassName(pc: number, naming: NoteNaming): string {
	const names =
		naming === 'GERMAN'
			? ['C', 'Cis/Des', 'D', 'Dis/Es', 'E', 'F', 'Fis/Ges', 'G', 'Gis/As', 'A', 'Ais/B', 'H']
			: ['C', 'C♯/D♭', 'D', 'D♯/E♭', 'E', 'F', 'F♯/G♭', 'G', 'G♯/A♭', 'A', 'A♯/B♭', 'B'];
	return names[pitchClass(pc)];
}
