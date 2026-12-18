const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const isolation = require('../android/app/src/main/assets/font-isolation.js');
const script = fs.readFileSync(path.join(__dirname, '../android/app/src/main/assets/prepare.js'), 'utf8');

function prepare(source, role) {
  const chunks = [];
  let cursor = 0, result;
  const FontIO = {
    length: () => source.length,
    read() {
      const part = source.subarray(cursor, cursor + 98304);
      cursor += part.length;
      return part.toString('base64');
    },
    write(text) { chunks.push(Buffer.from(text, 'base64')); },
    finish(size, variable, error) { result = { size, variable, error }; },
  };
  vm.runInNewContext(script + '\nprepare(role, "zh-TW")', {
    role, FontIO, FontRoleIsolation: isolation, atob, btoa, Uint8Array,
  });
  return { ...result, bytes: Buffer.concat(chunks) };
}

for (const role of ['chinese', 'western', 'emoji']) {
  const name = role === 'chinese' ? 'Chinese' : 'Western';
  const source = fs.readFileSync(path.join(__dirname, `../font-settings/system/fonts/FontSetting${name}.ttf`));
  const output = prepare(source, role);
  assert.equal(output.error, '');
  assert.equal(output.size, output.bytes.length);
  assert.equal(output.variable, true);
  const expected = role === 'emoji' ? source : isolation.isolateFont(new Uint8Array(source), role);
  assert.ok(output.bytes.equals(expected));
  assert.ok(prepare(source.subarray(0, 100), role).error);
}
const latin = fs.readFileSync(path.join(__dirname, '../font-settings/system/fonts/FontSettingWestern.ttf'));
assert.match(prepare(latin, 'chinese').error, /no_han/);
const cjk = fs.readFileSync(path.join(__dirname, '../font-settings/system/fonts/FontSettingChinese.ttf'));
assert.match(prepare(cjk, 'western').error, /no_latin/);
console.log('Android font preparation passed');
