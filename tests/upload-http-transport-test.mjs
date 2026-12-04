/**
 * Verifies the raw-binary upload transport in webui/src/module-api.js.
 *
 * The client is the real module (probe, 4 MiB slices, size reconciliation,
 * begin/commit sequencing); only the device side is simulated, because the
 * module paths are hard-coded to /data/adb/modules/font-settings. The real
 * cgi-bin scripts are covered byte-for-byte by upload-transfer-test.cjs.
 */
import assert from "node:assert/strict";
import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";

const UPLOAD_SLICE = 4 * 1024 * 1024;
const PORT = 7125;

// Minimal but structurally valid SFNT so inspectFont() accepts the payload.
function looksLikeFont(size) {
  const bytes = crypto.randomBytes(size);
  bytes.writeUInt32BE(0x00010000, 0);
  bytes.writeUInt16BE(1, 4);
  bytes.write("cmap", 12, "latin1");
  bytes.writeUInt32BE(0, 16);
  bytes.writeUInt32BE(0, 20);
  bytes.writeUInt32BE(0, 24);
  return new Uint8Array(bytes);
}

const state = { temp: null, puts: 0, begins: 0, commits: 0, seenSizes: [] };
const server = http.createServer((request, response) => {
  const url = new URL(request.url, `http://127.0.0.1:${PORT}`);
  const body = [];
  request.on("data", (chunk) => body.push(chunk));
  request.on("end", () => {
    const payload = Buffer.concat(body);
    if (url.pathname === "/cgi-bin/ping") {
      response.end("ok\n");
      return;
    }
    if (url.pathname === "/cgi-bin/put") {
      assert.equal(url.searchParams.get("role"), "chinese");
      fs.appendFileSync(state.temp, payload);
      state.puts += 1;
      state.seenSizes.push(payload.length);
      response.end(String(fs.statSync(state.temp).size));
      return;
    }
    if (url.pathname === "/cgi-bin/exec") {
      const command = payload.toString("utf8");
      if (command.includes("begin")) {
        state.begins += 1;
        fs.writeFileSync(state.temp, "");
        response.end("0\nok=begin");
        return;
      }
      if (command.includes("commit")) {
        state.commits += 1;
        const expected = Number(/commit chinese (\d+)/.exec(command)[1]);
        const actual = fs.statSync(state.temp).size;
        response.end(actual === expected ? "0\nok=commit" : "1\nerror=size_mismatch");
        return;
      }
      response.end("1\nerror=unsupported");
      return;
    }
    response.writeHead(404);
    response.end("missing\n");
  });
});

state.temp = path.join(os.tmpdir(), `font-upload-${process.pid}.bin`);

globalThis.document = { documentElement: { lang: "zh-CN" } };
globalThis.FontRoleIsolation = { isolateFont: (bytes) => bytes };

await new Promise((resolve) => server.listen(PORT, "127.0.0.1", resolve));

try {
  const { uploadRoleBytes, probeHttpBridge } = await import("../webui/src/module-api.js");
  assert.equal(await probeHttpBridge(), true, "probe should reach the stub server");

  const size = 9 * 1024 * 1024;
  const source = looksLikeFont(size);
  const progress = [];
  await uploadRoleBytes("chinese", "Test.ttf", source, { onProgress: (value) => progress.push(value) });

  const written = fs.readFileSync(state.temp);
  assert.equal(written.length, size, "uploaded size");
  assert.ok(Buffer.from(source).equals(written), "uploaded bytes differ");
  assert.equal(state.puts, Math.ceil(size / UPLOAD_SLICE), "slice count");
  assert.equal(state.begins, 1, "begin count");
  assert.equal(state.commits, 1, "commit count");
  assert.deepEqual(state.seenSizes, [UPLOAD_SLICE, UPLOAD_SLICE, size - 2 * UPLOAD_SLICE]);
  assert.equal(progress.at(-1), 1, "progress should reach 1");

  console.log(
    `ok - ${state.puts} requests, ${(size / 1024 / 1024).toFixed(0)} MB byte-exact, ` +
      `progress ${progress.map((value) => value.toFixed(2)).join(" > ")}`,
  );
} finally {
  server.closeAllConnections?.();
  server.close();
  fs.rmSync(state.temp, { force: true });
}
