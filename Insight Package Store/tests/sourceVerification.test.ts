import assert from "node:assert/strict";
import test from "node:test";
import { parseContentRangeTotal, validateSourceSample } from "../../shared/package-store/sourceVerification.mjs";

test("source verifier parses ranged totals and accepts split response chunks", () => {
    assert.equal(parseContentRangeTotal("bytes 0-7/1234"), 1234);
    assert.doesNotThrow(() => validateSourceSample(new Uint8Array([0x5a, 0x49, 0x4d, 0x04]), "ZIM", "valid"));
});

test("source verifier rejects HTML, truncated magic, and invalid ZIM signatures", () => {
    assert.throws(() => validateSourceSample(new TextEncoder().encode("<html>"), "GGUF", "html"), /GGUF magic/);
    assert.throws(() => validateSourceSample(new Uint8Array([0x5a, 0x49, 0x4d, 0x00]), "ZIM", "bad-zim"), /ZIM magic/);
});
