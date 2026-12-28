(function () {
  "use strict";

  var STORAGE_KEY = "apexblitz_site_lang";
  var BANNER_DISMISSED_KEY = "apexblitz_site_lang_dismissed";

  function applyLanguage(lang) {
    var active = lang === "fr" ? "fr" : "en";
    document.documentElement.setAttribute("lang", active);

    var nodes = document.querySelectorAll("[data-en]");
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var text = active === "fr" ? el.getAttribute("data-fr") : el.getAttribute("data-en");
      if (text !== null) {
        el.textContent = text;
      }
    }

    var toggle = document.getElementById("lang-toggle");
    if (toggle) {
      toggle.textContent = active === "fr" ? "English" : "Français";
      toggle.setAttribute("aria-label", active === "fr" ? "Switch to English" : "Passer en français");
    }

    try {
      localStorage.setItem(STORAGE_KEY, active);
    } catch (_) {}
  }

  function init() {
    var saved = null;
    var dismissed = false;
    try {
      saved = localStorage.getItem(STORAGE_KEY);
      dismissed = localStorage.getItem(BANNER_DISMISSED_KEY) === "1";
    } catch (_) {}

    // Default strictly to English; offer French translation banner.
    var initial = saved === "fr" ? "fr" : "en";
    applyLanguage(initial);

    var banner = document.getElementById("lang-banner");
    var acceptFr = document.getElementById("lang-accept-fr");
    var keepEn = document.getElementById("lang-keep-en");
    var toggle = document.getElementById("lang-toggle");

    if (banner && !saved && !dismissed) {
      banner.hidden = false;
    }

    if (acceptFr) {
      acceptFr.addEventListener("click", function () {
        applyLanguage("fr");
        if (banner) banner.hidden = true;
        try { localStorage.setItem(BANNER_DISMISSED_KEY, "1"); } catch (_) {}
      });
    }

    if (keepEn) {
      keepEn.addEventListener("click", function () {
        applyLanguage("en");
        if (banner) banner.hidden = true;
        try { localStorage.setItem(BANNER_DISMISSED_KEY, "1"); } catch (_) {}
      });
    }

    if (toggle) {
      toggle.addEventListener("click", function () {
        var current = document.documentElement.getAttribute("lang") === "fr" ? "fr" : "en";
        applyLanguage(current === "fr" ? "en" : "fr");
        if (banner) banner.hidden = true;
        try { localStorage.setItem(BANNER_DISMISSED_KEY, "1"); } catch (_) {}
      });
    }
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
