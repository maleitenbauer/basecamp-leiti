import { defineWidget } from '$lib/dashboard/types';
import PianoWidget from './PianoWidget.svelte';
import { usePianoProgress } from './progress';

export default defineWidget({
	id: 'music.piano',
	title: 'Piano',
	moduleId: 'music',
	href: '/music/piano/challenge',
	order: 45,
	component: PianoWidget,
	progress: usePianoProgress
});
