/**
 * Every frontend module registers itself here. The navigation, the module cards and the submodule tabs are all
 * built from this tree:  module -> submodules -> pages (tabs).
 * To add a submodule: add an entry below and create the routes under src/routes/<module>/<submodule>/.
 * To also get a tile on the home dashboard, add a `<name>.widget.ts` next to the module's code (see docs/dashboard.md);
 * that one needs no entry here, it is discovered automatically.
 */
export interface PageInfo {
	id: string;
	name: string;
	href: string;
}

export interface SubmoduleInfo {
	id: string;
	name: string;
	href: string;
	description: string;
	pages: PageInfo[];
}

export interface ModuleInfo {
	id: string;
	name: string;
	href: string;
	icon: string;
	description: string;
	submodules: SubmoduleInfo[];
}

export const modules: ModuleInfo[] = [
	{
		id: 'gaming',
		name: 'Gaming',
		href: '/gaming',
		icon: '🎮',
		description: 'Games, training and improvement',
		submodules: [
			{
				id: 'cs2',
				name: 'Counter-Strike 2',
				href: '/gaming/cs2',
				description: 'Daily routine, session reviews and coach principles',
				pages: [
					{ id: 'overview', name: 'Overview', href: '/gaming/cs2' },
					{ id: 'matches', name: 'Matches', href: '/gaming/cs2/matches' },
					{ id: 'improvement', name: 'Improvement', href: '/gaming/cs2/improvement' },
					{ id: 'analysis', name: 'Analysis', href: '/gaming/cs2/analysis' }
				]
			}
		]
	},
	{
		id: 'lifestyle',
		name: 'Lifestyle',
		href: '/lifestyle',
		icon: '🌿',
		description: 'Todos, shopping and everyday life',
		submodules: [
			{
				id: 'todos',
				name: 'Todo List',
				href: '/lifestyle/todos',
				description: 'Things to do, with deadlines, notes and daily reminders',
				pages: [{ id: 'list', name: 'Todo list', href: '/lifestyle/todos' }]
			},
			{
				id: 'shopping',
				name: 'Shopping List',
				href: '/lifestyle/shopping',
				description: 'Shopping lists with autocomplete, quantities and easy moving between lists',
				pages: [{ id: 'lists', name: 'Lists', href: '/lifestyle/shopping' }]
			},
			{
				id: 'routine',
				name: 'Routine',
				href: '/lifestyle/routine',
				description: 'Daily and weekly routines, timed or just checked off, with a reminder of what is still open',
				pages: [{ id: 'routines', name: 'Routines', href: '/lifestyle/routine' }]
			},
			{
				id: 'fitness',
				name: 'Fitness',
				href: '/lifestyle/fitness',
				description: 'Daily calorie goal and meal log with your own food library; workout plans you run at the gym with a timer',
				pages: [
					{ id: 'nutrition', name: 'Nutrition', href: '/lifestyle/fitness' },
					{ id: 'training', name: 'Training', href: '/lifestyle/fitness/training' }
				]
			}
		]
	},
	{
		id: 'music',
		name: 'Music',
		href: '/music',
		icon: '🎹',
		description: 'Instrument practice',
		submodules: [
			{
				id: 'piano',
				name: 'Piano',
				href: '/music/piano',
				description: 'Sight-reading drills — name the note on the staff — and a daily challenge that ticks off a routine',
				pages: [
					{ id: 'practice', name: 'Practice', href: '/music/piano' },
					{ id: 'challenge', name: 'Daily challenge', href: '/music/piano/challenge' },
					{ id: 'progress', name: 'Progress', href: '/music/piano/progress' }
				]
			}
		]
	},
	{
		id: 'report',
		name: 'Report',
		href: '/report',
		icon: '📊',
		description: 'Your week at a glance, across every module',
		submodules: [
			{
				id: 'weekly',
				name: 'Weekly report',
				href: '/report',
				description: 'What you got done this week and how it compares to your goals, from every module',
				pages: [{ id: 'weekly', name: 'Weekly report', href: '/report' }]
			}
		]
	}
];

export function findModule(moduleId: string): ModuleInfo | undefined {
	return modules.find((m) => m.id === moduleId);
}

export function findSubmodule(moduleId: string, submoduleId: string) {
	const module = findModule(moduleId);
	const submodule = module?.submodules.find((s) => s.id === submoduleId);
	return module && submodule ? { module, submodule } : undefined;
}
