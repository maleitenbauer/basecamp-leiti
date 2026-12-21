<script lang="ts" module>
	import type { StaffNote } from './notes';

	export interface AnswerRecord {
		note: StaffNote;
		answer: number;
		exactOctave: boolean;
		ms: number;
		correct: boolean;
	}
</script>

<script lang="ts">
	import { onDestroy, onMount } from 'svelte';
	import Keyboard from './Keyboard.svelte';
	import { midi } from './midi.svelte';
	import { isCorrect, midiOf, noteName, pitchClass, pitchClassName } from './notes';
	import Staff from './Staff.svelte';
	import type { NoteNaming } from './types';

	let {
		next,
		total = null,
		naming,
		exactOctaveOnMidi = false,
		onanswer,
		onfinish,
		stopLabel = 'Finish'
	}: {
		/** The note to show at [index] (0-based), or null when the run is over. */
		next: (previous: StaffNote | null, index: number) => StaffNote | null;
		/** For "7 / 20"; null for open-ended practice. */
		total?: number | null;
		naming: NoteNaming;
		/** MIDI answers must hit the exact key, octave included. Buttons always judge just the note name. */
		exactOctaveOnMidi?: boolean;
		onanswer?: (record: AnswerRecord) => void;
		/** Called with every answer when the run is over or stopped early. */
		onfinish: (records: AnswerRecord[], stoppedEarly: boolean) => void;
		stopLabel?: string;
	} = $props();

	const RIGHT_PAUSE_MS = 350;
	const WRONG_PAUSE_MS = 1400;

	let records: AnswerRecord[] = [];
	let current = $state<StaffNote | null>(null);
	let shownAt = 0;
	let feedback = $state<'idle' | 'right' | 'wrong'>('idle');
	let lastWrong = $state<{ answer: number } | null>(null);
	let answered = $state(0);
	let right = $state(0);
	let streak = $state(0);
	let timer: ReturnType<typeof setTimeout> | undefined;
	let finished = false;

	function show(note: StaffNote | null) {
		if (!note) {
			finish(false);
			return;
		}
		current = note;
		feedback = 'idle';
		lastWrong = null;
		shownAt = performance.now();
	}

	function finish(early: boolean) {
		if (finished) return;
		finished = true;
		clearTimeout(timer);
		onfinish(records, early);
	}

	function answer(midiNote: number, exactOctave: boolean) {
		if (!current || feedback !== 'idle' || finished) return;
		const ms = Math.round(performance.now() - shownAt);
		const correct = isCorrect(current, midiNote, exactOctave);
		const record = { note: current, answer: midiNote, exactOctave, ms, correct };
		records.push(record);
		onanswer?.(record);
		answered += 1;
		if (correct) {
			right += 1;
			streak += 1;
			feedback = 'right';
		} else {
			streak = 0;
			feedback = 'wrong';
			lastWrong = { answer: midiNote };
		}
		const shown = current;
		timer = setTimeout(() => show(next(shown, answered)), correct ? RIGHT_PAUSE_MS : WRONG_PAUSE_MS);
	}

	/** Buttons and computer keys give a pitch class; send it in octave 4 and let only the class count. */
	const answerPitchClass = (pc: number) => answer(60 + pc, false);

	// computer keyboard: the letter is the natural, Shift+letter the sharp. German naming: H is B, B is B flat.
	function onkeydown(e: KeyboardEvent) {
		if (e.repeat || e.ctrlKey || e.metaKey || e.altKey) return;
		const target = e.target as HTMLElement | null;
		if (target && ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName)) return;
		const letter = e.code.startsWith('Key') ? e.code.slice(3) : '';
		const naturals: Record<string, number> =
			naming === 'GERMAN'
				? { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, H: 11, B: 10 }
				: { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11 };
		if (!(letter in naturals)) return;
		e.preventDefault();
		answerPitchClass(naturals[letter] + (e.shiftKey ? 1 : 0));
	}

	$effect(() => midi.onNote((n) => answer(n, exactOctaveOnMidi)));

	onDestroy(() => clearTimeout(timer));

	onMount(() => show(next(null, 0)));

	const marks = $derived.by(() => {
		if (!current || feedback === 'idle') return {};
		const solution = pitchClass(midiOf(current));
		if (feedback === 'right') return { [solution]: 'pressed-right' as const };
		const given = lastWrong ? pitchClass(lastWrong.answer) : -1;
		return { [given]: 'pressed-wrong' as const, [solution]: 'solution' as const };
	});
</script>

<svelte:window {onkeydown} />

<div class="space-y-3">
	<div class="flex items-center justify-between text-sm text-slate-400">
		<span>
			{#if total}{Math.min(answered + (feedback === 'idle' ? 1 : 0), total)} / {total}{:else}{answered} answered{/if}
			{#if answered > 0}· {Math.round((right / answered) * 100)}% right{/if}
		</span>
		{#if streak >= 3}<span class="text-brand-400">🔥 {streak} in a row</span>{/if}
		<button type="button" onclick={() => finish(true)} class="text-slate-400 hover:text-slate-200">{stopLabel}</button>
	</div>

	{#if current}
		<div class="flex justify-center rounded-lg border border-slate-800 bg-slate-900/60 p-2">
			<Staff note={current} {feedback} />
		</div>
		<p class="h-6 text-center text-sm">
			{#if feedback === 'right'}
				<span class="text-emerald-400">✓ {noteName(current, naming, true)}</span>
			{:else if feedback === 'wrong' && lastWrong}
				<span class="text-red-400">
					✗ It's <strong>{noteName(current, naming, true)}</strong> — you answered {pitchClassName(lastWrong.answer, naming)}
				</span>
			{/if}
		</p>
	{/if}

	<Keyboard {naming} onpress={answerPitchClass} disabled={feedback !== 'idle'} {marks} />

	<p class="text-center text-xs text-slate-500">
		Tap a key, type the letter (Shift = sharp{naming === 'GERMAN' ? ', B = B♭, H = B' : ''}){#if midi.status === 'ready'}, or play it on your MIDI keyboard{/if}.
	</p>
</div>
