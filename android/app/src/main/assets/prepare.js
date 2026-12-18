// No document UI, network access or shell bridge. Only the selected font crosses this boundary.
function prepare(role, language) {
  try {
    const source = new Uint8Array(FontIO.length());
    for (let i = 0; i < source.length;) {
      const part = atob(FontIO.read());
      if (!part.length) throw Error('short_read');
      for (let j = 0; j < part.length; j++) source[i++] = part.charCodeAt(j);
    }
    const bytes = role === 'emoji' ? source : FontRoleIsolation.isolateFont(source, role, { language });
    const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.length);
    const count = view.getUint16(4);
    if (![0x10000, 0x4f54544f, 0x74727565, 0x74797031].includes(view.getUint32(0)) || !count || count > 512)
      throw Error('invalid_sfnt');
    let variable = false, cmap = null, head = false, glyphCount = 0;
    for (let i = 0; i < count; i++) {
      const pos = 12 + i * 16, offset = view.getUint32(pos + 8), size = view.getUint32(pos + 12);
      if (offset + size > bytes.length) throw Error('invalid_table');
      const tag = view.getUint32(pos);
      if (tag === 0x636d6170 && size >= 4) cmap = new DataView(view.buffer, view.byteOffset + offset, size);
      if (tag === 0x6d617870 && size >= 6) glyphCount = view.getUint16(offset + 4);
      if (tag === 0x68656164 && size >= 54) head = true;
      if (tag !== 0x66766172 || size < 16) continue;
      const start = view.getUint16(offset + 4), axes = view.getUint16(offset + 8), step = view.getUint16(offset + 10);
      if (step < 20 || start + step * axes > size) throw Error('invalid_fvar');
      for (let j = 0; j < axes; j++) {
        if (view.getUint32(offset + start + step * j) === 0x77676874) variable = true;
      }
    }
    if (!head || !cmap || !glyphCount) throw Error('invalid_font');
    if (role !== 'emoji' && !FontRoleIsolation.hasRoleGlyph(cmap, role, glyphCount))
      throw Error(role === 'chinese' ? 'no_han' : 'no_latin');
    for (let i = 0; i < bytes.length; i += 24576) {
      FontIO.write(btoa(String.fromCharCode.apply(null, bytes.subarray(i, i + 24576))));
    }
    FontIO.finish(bytes.length, variable, '');
  } catch (error) {
    FontIO.finish(0, false, String(error));
  }
}
