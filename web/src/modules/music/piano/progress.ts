import { createQuery } from '@tanstack/svelte-query';
import { today } from '$lib/dates';
import type { TodayProgress } from '$lib/dashboard/types';
import { pianoApi, pianoKeys } from './api';

/**
 * Today's challenge as one thing to do — once you've started using piano practice. If the challenge is linked to a
 * routine it isn't counted here, since that routine already counts it in the routines part of the bar.
 */
export function usePianoProgress(enabled: () => boolean): () => TodayProgress | null {
	const date = today();
	const challenge = createQuery(() => ({
		queryKey: pianoKeys.challenge(date),
		queryFn: () => pianoApi.challenge(date),
		enabled: enabled()
	}));

	return () => {
		const c = challenge.data;
		if (!c || !c.active || (c.routine && !c.routine.missing)) return null;
		return { done: c.passed ? 1 : 0, total: 1 };
	};
}
