function attribute(tag, name,    pattern, value) {
  pattern = name "=\"[^\"]*\""
  if (!match(tag, pattern)) return ""
  value = substr(tag, RSTART + length(name) + 2, RLENGTH - length(name) - 3)
  return value
}

function strip_name(tag) {
  gsub(/[[:space:]]+name="[^"]*"/, "", tag)
  return tag
}

function family_role(header, block,    name, lang, normalized) {
  name = tolower(attribute(header, "name"))
  lang = tolower(attribute(header, "lang"))
  normalized = "," lang ","
  gsub(/[[:space:]_]+/, "-", normalized)

  # Android 17 (ColorOS 17) keeps the AOSP families plus a named "roboto"
  # family in font_fallback.xml, which apps still request directly.
  if (name == "sans-serif" || name == "sys-sans-en" || name == "op-sans-en" || name == "roboto") {
    return "western"
  }
  if (normalized ~ /[,;-](zh|yue)(-|[,;])/) {
    return "chinese"
  }
  if (allow_unnamed == 1 && unnamed_default == 0 && name == "" && lang == "" &&
      block ~ /\.(ttf|otf|ttc)/ && block !~ /[Ee]moji|[Ss]ymbol|[Mm]ath/) {
    unnamed_default = 1
    return "western"
  }
  return ""
}

function emit_family(    header, block, role, indent, i, j, opening, weight,
                         nslot, f, nf, file, variable, s, line, hdr,
                         role_weight, role_list, shifted) {
  header = ""
  block = ""
  for (i = 1; i <= family_count; i++) {
    block = block " " active[i]
    if (header !~ />/) header = header " " active[i]
  }
  gsub(/[\r\n\t]+/, " ", header)
  sub(/^[[:space:]]*/, "", header)
  sub(/>.*/, ">", header)

  role = family_role(header, block)
  if (role == "") {
    for (i = 1; i <= family_count; i++) print family_lines[i]
    return
  }

  indent = family_lines[1]
  sub(/[^[:space:]].*$/, "", indent)

  nslot = 0
  i = 1
  while (i <= family_count) {
    if (active[i] ~ /<font([[:space:]>])/) {
      opening = active[i]
      j = i + 1
      while (j <= family_count && opening !~ />/) {
        opening = opening " " active[j]
        j++
      }
      gsub(/[\r\n\t]+/, " ", opening)
      sub(/^[[:space:]]*/, "", opening)
      sub(/>.*/, ">", opening)
      weight = attribute(opening, "weight")
      if (weight == "") weight = "400"
      nslot++
      slot_weight[nslot] = weight
      slot_style[nslot] = attribute(opening, "style")
      slot_fallback[nslot] = attribute(opening, "fallbackFor")
      while (i <= family_count && active[i] !~ /<\/font>/) i++
      i++
    } else {
      i++
    }
  }
  if (nslot == 0) {
    nslot = 1
    slot_weight[1] = "400"
    slot_style[1] = ""
    slot_fallback[1] = ""
  }

  # Android 17 describes the primary families with a single flexible <font>
  # (supportedAxes=...) instead of the 100-900 weight ladder. Rewriting such a
  # family would leave one weight slot, so bold/medium text would fall back to
  # synthetic bolding. Expand it to the standard 9 steps to keep full coverage.
  if (nslot == 1 && (slot_weight[1] == "" || slot_weight[1] == "400") &&
      slot_fallback[1] == "" && (slot_style[1] == "" || slot_style[1] == "normal")) {
    for (s = 1; s <= 9; s++) {
      slot_weight[s] = 100 * s
      slot_style[s] = "normal"
      slot_fallback[s] = ""
    }
    nslot = 9
  }

  if (role == "western") {
    role_list = western_list
    split(western_vars, vars, ",")
    role_weight = western_weight
  } else {
    role_list = chinese_list
    split(chinese_vars, vars, ",")
    role_weight = chinese_weight
  }

  # Empty chain for this role: every font was removed, so restore the system
  # default by emitting the original family verbatim (no FontSetting file is
  # referenced, nothing is counted as adapted).
  if (role_list == "") {
    for (i = 1; i <= family_count; i++) print family_lines[i]
    return
  }

  nf = split(role_list, files, ",")
  if (nf > max_fonts) nf = max_fonts

  for (f = 1; f <= nf; f++) {
    file = files[f]
    if (file == "") continue
    variable = vars[f]
    hdr = (f == 1) ? header : strip_name(header)
    print indent hdr
    for (s = 1; s <= nslot; s++) {
      line = indent "    <font"
      if (slot_weight[s] != "") line = line " weight=\"" slot_weight[s] "\""
      if (slot_style[s] != "") line = line " style=\"" slot_style[s] "\""
      if (slot_fallback[s] != "") line = line " fallbackFor=\"" slot_fallback[s] "\""
      if (role == "western" && f == 1 && western_size != "" && western_size != "100") {
        line = line " size=\"" western_size "\""
      }
      line = line ">"
      print line
      print indent "        " file
      if (variable == 1) {
        shifted = slot_weight[s]
        if (shifted !~ /^[0-9]+$/) shifted = 400
        shifted = shifted + (role_weight - 400)
        if (shifted < 100) shifted = 100
        if (shifted > 900) shifted = 900
        print indent "        <axis tag=\"wght\" stylevalue=\"" shifted "\"/>"
      }
      print indent "    </font>"
    }
    print indent "</family>"
  }

  if (fallback == 1) {
    for (i = 1; i <= family_count; i++) {
      line = family_lines[i]
      if (i == 1) gsub(/[[:space:]]+name="[^"]*"/, "", line)
      print line
    }
  }

  if (role == "western") western_fonts++
  else chinese_fonts++
}

BEGIN {
  in_family = 0
  family_count = 0
  western_fonts = 0
  chinese_fonts = 0
  unnamed_default = 0
  if (max_fonts == "") max_fonts = 8
  if (chinese_weight !~ /^[0-9]+$/) chinese_weight = 400
  if (chinese_weight < 100) chinese_weight = 100
  if (chinese_weight > 900) chinese_weight = 900
  if (western_weight !~ /^[0-9]+$/) western_weight = 400
  if (western_weight < 100) western_weight = 100
  if (western_weight > 900) western_weight = 900
}

{
  # ROMs often keep entire alternative family sets inside XML comments.
  # Keep the original text for output, but only scan active markup. Join
  # multiline comments so a boundary beside a real family stays balanced.
  scan = $0
  while ((start = index(scan, "<!--")) > 0) {
    tail = substr(scan, start + 4)
    while (!index(tail, "-->")) {
      if ((getline extra) <= 0) exit 1
      $0 = $0 "\n" extra
      tail = tail "\n" extra
    }
    scan = substr(scan, 1, start - 1) substr(tail, index(tail, "-->") + 3)
  }
  if (!in_family && scan ~ /<family([[:space:]>])/) {
    in_family = 1
    family_count = 0
  }

  if (in_family) {
    family_lines[++family_count] = $0
    active[family_count] = scan
    if (scan ~ /<\/family>/) {
      emit_family()
      delete active
      delete family_lines
      family_count = 0
      in_family = 0
    }
    next
  }

  print
}

END {
  if (in_family) {
    for (i = 1; i <= family_count; i++) print family_lines[i]
  }
  if (stats != "") print western_fonts " " chinese_fonts > stats
}
