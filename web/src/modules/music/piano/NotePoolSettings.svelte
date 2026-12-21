<script lang="ts">
	import { createMutation, useQueryClient } from '@tanstack/svelte-query';
	import { pianoApi, pianoKeys } from './api';
	import { midi } from './midi.svelte';
	import { pool } from './notes';
	import { exactOctavePref, withChanges } from './settings';
	import type { ClefChoice, NoteNaming, PianoSettings } from './types';

	let { settings, exactOctave = $bindable() }: { settings: PianoSettings; exactOctave: boolean } = $props();

	const queryClient = useQueryClient();

	const save = createMutation(() => ({
		mutationFn: (changes: Parameters<typeof withChanges>[1]) => pianoApi.saveSettings(withChanges(settings, changes)),
		onSuccess: (saved) => queryClient.setQueryData(pianoKeys.settings, saved)
	}));

	const clefs: { id: ClefChoice; label: string }[] = [
		{ id: 'TREBLE', label: 'Treble' },
		{ id: 'BASS', label: 'Bass' },
		{ id: 'BOTH', label: 'Both' }
	];
	const ledgerOptions = [
		{ n: 0, label: 'None' },
		{ n: 1, label: '1' },
		{ n: 2, label: '2' },
		{ n: 3, label: '3' }
	];
	const namings: { id: NoteNaming; label: string }[] = [
		{ id: 'ENGLISH', label: 'C D E F G A B' },
		{ id: 'GERMAN', label: 'C D E F G A H' }
	];

	const poolSize = $derived(pool(settings.clef, settings.ledgerLines, settings.accidentals).length);

	const chip = (active: boolean) =>
		`rounded-md px-3 py-1.5 text-sm ${active ? 'bg-brand-500 font-medium text-slate-950' : 'bg-slate-800 hover:bg-slate-700'}`;
</script>

<div class="space-y-3 text-sm">
	<div class="flex flex-wrap items-center gap-2">
		<span class="w-28 text-slate-400">Clef</span>
		{#each clefs as c (c.id)}
			<button type="button" class={chip(settings.clef === c.id)} disabled={save.isPending} onclick={() => save.mutate({ clef: c.id })}>
				{c.label}
			</button>
		{/each}
	</div>
	<div class="flex flex-wrap items-center gap-2">
		<span class="w-28 text-slate-400">Ledger lines</span>
		{#each ledgerOptions as o (o.n)}
			<button
				type="button"
				class={chip(settings.ledgerLines === o.n)}
				disabled={save.isPending}
				onclick={() => save.mutate({ ledgerLines: o.n })}
			>
				{o.label}
			</button>
		{/each}
	</div>
	<label class="flex items-center gap-2">
		<span class="w-28 text-slate-400">Sharps &amp; flats</span>
		<input
			type="checkbox"
			checked={settings.accidentals}
			disabled={save.isPending}
			onchange={(e) => save.mutate({ accidentals: e.currentTarget.checked })}
			class="h-5 w-5"
		/>
	</label>
	<div class="flex flex-wrap items-center gap-2">
		<span class="w-28 text-slate-400">Note names</span>
		{#each namings as n (n.id)}
			<button
				type="button"
				class={chip(settings.noteNaming === n.id)}
				disabled={save.isPending}
				onclick={() => save.mutate({ noteNaming: n.id })}
			>
				{n.label}
			</button>
		{/each}
	</div>
	<p class="text-xs text-slate-500">{poolSize} different notes. These settings also shape the next daily challenge.</p>
	{#if save.isError}<p class="text-red-400">Could not save: {save.error.message}</p>{/if}

	<div class="border-t border-slate-800 pt-3">
		{#if midi.status === 'unsupported'}
			<p class="text-xs text-slate-500">MIDI keyboards work in Chrome and Edge (desktop and Android), not in Safari.</p>
		{:else if midi.status === 'ready'}
			<p class="text-xs text-emerald-400">
				MIDI: {midi.devices.length ? midi.devices.join(', ') : 'connected, no device plugged in yet'}
			</p>
			<label class="mt-2 flex items-center gap-2">
				<input
					type="checkbox"
					bind:checked={exactOctave}
					onchange={() => exactOctavePref.set(exactOctave)}
					class="h-5 w-5"
				/>
				<span>Must play the exact key (right octave)</span>
			</label>
		{:else if midi.status === 'denied'}
			<p class="text-xs text-red-400">MIDI access was blocked. Allow it in the browser's site settings and reload.</p>
		{:else}
			<button
				type="button"
				onclick={() => midi.enable()}
				disabled={midi.status === 'connecting'}
				class="rounded-md bg-slate-800 px-3 py-1.5 hover:bg-slate-700"
			>
				🎹 Use a MIDI keyboard
			</button>
		{/if}
	</div>
</div>
