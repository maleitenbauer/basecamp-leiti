<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import { prettyDate, today, weekday } from '$lib/dates';
	import { pianoApi, pianoKeys } from './api';
	import { noteName, parseNote } from './notes';
	import type { Clef, NoteStat } from './types';

	const date = today();
	const stats = createQuery(() => ({ queryKey: pianoKeys.stats(date), queryFn: () => pianoApi.stats(date) }));
	const settings = createQuery(() => ({ queryKey: pianoKeys.settings, queryFn: () => pianoApi.settings() }));

	const naming = $derived(settings.data?.noteNaming ?? 'ENGLISH');
	const byClef = $derived.by(() => {
		const groups: Partial<Record<Clef, NoteStat[]>> = {};
		for (const n of stats.data?.notes ?? []) (groups[n.clef] ??= []).push(n);
		return groups;
	});
	const weakest = $derived(
		(stats.data?.notes ?? [])
			.filter((n) => n.attempts >= 3)
			.map((n) => ({ ...n, rate: n.correct / n.attempts }))
			.filter((n) => n.rate < 0.9)
			.sort((a, b) => a.rate - b.rate || b.averageMs - a.averageMs)
			.slice(0, 5)
	);
	const last30 = $derived(stats.data?.days ?? []);
	const notes30 = $derived(last30.reduce((a, d) => a + d.notes, 0));
	const correct30 = $derived(last30.reduce((a, d) => a + d.correct, 0));

	function tint(n: NoteStat): string {
		const rate = n.correct / n.attempts;
		if (rate >= 0.9) return 'border-emerald-700 bg-emerald-900/40';
		if (rate >= 0.7) return 'border-amber-700 bg-amber-900/30';
		return 'border-red-700 bg-red-900/30';
	}
</script>

<main class="mx-auto max-w-2xl space-y-5 p-4 sm:p-6">
	{#if stats.isPending}
		<p class="text-slate-400">Loading…</p>
	{:else if stats.isError}
		<p class="text-red-400">Could not load your progress: {stats.error.message}</p>
	{:else if stats.data.totalSessions === 0}
		<p class="rounded-lg border border-dashed border-slate-700 p-6 text-sm text-slate-400">
			Nothing yet. <a href="/music/piano" class="text-brand-400 hover:text-brand-300">Practise a few notes</a> and your
			progress shows up here.
		</p>
	{:else}
		{@const s = stats.data}
		<section class="grid grid-cols-2 gap-3 sm:grid-cols-4">
			<div class="rounded-lg border border-slate-800 p-3">
				<div class="text-2xl font-semibold text-brand-400">🔥 {s.streak}</div>
				<div class="text-xs text-slate-400">challenge streak</div>
			</div>
			<div class="rounded-lg border border-slate-800 p-3">
				<div class="text-2xl font-semibold">{s.bestStreak}</div>
				<div class="text-xs text-slate-400">best streak</div>
			</div>
			<div class="rounded-lg border border-slate-800 p-3">
				<div class="text-2xl font-semibold">{notes30}</div>
				<div class="text-xs text-slate-400">notes, last 30 days</div>
			</div>
			<div class="rounded-lg border border-slate-800 p-3">
				<div class="text-2xl font-semibold">{notes30 ? Math.round((correct30 / notes30) * 100) : 0}%</div>
				<div class="text-xs text-slate-400">right, last 30 days</div>
			</div>
		</section>

		<section>
			<h3 class="mb-2 text-sm font-semibold text-slate-300">Last 30 days</h3>
			<div class="grid grid-cols-10 gap-1.5 sm:grid-cols-15">
				{#each last30 as d (d.date)}
					<div
						class="aspect-square rounded {d.challengePassed
							? 'bg-emerald-500'
							: d.notes > 0
								? 'bg-slate-600'
								: 'bg-slate-800'}"
						title="{weekday(d.date)} {prettyDate(d.date)}: {d.notes} notes{d.challengePassed ? ', challenge passed' : ''}"
					></div>
				{/each}
			</div>
			<p class="mt-1 text-xs text-slate-500">Green: challenge passed · grey: practised</p>
		</section>

		{#if weakest.length}
			<section>
				<h3 class="mb-2 text-sm font-semibold text-slate-300">Needs work</h3>
				<ul class="space-y-1 text-sm">
					{#each weakest as n (n.clef + n.note)}
						<li>
							<span class="font-medium">{noteName(parseNote(n.clef, n.note), naming, true)}</span>
							<span class="text-slate-500">({n.clef === 'TREBLE' ? 'treble' : 'bass'})</span> —
							{Math.round(n.rate * 100)}% of {n.attempts}, {(n.averageMs / 1000).toFixed(1)} s
						</li>
					{/each}
				</ul>
			</section>
		{/if}

		{#each ['TREBLE', 'BASS'] as const as clef (clef)}
			{#if byClef[clef]?.length}
				<section>
					<h3 class="mb-2 text-sm font-semibold text-slate-300">{clef === 'TREBLE' ? 'Treble' : 'Bass'} clef, every note</h3>
					<div class="flex flex-wrap gap-1.5">
						{#each byClef[clef] ?? [] as n (n.note)}
							<div class="rounded border px-2 py-1 text-xs {tint(n)}" title="{n.correct} of {n.attempts} right, {(n.averageMs / 1000).toFixed(1)} s on average">
								<div class="font-medium">{noteName(parseNote(n.clef, n.note), naming, true)}</div>
								<div class="text-slate-400">{Math.round((n.correct / n.attempts) * 100)}%</div>
							</div>
						{/each}
					</div>
				</section>
			{/if}
		{/each}
		<p class="text-xs text-slate-500">{s.totalSessions} sessions in total.</p>
	{/if}
</main>
