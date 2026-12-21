<script lang="ts">
	import SubmoduleShell from '$lib/components/SubmoduleShell.svelte';

	let { children } = $props();
</script>

<SubmoduleShell moduleId="music" submoduleId="piano">
	{@render children()}
</SubmoduleShell>
