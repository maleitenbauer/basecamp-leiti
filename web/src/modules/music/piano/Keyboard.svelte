<script lang="ts">
	import { whiteKeyLabels } from './notes';
	import type { NoteNaming } from './types';

	type Mark = 'pressed-right' | 'pressed-wrong' | 'solution';

	let {
		naming,
		onpress,
		disabled = false,
		marks = {},
		showLabels = true
	}: {
		naming: NoteNaming;
		/** pitch class 0 (C) … 11 (B) */
		onpress: (pitchClass: number) => void;
		disabled?: boolean;
		marks?: Partial<Record<number, Mark>>;
		showLabels?: boolean;
	} = $props();

	const WHITE = [0, 2, 4, 5, 7, 9, 11];
	// black keys: pitch class and the white key index they sit after
	const BLACK = [
		{ pc: 1, after: 0 },
		{ pc: 3, after: 1 },
		{ pc: 6, after: 3 },
		{ pc: 8, after: 4 },
		{ pc: 10, after: 5 }
	];

	const labels = $derived(whiteKeyLabels(naming));

	function tint(pc: number, black: boolean): string {
		const mark = marks[pc];
		if (mark === 'pressed-right' || mark === 'solution') return 'bg-emerald-500';
		if (mark === 'pressed-wrong') return 'bg-red-500';
		return black ? 'bg-slate-900 hover:bg-slate-700' : 'bg-slate-100 hover:bg-white';
	}
</script>

<div class="relative mx-auto flex h-36 w-full max-w-md select-none touch-manipulation" role="group" aria-label="Piano keys">
	{#each WHITE as pc, i (pc)}
		<button
			type="button"
			{disabled}
			onpointerdown={(e) => {
				e.preventDefault();
				onpress(pc);
			}}
			class="flex flex-1 items-end justify-center rounded-b-md border border-slate-500 pb-2 text-sm font-semibold text-slate-700 transition-colors {tint(pc, false)}"
			aria-label={labels[i]}
		>
			{#if showLabels}{labels[i]}{/if}
		</button>
	{/each}
	{#each BLACK as key (key.pc)}
		<button
			type="button"
			{disabled}
			onpointerdown={(e) => {
				e.preventDefault();
				onpress(key.pc);
			}}
			class="absolute top-0 z-10 h-[60%] w-[9%] -translate-x-1/2 rounded-b-md border border-slate-950 transition-colors {tint(key.pc, true)}"
			style="left: {((key.after + 1) / 7) * 100}%"
			aria-label="{labels[key.after]} sharp"
		></button>
	{/each}
</div>
