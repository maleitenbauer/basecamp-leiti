<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { prettyDate, today } from '$lib/dates';
	import { pianoApi, pianoKeys } from './api';
	import ChallengeSettings from './ChallengeSettings.svelte';
	import { fromDto, noteName } from './notes';
	import { exactOctavePref } from './settings';
	import Trainer, { type AnswerRecord } from './Trainer.svelte';
	import type { ChallengeResult } from './types';

	const date = today();
	const queryClient = useQueryClient();

	const challenge = createQuery(() => ({ queryKey: pianoKeys.challenge(date), queryFn: () => pianoApi.challenge(date) }));
	const settings = createQuery(() => ({ queryKey: pianoKeys.settings, queryFn: () => pianoApi.settings() }));

	let phase = $state<'idle' | 'running' | 'result' | 'stopped'>('idle');
	let run = $state(0);
	let records = $state<AnswerRecord[]>([]);
	const exactOctave = exactOctavePref.get();

	const submit = createMutation(() => ({
		mutationFn: (answers: AnswerRecord[]) =>
			pianoApi.submitChallenge(
				date,
				answers.map((r) => ({ answer: r.answer, exactOctave: r.exactOctave, ms: r.ms }))
			),
		onSuccess: (result: ChallengeResult) => {
			queryClient.setQueryData(pianoKeys.challenge(date), result.challenge);
			queryClient.invalidateQueries({ queryKey: pianoKeys.all });
			if (result.routineTicked) queryClient.invalidateQueries({ queryKey: ['lifestyle', 'routine'] });
		}
	}));

	function start() {
		records = [];
		submit.reset();
		run += 1;
		phase = 'running';
	}

	function finished(answers: AnswerRecord[], stoppedEarly: boolean) {
		records = answers;
		if (stoppedEarly) {
			phase = 'stopped';
			return;
		}
		phase = 'result';
		submit.mutate(answers);
	}

	const naming = $derived(settings.data?.noteNaming ?? 'ENGLISH');
</script>

<main class="mx-auto max-w-2xl space-y-4 p-4 sm:p-6">
	{#if challenge.isPending}
		<p class="text-slate-400">Loading…</p>
	{:else if challenge.isError}
		<p class="text-red-400">Could not load today's challenge: {challenge.error.message}</p>
	{:else if phase === 'running'}
		{@const notes = challenge.data.notes}
		{#key run}
			<Trainer
				{naming}
				total={notes.length}
				exactOctaveOnMidi={exactOctave}
				next={(_, index) => (index < notes.length ? fromDto(notes[index]) : null)}
				onfinish={finished}
				stopLabel="Give up"
			/>
		{/key}
	{:else}
		{@const c = challenge.data}
		<div class="flex flex-wrap items-baseline justify-between gap-2">
			<div>
				<h2 class="text-lg font-semibold">Daily challenge</h2>
				<p class="text-sm text-slate-400">{prettyDate(date)}</p>
			</div>
			{#if c.streak > 0}<span class="text-brand-400">🔥 {c.streak} day{c.streak === 1 ? '' : 's'} in a row</span>{/if}
		</div>

		{#if phase === 'result'}
			<section class="rounded-lg border border-slate-700 p-4">
				{#if submit.isPending}
					<p class="text-slate-400">Checking…</p>
				{:else if submit.isError}
					<p class="text-red-400">Could not submit: {submit.error.message}</p>
					<button type="button" onclick={() => submit.mutate(records)} class="mt-2 text-sm text-brand-400 hover:text-brand-300">
						Try again
					</button>
				{:else if submit.data}
					{@const r = submit.data}
					{@const wrong = records.filter((_rec, i) => !r.result.results[i]).map((rec) => noteName(rec.note, naming, true))}
					<h3 class="text-lg font-semibold {r.passed ? 'text-emerald-400' : 'text-slate-200'}">
						{r.result.correct} of {r.result.notes} right —
						{#if r.newlyPassed}passed! 🎉{:else if r.passed}passed{:else}not quite{/if}
					</h3>
					{#if !r.passed}
						<p class="text-sm text-slate-400">You need {c.toPass}. Have another go.</p>
					{/if}
					{#if r.routineTicked}
						<p class="mt-1 text-sm text-emerald-400">✓ Ticked off your routine "{r.routineName}".</p>
					{/if}
					{#if wrong.length}<p class="mt-1 text-sm text-slate-400">Missed: {wrong.join(', ')}</p>{/if}
				{/if}
			</section>
		{:else if phase === 'stopped'}
			<p class="rounded-lg border border-slate-800 p-3 text-sm text-slate-400">
				Stopped after {records.length} of {c.notes.length} — a challenge only counts when finished.
			</p>
		{/if}

		<section class="rounded-lg border border-slate-800 p-4 text-sm">
			{#if c.passed}
				<p class="text-emerald-400">✓ Passed today{c.bestCorrect !== null ? ` — best ${c.bestCorrect} of ${c.notes.length}` : ''}.</p>
				<p class="mt-1 text-slate-400">You can play it again for a better score.</p>
			{:else}
				<p>
					{c.notes.length} notes · pass with {c.toPass} right ({c.passPercent}%)
					{#if c.bestCorrect !== null}<span class="text-slate-400"> · best so far {c.bestCorrect}</span>{/if}
				</p>
			{/if}
			<p class="mt-2 text-slate-400">
				{#if c.routine && !c.routine.missing}
					Passing ticks off your routine <a href="/lifestyle/routine" class="text-brand-400 hover:text-brand-300">"{c.routine.name}"</a>.
				{:else if c.routine?.missing}
					<span class="text-amber-400">The routine it was linked to was deleted.</span>
				{:else}
					Not linked to a routine yet — set one in the settings below.
				{/if}
			</p>
		</section>

		<button
			type="button"
			onclick={start}
			class="rounded-md bg-brand-500 px-5 py-2.5 font-medium text-slate-950 hover:bg-brand-400"
		>
			{c.attempts === 0 ? 'Start' : c.passed ? 'Play again' : 'Try again'}
		</button>
		<p class="text-xs text-slate-500">The same notes all day, from the clef and range set on the Practice tab.</p>

		<details class="rounded-lg border border-slate-800 p-3" open={!c.routine}>
			<summary class="cursor-pointer text-sm text-slate-400">Challenge settings</summary>
			<div class="mt-3">
				{#if settings.isPending}
					<p class="text-sm text-slate-400">Loading…</p>
				{:else if settings.isError}
					<p class="text-sm text-red-400">{settings.error.message}</p>
				{:else}
					{#key settings.data}
						<ChallengeSettings settings={settings.data} />
					{/key}
				{/if}
			</div>
		</details>
	{/if}
</main>
