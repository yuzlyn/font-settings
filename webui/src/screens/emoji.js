/**
 * Emoji settings: system default or a font the user uploads.
 *
 * The module no longer ships emoji packs, so this screen is deliberately
 * small: a switch, an upload button and a preview. Uploading reuses the normal
 * font pipeline — `setEmoji("custom")` opens the picker, stores the file in the
 * module data dir and switches the mode over.
 */

import { t } from "../i18n.js";
import { formatBytes } from "../module-api.js";
import { createSwitch, el, escapeHtml, icon, wireAppBarScroll } from "../ui.js";

/** A stable fallback when the module has not reported its status yet. */
function emojiState(state) {
  return state?.status?.emoji ?? {
    mode: "default",
    target: "",
    customSize: 0,
    customName: "",
  };
}

function describe(emoji) {
  if (emoji.mode === "custom") {
    return emoji.customSize > 0
      ? `${emoji.customName || t("emojiCustomName")} · ${formatBytes(emoji.customSize)}`
      : t("emojiCustomEmpty");
  }
  return t("emojiDefaultDetail");
}

export function buildEmojiScreen(ctx) {
  const screen = el(`<section class="screen" data-screen="emoji">
    <header class="app-bar">
      <button class="icon-btn" type="button" data-back aria-label="${escapeHtml(t("appTitle"))}">
        ${icon("arrow_back")}
      </button>
      <h1 class="app-bar-title">${escapeHtml(t("emojiTitle"))}</h1>
    </header>

    <div class="screen-content">
      <div class="hero">
        <p class="hero-sub t-body">${escapeHtml(t("emojiScreenHint"))}</p>
      </div>

      <section class="card" data-tone="container">
        <div class="card-head">
          <div class="card-copy">
            <h3 class="card-title t-title">${escapeHtml(t("emojiOverride"))}</h3>
            <span class="t-support" data-state></span>
          </div>
          <span data-enable></span>
        </div>
        <button class="btn" type="button" data-variant="tonal" data-upload>
          ${icon("upload_file")}<span>${escapeHtml(t("emojiUpload"))}</span>
        </button>
        <p class="t-support" data-note>${escapeHtml(t("emojiBundledRemoved"))}</p>
      </section>

      <section class="card" data-tone="container">
        <div class="preview-canvas">
          <div class="preview-sample" aria-hidden="true">😀 🎉 🚀 ❤️ ✨</div>
        </div>
        <div class="card-copy">
          <h3 class="card-title t-title">${escapeHtml(t("emojiPreview"))}</h3>
          <span class="t-support" data-target></span>
        </div>
      </section>
    </div>
  </section>`);

  screen.querySelector("[data-back]").addEventListener("click", () => ctx.actions.back());

  const switchEl = createSwitch({
    selected: false,
    ariaLabel: t("emojiEnableAria"),
    // Turning the switch on with no file yet opens the picker; if the user
    // cancels, the incoming status still says "default" and the switch snaps
    // back on the next update().
    onChange: (selected) => ctx.actions.setEmoji(selected ? "custom" : "default"),
  });
  screen.querySelector("[data-enable]").append(switchEl);

  const uploadButton = screen.querySelector("[data-upload]");
  const stateHost = screen.querySelector("[data-state]");
  const targetHost = screen.querySelector("[data-target]");

  uploadButton.addEventListener("click", () => {
    if (!uploadButton.disabled) ctx.actions.setEmoji("custom");
  });

  function render(next) {
    switchEl.selected = next.mode === "custom";
    stateHost.textContent = describe(next);
    targetHost.textContent = next.target
      ? t("emojiTarget", { target: next.target })
      : t("emojiTargetUnknown");
  }

  let signature = null;
  screen.update = (nextState) => {
    const next = emojiState(nextState);
    const busy = Boolean(nextState.busy);
    switchEl.disabled = busy;
    uploadButton.disabled = busy;

    const sig = `${next.mode}|${next.target}|${next.customSize}|${next.customName}`;
    if (sig === signature) return;
    signature = sig;
    render(next);
  };

  screen.update(ctx.state);
  wireAppBarScroll(screen);
  return screen;
}
