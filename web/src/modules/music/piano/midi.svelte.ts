/**
 * A MIDI keyboard as an answer input, through the Web MIDI API (Chrome / Edge / Android; not Safari or iOS). Needs a
 * secure context, which Tailscale Serve's HTTPS (and localhost) provides. Only note-on with a velocity counts.
 */
export type MidiStatus = 'unsupported' | 'off' | 'connecting' | 'ready' | 'denied';

export class MidiInput {
	status = $state<MidiStatus>(
		typeof navigator !== 'undefined' && 'requestMIDIAccess' in navigator ? 'off' : 'unsupported'
	);
	devices = $state<string[]>([]);

	#access: MIDIAccess | null = null;
	#listeners = new Set<(midi: number) => void>();

	async enable() {
		if (this.status === 'unsupported' || this.status === 'ready' || this.status === 'connecting') return;
		this.status = 'connecting';
		try {
			this.#access = await navigator.requestMIDIAccess();
			this.#access.onstatechange = () => this.#attach();
			this.#attach();
			this.status = 'ready';
		} catch {
			this.status = 'denied';
		}
	}

	/** Subscribes to note-on; returns the unsubscribe function. */
	onNote(listener: (midi: number) => void): () => void {
		this.#listeners.add(listener);
		return () => this.#listeners.delete(listener);
	}

	#attach() {
		if (!this.#access) return;
		const names: string[] = [];
		this.#access.inputs.forEach((input) => {
			names.push(input.name ?? 'MIDI input');
			input.onmidimessage = (e) => {
				const data = e.data;
				if (!data || data.length < 3) return;
				const command = data[0] & 0xf0;
				if (command === 0x90 && data[2] > 0) this.#listeners.forEach((l) => l(data[1]));
			};
		});
		this.devices = names;
	}
}

/** One shared instance, so permission is asked once per page load and the device list survives tab switches. */
export const midi = new MidiInput();
