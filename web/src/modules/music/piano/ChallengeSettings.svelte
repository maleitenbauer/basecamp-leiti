<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { untrack } from 'svelte';
	import { today } from '$lib/dates';
	import { pianoApi, pianoKeys } from './api';
	import { withChanges } from './settings';
	import type { PianoSettings } from './types';

	let { settings }: { settings: PianoSettings } = $props();

	const queryClient = useQueryClient();

	// starts from the saved values; the parent re-creates the form (via {#key}) after a save
	let length = $state(untrack(() => settings.challengeLength));
	let passPercent = $state(untrack(() => settings.challengePassPercent));
	let routineId = $state<number | null>(untrack(() => settings.challengeRoutine?.id ?? null));
	let saved = $state(false);

	const routines = createQuery(() => ({ queryKey: pianoKeys.routines, queryFn: () => pianoApi.routines() }));

	function afterSave(next: PianoSettings) {
		saved = true;
		queryClient.setQueryData(pianoKeys.settings, next);
		// the routine link shows on the challenge, and a new routine shows on the Routine page
		queryClient.invalidateQueries({ queryKey: pianoKeys.all });
		queryClient.invalidateQueries({ queryKey: ['lifestyle', 'routine'] });
	}

	const save = createMutation(() => ({
		mutationFn: () =>
			pianoApi.saveSettings(
				withChanges(settings, { challengeLength: length, challengePassPercent: passPercent, challengeRoutineId: routineId })
			),
		onSuccess: afterSave
	}));

	const createRoutine = createMutation(() => ({
		mutationFn: () => pianoApi.createRoutine('Piano sight reading', today()),
		onSuccess: afterSave
	}));

	const missing = $derived(settings.challengeRoutine?.missing && routineId === settings.challengeRoutine.id);
</script>

<form
	onsubmit={(e) => {
		e.preventDefault();
		saved = false;
		save.mutate();
	}}
	class="space-y-3 text-sm"
>
	<div class="flex flex-wrap gap-4">
		<label class="flex items-center gap-2">
			Notes
			<input type="number" min="5" max="100" required bind:value={length} class="w-20 rounded-md bg-slate-800 px-2 py-1.5" />
		</label>
		<label class="flex items-center gap-2">
			Pass at
			<input type="number" min="50" max="100" required bind:value={passPercent} class="w-20 rounded-md bg-slate-800 px-2 py-1.5" />
			% right
		</label>
	</div>

	<label class="block">
		<span class="text-slate-400">Passing it ticks off this routine</span>
		<select
			value={routineId === null ? '' : String(routineId)}
			onchange={(e) => (routineId = e.currentTarget.value ? Number(e.currentTarget.value) : null)}
			class="mt-1 block w-full rounded-md bg-slate-800 px-2 py-1.5"
		>
			<option value="">— none —</option>
			{#if missing}<option value={String(routineId)}>(deleted routine)</option>{/if}
			{#each routines.data ?? [] as r (r.id)}
				<option value={String(r.id)}>{r.name}</option>
			{/each}
		</select>
	</label>
	{#if missing}
		<p class="text-xs text-amber-400">The linked routine was deleted. Pick another one or create a new one.</p>
	{/if}

	<div class="flex flex-wrap items-center gap-3">
		<button
			type="submit"
			disabled={save.isPending}
			class="rounded-md bg-brand-500 px-4 py-2 font-medium text-slate-950 hover:bg-brand-400 disabled:opacity-50"
		>
			Save
		</button>
		{#if !settings.challengeRoutine || missing}
			<button
				type="button"
				onclick={() => createRoutine.mutate()}
				disabled={createRoutine.isPending}
				class="rounded-md bg-slate-800 px-3 py-2 hover:bg-slate-700"
			>
				+ Create a daily "Piano sight reading" routine
			</button>
		{/if}
		{#if saved}<span class="text-emerald-400">Saved</span>{/if}
	</div>
	<p class="text-xs text-slate-500">Length and pass mark apply from the next day's challenge; today's stays as it is.</p>
	{#if save.isError}<p class="text-red-400">{save.error.message}</p>{/if}
	{#if createRoutine.isError}<p class="text-red-400">{createRoutine.error.message}</p>{/if}
</form>
