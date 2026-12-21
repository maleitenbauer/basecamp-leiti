<script lang="ts">
	import { diatonic, STAFF_LINES, type StaffNote } from './notes';

	let {
		note,
		feedback = 'idle'
	}: {
		note: StaffNote;
		/** colours the note after an answer */
		feedback?: 'idle' | 'right' | 'wrong';
	} = $props();

	// geometry: five lines 12 px apart; one diatonic step (line to space) is 6 px
	const STEP = 6;
	const BOTTOM_Y = 99;
	const NOTE_X = 140;
	const lineYs = [0, 1, 2, 3, 4].map((i) => BOTTOM_Y - i * 2 * STEP);

	const bottom = $derived(STAFF_LINES[note.clef][0]);
	const top = $derived(STAFF_LINES[note.clef][1]);
	const d = $derived(diatonic(note));
	const y = $derived(BOTTOM_Y - (d - bottom) * STEP);

	/** Ledger lines between the staff and the note (a note in the space beyond a ledger line still needs that line). */
	const ledgers = $derived.by(() => {
		const ys: number[] = [];
		for (let l = bottom - 2; l >= d; l -= 2) ys.push(BOTTOM_Y - (l - bottom) * STEP);
		for (let l = top + 2; l <= d; l += 2) ys.push(BOTTOM_Y - (l - bottom) * STEP);
		return ys;
	});

	const colour = $derived(feedback === 'right' ? '#34d399' : feedback === 'wrong' ? '#f87171' : '#e2e8f0');
	const accidental = $derived(note.accidental === 1 ? '♯' : note.accidental === -1 ? '♭' : '');
</script>

<svg viewBox="0 0 220 150" class="w-full max-w-md select-none" role="img" aria-label="A note on the {note.clef === 'TREBLE' ? 'treble' : 'bass'} staff">
	{#each lineYs as ly (ly)}
		<line x1="8" x2="212" y1={ly} y2={ly} stroke="#94a3b8" stroke-width="1.3" />
	{/each}
	<line x1="8" x2="8" y1={lineYs[4]} y2={lineYs[0]} stroke="#94a3b8" stroke-width="1.3" />

	<!-- clef glyphs: the G clef curls around the G line (2nd), the F clef's dots sit around the F line (4th) -->
	{#if note.clef === 'TREBLE'}
		<text x="14" y="104" font-size="70" fill="#cbd5e1" class="clef">𝄞</text>
	{:else}
		<text x="16" y="88" font-size="46" fill="#cbd5e1" class="clef">𝄢</text>
	{/if}

	{#each ledgers as ly (ly)}
		<line x1={NOTE_X - 16} x2={NOTE_X + 16} y1={ly} y2={ly} stroke="#94a3b8" stroke-width="1.3" />
	{/each}

	{#if accidental}
		<text x={NOTE_X - 26} y={y + (note.accidental === -1 ? 3 : 6)} font-size="20" fill={colour} text-anchor="middle">
			{accidental}
		</text>
	{/if}
	<!-- a whole note: an open, slightly tilted oval -->
	<ellipse
		cx={NOTE_X}
		cy={y}
		rx="8.5"
		ry="5.8"
		transform="rotate(-20 {NOTE_X} {y})"
		fill="none"
		stroke={colour}
		stroke-width="2.6"
	/>
</svg>

<style>
	.clef {
		font-family: 'Noto Music', 'Bravura', 'Segoe UI Symbol', 'Apple Symbols', 'Musica', serif;
	}
</style>
