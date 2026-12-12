package com.example.engine

import com.example.data.preferences.TvAspectRatio
import com.example.data.preferences.YourTubeTvSettings

/**
 * Strict ES5-only JavaScript helpers for Android 6.0 (API 23) System WebView compatibility.
 * Uses only `var` and `function()` declarations (no `let`/`const`, arrow functions, or template literals).
 */
object YourTubeTvScripts {

    fun buildRuntimePatchScript(settings: YourTubeTvSettings): String {
        val adEnabled = if (settings.adFilterEnabled) "true" else "false"
        val hideEndCards = if (!settings.showEndScreenCards) "true" else "false"
        val safeDecoder = if (settings.safeHardwareDecoder) "true" else "false"
        val aspectMode = when (settings.aspectRatio) {
            TvAspectRatio.FIT -> "fit"
            TvAspectRatio.FILL -> "fill"
            TvAspectRatio.ZOOM -> "zoom"
        }

        return """
            (function() {
              if (!window.__yourTubeState) {
                window.__yourTubeState = {
                  adFilter: $adEnabled,
                  hideEndCards: $hideEndCards,
                  safeDecoder: $safeDecoder,
                  aspectMode: '$aspectMode',
                  lastVideoId: '',
                  observerStarted: false
                };
              } else {
                window.__yourTubeState.adFilter = $adEnabled;
                window.__yourTubeState.hideEndCards = $hideEndCards;
                window.__yourTubeState.safeDecoder = $safeDecoder;
                window.__yourTubeState.aspectMode = '$aspectMode';
              }

              function ensureStyleElement() {
                var styleId = '__yourtube_tv_style';
                var el = document.getElementById(styleId);
                if (!el) {
                  el = document.createElement('style');
                  el.id = styleId;
                  (document.head || document.documentElement).appendChild(el);
                }
                var css = '';
                if (window.__yourTubeState.adFilter) {
                  css += 'ytlr-ad-overlay-renderer, ytlr-promoted-sparkles-web-renderer, ' +
                         '.ytp-ad-overlay-container, .ytp-ad-module, [ad-slot], ' +
                         'ytd-ad-slot-renderer { display: none !important; opacity: 0 !important; pointer-events: none !important; } ';
                }
                if (window.__yourTubeState.hideEndCards) {
                  css += '.ytp-ce-element, ytlr-endscreen-renderer { display: none !important; } ';
                }
                if (window.__yourTubeState.aspectMode === 'fill') {
                  css += 'video { object-fit: cover !important; width: 100vw !important; height: 100vh !important; } ';
                } else if (window.__yourTubeState.aspectMode === 'zoom') {
                  css += 'video { object-fit: cover !important; transform: scale(1.16) !important; transform-origin: center center !important; } ';
                } else {
                  css += 'video { object-fit: contain !important; transform: none !important; } ';
                }
                el.textContent = css;
              }

              function scanAndFilterAds() {
                if (!window.__yourTubeState.adFilter) return;
                var moviePlayer = document.getElementById('movie_player') || document.querySelector('.html5-video-player');
                var isAdPlaying = moviePlayer && (
                  moviePlayer.className.indexOf('ad-showing') !== -1 ||
                  moviePlayer.className.indexOf('ad-interrupting') !== -1
                );

                if (isAdPlaying) {
                  var skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, [data-ad-skip]');
                  if (skipBtn && typeof skipBtn.click === 'function') {
                    skipBtn.click();
                  }
                  var videos = document.getElementsByTagName('video');
                  for (var i = 0; i < videos.length; i++) {
                    var v = videos[i];
                    if (v && isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.25) {
                      v.muted = true;
                      v.currentTime = v.duration - 0.1;
                    }
                  }
                }
              }

              function notifyWatchState() {
                try {
                  var href = window.location.href || '';
                  var videoId = '';
                  var idx = href.indexOf('v=');
                  if (idx !== -1) {
                    videoId = href.substring(idx + 2).split('&')[0];
                  }
                  if (videoId !== window.__yourTubeState.lastVideoId) {
                    window.__yourTubeState.lastVideoId = videoId;
                    if (window.YourTubeBridge && typeof window.YourTubeBridge.onVideoChanged === 'function') {
                      window.YourTubeBridge.onVideoChanged(videoId);
                    }
                  }
                } catch (e) {}
              }

              ensureStyleElement();
              scanAndFilterAds();
              notifyWatchState();

              if (!window.__yourTubeState.observerStarted) {
                window.__yourTubeState.observerStarted = true;
                setInterval(function() {
                  scanAndFilterAds();
                  notifyWatchState();
                }, 700);
              }
            })();
        """.trimIndent()
    }

    fun pauseAndExitPlaybackScript(): String {
        return """
            (function() {
              try {
                var videos = document.getElementsByTagName('video');
                for (var i = 0; i < videos.length; i++) {
                  videos[i].pause();
                }
                if (window.history && window.history.length > 1 && window.location.href.indexOf('/watch') !== -1) {
                  window.history.back();
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun blurSidebarAndFocusContentScript(): String {
        return """
            (function() {
              try {
                var active = document.activeElement;
                if (active && active.closest && active.closest('ytlr-guide-renderer, [role="navigation"]')) {
                  active.blur();
                }
                var gridItem = document.querySelector('ytlr-tile-renderer, ytlr-grid-video-renderer, [tabindex="0"]');
                if (gridItem && typeof gridItem.focus === 'function') {
                  gridItem.focus();
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun buildEarlyEmeGuardScript(hasWidevineDrm: Boolean): String {
        if (hasWidevineDrm) return ""
        return """
            (function() {
              try {
                if (typeof navigator !== 'undefined' && navigator.requestMediaKeySystemAccess && !navigator.__yourTubeEmeGuarded) {
                  navigator.__yourTubeEmeGuarded = true;
                  navigator.requestMediaKeySystemAccess = function() {
                    if (typeof Promise !== 'undefined' && Promise.reject) {
                      var err = new Error('DRM not supported on this device');
                      err.name = 'NotSupportedError';
                      return Promise.reject(err);
                    }
                    throw new Error('DRM not supported on this device');
                  };
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
