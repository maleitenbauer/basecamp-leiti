<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { today } from '$lib/dates';
	import { pianoApi, pianoKeys } from './api';
	import NotePoolSettings from './NotePoolSettings.svelte';
	import { addToStats, noteName, pickNext, pool, spelled, statKey, type StaffNote } from './notes';
	import { exactOctavePref } from './settings';
	import Trainer, { type AnswerRecord } from './Trainer.svelte';
	import type { NoteStat, SessionResult } from './types';

	const date = today();
	const queryClient = useQueryClient();

	const settings = createQuery(() => ({ queryKey: pianoKeys.settings, queryFn: () => pianoApi.settings() }));
	const stats = createQuery(() => ({ queryKey: pianoKeys.stats(date), queryFn: () => pianoApi.stats(date) }));

	const LENGTHS = [10, 20, 50, 0]; // 0 = until I stop
	let length = $state(20);
	let exactOctave = $state(exactOctavePref.get());

	let phase = $state<'setup' | 'running' | 'done'>('setup');
	let run = $state(0); // remounts the trainer for "again"
	let notes: StaffNote[] = [];
	let liveStats = new Map<string, NoteStat>();
	let records = $state<AnswerRecord[]>([]);

	const submit = createMutation(() => ({
		mutationFn: (answers: AnswerRecord[]) =>
			pianoApi.recordPractice(
				date,
				answers.map((r) => ({ clef: r.note.clef, note: spelled(r.note), answer: r.answer, exactOctave: r.exactOctave, ms: r.ms }))
			),
		onSuccess: () => queryClient.invalidateQueries({ queryKey: pianoKeys.all })
	}));

	function start() {
		const s = settings.data;
		if (!s) return;
		notes = pool(s.clef, s.ledgerLines, s.accidentals);
		liveStats = new Map((stats.data?.notes ?? []).map((n) => [statKey(n.clef, n.note), n]));
		records = [];
		submit.reset();
		run += 1;
		phase = 'running';
	}

	function finished(answers: AnswerRecord[]) {
		records = answers;
		phase = answers.length > 0 ? 'done' : 'setup';
		if (answers.length > 0) submit.mutate(answers);
	}

	/** Notes missed in this run, most-missed first. */
	const missed = $derived.by(() => {
		const counts = new Map<string, { note: StaffNote; wrong: number }>();
		for (const r of records.filter((r) => !r.correct)) {
			const key = statKey(r.note.clef, spelled(r.note));
			const entry = counts.get(key) ?? { note: r.note, wrong: 0 };
			entry.wrong += 1;
			counts.set(key, entry);
		}
		return [...counts.values()].sort((a, b) => b.wrong - a.wrong).slice(0, 6);
	});

	const summary = $derived<SessionResult | null>(
		submit.data ??
			(records.length
				? {
						notes: records.length,
						correct: records.filter((r) => r.correct).length,
						averageMs: Math.round(records.reduce((a, r) => a + Math.min(r.ms, 30_000), 0) / records.length),
						results: records.map((r) => r.correct)
					}
				: null)
	);
</script>

<main class="mx-auto max-w-2xl space-y-4 p-4 sm:p-6">
	{#if settings.isPending}
		<p class="text-slate-400">Loading…</p>
	{:else if settings.isError}
		<p class="text-red-400">Could not load your piano settings: {settings.error.message}</p>
	{:else if phase === 'running'}
		{#key run}
			<Trainer
				naming={settings.data.noteNaming}
				total={length || null}
				exactOctaveOnMidi={exactOctave}
				next={(previous, index) => (length && index >= length ? null : pickNext(notes, liveStats, previous))}
				onanswer={(r) => addToStats(liveStats, r.note, r.correct, r.ms)}
				onfinish={finished}
			/>
		{/key}
	{:else}
		{#if phase === 'done' && summary}
			<section class="rounded-lg border border-slate-700 p-4">
				<h2 class="text-lg font-semibold">
					{summary.correct} of {summary.notes} right
					<span class="text-slate-400">({Math.round((summary.correct / summary.notes) * 100)}%)</span>
				</h2>
				<p class="text-sm text-slate-400">{(summary.averageMs / 1000).toFixed(1)} s per note on average</p>
				{#if missed.length}
					<p class="mt-2 text-sm text-slate-300">
						Missed: {missed.map((m) => `${noteName(m.note, settings.data.noteNaming, true)}${m.wrong > 1 ? ` ×${m.wrong}` : ''}`).join(', ')}
					</p>
					<p class="text-xs text-slate-500">These come up more often next time.</p>
				{:else}
					<p class="mt-2 text-sm text-emerald-400">No mistakes. 🎉</p>
				{/if}
				{#if submit.isError}<p class="mt-2 text-sm text-red-400">Could not save this session: {submit.error.message}</p>{/if}
			</section>
		{/if}

		<section class="space-y-3">
			<h2 class="text-lg font-semibold">{phase === 'done' ? 'Again?' : 'Sight-reading practice'}</h2>
			{#if phase === 'setup'}
				<p class="text-sm text-slate-400">
					A note appears on the staff — name it. Notes you miss or read slowly come up more often.
				</p>
			{/if}
			<div class="flex flex-wrap items-center gap-2 text-sm">
				<span class="text-slate-400">Notes</span>
				{#each LENGTHS as n (n)}
					<button
						type="button"
						onclick={() => (length = n)}
						class="rounded-md px-3 py-1.5 {length === n ? 'bg-brand-500 font-medium text-slate-950' : 'bg-slate-800 hover:bg-slate-700'}"
					>
						{n || '∞'}
					</button>
				{/each}
			</div>
			<button
				type="button"
				onclick={start}
				disabled={stats.isPending}
				class="rounded-md bg-brand-500 px-5 py-2.5 font-medium text-slate-950 hover:bg-brand-400 disabled:opacity-50"
			>
				Start
			</button>
			<a href="/music/piano/challenge" class="ml-3 text-sm text-brand-400 hover:text-brand-300">Today's challenge →</a>
		</section>

		<details class="rounded-lg border border-slate-800 p-3">
			<summary class="cursor-pointer text-sm text-slate-400">Notes &amp; input</summary>
			<div class="mt-3">
				<NotePoolSettings settings={settings.data} bind:exactOctave />
			</div>
		</details>
	{/if}
</main>
