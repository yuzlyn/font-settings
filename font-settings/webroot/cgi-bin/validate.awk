# Whitelist for the module's local WebUI CGI.
#
# The server has to run shell commands as root, and it listens on loopback, so
# any app on the device can POST to it. Rather than executing whatever arrives,
# this file accepts only the exact command shapes the WebUI actually sends:
# every variable part is constrained to a character class that cannot carry a
# shell metacharacter, so an accepted line cannot chain another command.
#
# Prints OK or DENY on stdout.

BEGIN {
  D = "/data/adb/modules(_update)?/[A-Za-z0-9._-]+"
  ARG = "[A-Za-z0-9._/+=@-]+"
}

{ cmd = (NR == 1) ? $0 : cmd "\n" $0 }

END {
  if (length(cmd) == 0 || index(cmd, "\n") > 0) { print "DENY"; exit }

  # Fixed one-liners.
  if (cmd == "svc power reboot") { print "OK"; exit }
  if (cmd == "command -v gzip >/dev/null 2>&1 && echo ok") { print "OK"; exit }
  if (cmd == "settings get secure theme_customization_overlay_packages") { print "OK"; exit }

  # Module version, for the about screen.
  if (cmd ~ ("^grep '\\^version=' '" D "/module\\.prop'$")) { print "OK"; exit }

  # Module directory probe (either layout, same shape).
  if (cmd ~ ("^if \\[ -x '" D "/tools/fontctl\\.sh' \\]; then echo update; elif \\[ -x '" D "/tools/fontctl\\.sh' \\]; then echo active; else echo active; fi$")) {
    print "OK"; exit
  }

  # Permission self-heal. Every quoted path has to live under one module root,
  # and only the scripts the WebUI actually needs are accepted.
  if (cmd ~ "^chmod 0755 ('[^']+' )+2>/dev/null; echo ok$") {
    n = split(cmd, quoted, "'")
    if (n != 7 && n != 9 && n != 11) { print "DENY"; exit }
    root = quoted[2]
    sub(/\/tools\/fontctl\.sh$/, "", root)
    if (root !~ ("^" D "$")) { print "DENY"; exit }
    ok = (quoted[2] == root "/tools/fontctl.sh") && (quoted[4] == root "/tools/fontconfig.sh")
    for (i = 6; i < n; i += 2) {
      entry = quoted[i]
      if (entry != root "/webroot/cgi-bin/exec" && entry != root "/webroot/cgi-bin/put" && entry != root "/webroot/cgi-bin/ping") ok = 0
    }
    if (ok) { print "OK"; exit }
    print "DENY"; exit
  }

  # ---- read a device file in chunks -------------------------------------
  if (cmd ~ "^if \\[ -f '[^']+' \\]; then stat -c %s '[^']+'; else echo missing; fi$") {
    split(cmd, part, "'")
    if (part[2] == part[4] && safePath(part[2])) { print "OK"; exit }
    print "DENY"; exit
  }
  if (cmd ~ "^dd if='[^']+' bs=[0-9]+ skip=[0-9]+ count=1 2>/dev/null \\| base64$") {
    split(cmd, part, "'")
    if (safePath(part[2])) { print "OK"; exit }
    print "DENY"; exit
  }

  # ---- upload chunk: base64 payload appended to the module's temp file ---
  if (cmd ~ "^printf '%s' '[A-Za-z0-9+/=]+' \\| base64 -d( \\| gzip -dc)? >> '[^']+' && echo ok$") {
    split(cmd, part, "'")
    if (index(part[6], "..") == 0 && part[6] ~ ("^" D "/data/\\.[a-z]+\\.upload$")) {
      print "OK"; exit
    }
    print "DENY"; exit
  }

  # ---- module CLI --------------------------------------------------------
  if (cmd ~ ("^" D "/tools/fontctl\\.sh (status|begin|commit|replace|remove|reorder|abort|weight-set|western-size|fallback-set|emoji-set)( " ARG ")*$")) {
    print "OK"; exit
  }
  if (cmd ~ ("^" D "/tools/fontconfig\\.sh (prepare|apply|capture|status)$")) {
    print "OK"; exit
  }

  print "DENY"
}

# Only user storage, the module tree and the font directories can be read.
# Without this the endpoint would happily return /data/adb/ksu/.allowlist.
function safePath(path) {
  if (path !~ /^\/[A-Za-z0-9._\/@+-]+$/) return 0
  if (index(path, "..") > 0) return 0
  if (path ~ /^\/(sdcard|storage|data\/local\/tmp|data\/fonts|system\/fonts|system_ext\/fonts|product\/fonts|odm\/fonts)\//) return 1
  if (path ~ /^\/data\/adb\/modules(_update)?\//) return 1
  return 0
}
