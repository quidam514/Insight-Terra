export function parseContentRangeTotal(value: string | null): number | undefined {
    const match = value?.match(/\/([0-9]+)$/);
    return match ? Number(match[1]) : undefined;
}

export function validateSourceSample(sample: Uint8Array, formatSpec: string | undefined, label: string): void {
    if (formatSpec?.includes("GGUF") && String.fromCharCode(...sample.slice(0, 4)) !== "GGUF") {
        throw new Error(`${label} did not contain GGUF magic bytes.`);
    }
    if (formatSpec?.includes("ZIM") && (sample[0] !== 0x5a || sample[1] !== 0x49 || sample[2] !== 0x4d || sample[3] !== 0x04)) {
        throw new Error(`${label} did not contain ZIM magic bytes.`);
    }
}
