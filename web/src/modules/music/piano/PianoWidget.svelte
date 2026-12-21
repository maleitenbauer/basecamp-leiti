<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import { today } from '$lib/dates';
	import { pianoApi, pianoKeys } from './api';

	const date = today();

	// the same query as the challenge page and the progress hook
	const challenge = createQuery(() => ({ queryKey: pianoKeys.challenge(date), queryFn: () => pianoApi.challenge(date) }));
</script>

{#if challenge.isPending}
	<p class="text-sm text-slate-400">Loading…</p>
{:else if challenge.isError}
	<p class="text-sm text-red-400">{challenge.error.message}</p>
{:else}
	{@const c = challenge.data}
	{#if c.passed}
		<p class="text-sm text-emerald-400">✓ Today's challenge passed{c.bestCorrect !== null ? ` (${c.bestCorrect}/${c.notes.length})` : ''}</p>
	{:else}
		<p class="text-sm text-slate-300">
			Today's challenge: {c.notes.length} notes{c.bestCorrect !== null ? ` · best ${c.bestCorrect}, need ${c.toPass}` : ''}
		</p>
		<a
			href="/music/piano/challenge"
			class="mt-2 inline-block rounded-md bg-brand-500 px-3 py-1.5 text-sm font-medium text-slate-950 hover:bg-brand-400"
		>
			{c.attempts === 0 ? 'Start' : 'Try again'}
		</a>
	{/if}
	{#if c.streak > 0}<p class="mt-2 text-xs text-brand-400">🔥 {c.streak} day{c.streak === 1 ? '' : 's'} in a row</p>{/if}
{/if}
