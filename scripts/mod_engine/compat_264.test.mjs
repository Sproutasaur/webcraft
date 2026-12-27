import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

function loadTranslator(version) {
    const context = {
        console, TextEncoder, TextDecoder, URL, performance, setTimeout, clearTimeout,
        atob, btoa, Uint8Array, Int8Array, Int16Array, Uint16Array, Int32Array,
        Float32Array, Float64Array, BigInt64Array, DataView, ArrayBuffer,
    };
    context.self = context.window = context;
    context.__minecraftWebTargetVersion = { version };
    vm.createContext(context);
    vm.runInContext(readFileSync(new URL("../../target_teavm_263/wasm-gc/minecraft-web-jvm-translator.js", import.meta.url), "utf8"), context);
    return context.EaglerJvmTranslator;
}

test("26.4.1 target accepts its family ranges and keeps 26.3 backcompat", () => {
    const api = loadTranslator("26.4.1");
    assert.equal(api.targetMinecraftVersion, "26.4.1");
    assert.equal(api.targetMinecraftFamily, "26.4");
    assert.equal(api.engineVersionFits("26.4.1", "~26.4-"), true);
    assert.equal(api.engineVersionFits("26.4.1", "26.4.x"), true);
    assert.equal(api.engineVersionFits("26.4.1", ">=26.4 <26.5"), true);
    assert.equal(api.engineVersionFits("26.4.1", "~26.3-"), false);
    assert.equal(api.engineVersionFits("26.4.1", "26.3.x"), false);
});

test("invalid target configuration falls back to 26.3", () => {
    const api = loadTranslator("unknown");
    assert.equal(api.targetMinecraftVersion, "26.3");
    assert.equal(api.targetMinecraftFamily, "26.3");
    assert.equal(api.engineVersionFits("26.3", "26.3.x"), true);
});
