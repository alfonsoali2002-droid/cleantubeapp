package com.example.engine

import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.QualityCap

object CleanTubeScripts {

    fun buildBootstrapScript(settings: CleanTubeSettings): String {
        val adBlock = settings.adBlockEnabled
        val forceSdr = settings.forceSdr
        val maxHeight = settings.qualityCap.maxHeight.coerceAtMost(1080)
        val allow60HighRes = settings.qualityCap.allow60FpsHighRes
        val forceHeight = settings.qualityCap.forceHeight?.toString() ?: "null"
        val ytQualityToken = settings.qualityCap.ytQualityToken?.let { "'$it'" } ?: "null"
        val aspectRatio = settings.aspectRatio.cssMode
        val hiddenSidebarJson = settings.hiddenSidebarItems.joinToString(
            prefix = "[",
            postfix = "]"
        ) { "'${it.key}'" }

        return """
            (function() {
                window.__cleanTubeConfig = {
                    adBlock: $adBlock,
                    forceSdr: $forceSdr,
                    maxHeight: $maxHeight,
                    allow60HighRes: $allow60HighRes,
                    forceHeight: $forceHeight,
                    ytQualityToken: $ytQualityToken,
                    aspectRatio: '$aspectRatio',
                    hiddenSidebarKeys: $hiddenSidebarJson,
                    lastAppliedQualityToken: null
                };
                if (window.__cleanTubeInstalled) {
                    if (window.__cleanTubeApplyAll) window.__cleanTubeApplyAll();
                    return;
                }
                window.__cleanTubeInstalled = true;

                function notifyAdBlocked(count) {
                    try {
                        if (window.CleanTubeBridge && window.CleanTubeBridge.onAdBlocked) {
                            window.CleanTubeBridge.onAdBlocked(count || 1);
                        }
                    } catch (_) {}
                }

                function stripAdsFromObject(obj) {
                    if (!obj || typeof obj !== 'object' || !window.__cleanTubeConfig.adBlock) return obj;
                    var removed = 0;
                    var adKeys = ['adPlacements', 'playerAds', 'adSlots', 'adBreakHeartbeatParams'];
                    for (var i = 0; i < adKeys.length; i++) {
                        if (adKeys[i] in obj) {
                            delete obj[adKeys[i]];
                            removed++;
                        }
                    }
                    if (Array.isArray(obj.contents)) {
                        var before = obj.contents.length;
                        obj.contents = obj.contents.filter(function(item) {
                            if (!item || typeof item !== 'object') return true;
                            var json = '';
                            try { json = JSON.stringify(item).slice(0, 400); } catch (_) {}
                            return !(
                                'adSlotRenderer' in item ||
                                'promotedSparklesWebRenderer' in item ||
                                'promotedVideoRenderer' in item ||
                                json.indexOf('adSlotRenderer') !== -1
                            );
                        });
                        if (obj.contents.length < before) {
                            removed += (before - obj.contents.length);
                        }
                    }
                    if (removed > 0) notifyAdBlocked(removed);
                    return obj;
                }

                // Patch JSON.parse to strip YouTube player ad configs cleanly
                var origParse = JSON.parse;
                JSON.parse = function(text, reviver) {
                    var parsed = origParse.call(this, text, reviver);
                    try {
                        if (window.__cleanTubeConfig.adBlock && parsed && typeof parsed === 'object') {
                            if ('adPlacements' in parsed || 'playerAds' in parsed || 'adSlots' in parsed) {
                                stripAdsFromObject(parsed);
                            }
                        }
                    } catch (_) {}
                    return parsed;
                };

                // Patch fetch Response.json
                if (window.Response && Response.prototype.json) {
                    var origRespJson = Response.prototype.json;
                    Response.prototype.json = function() {
                        return origRespJson.apply(this, arguments).then(function(data) {
                            return stripAdsFromObject(data);
                        });
                    };
                }

                // Prevent unnecessary Widevine/PlayReady DRM HAL probing on emulators and non-DRM Android 5+ devices
                try {
                    if (navigator.requestMediaKeySystemAccess) {
                        navigator.requestMediaKeySystemAccess = function() {
                            return Promise.reject(new DOMException('Protected media disabled', 'NotSupportedError'));
                        };
                    }
                    if (navigator.mediaCapabilities && navigator.mediaCapabilities.decodingInfo) {
                        var origDecodingInfo = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
                        navigator.mediaCapabilities.decodingInfo = function(config) {
                            if (config && config.keySystemConfiguration) {
                                var cleanCfg = Object.assign({}, config);
                                delete cleanCfg.keySystemConfiguration;
                                return origDecodingInfo(cleanCfg);
                            }
                            return origDecodingInfo(config);
                        };
                    }
                    if (window.__cleanTubeConfig.forceSdr && window.HTMLCanvasElement && HTMLCanvasElement.prototype.getContext) {
                        var origGetContext = HTMLCanvasElement.prototype.getContext;
                        HTMLCanvasElement.prototype.getContext = function(type) {
                            if (typeof type === 'string' && type.toLowerCase().indexOf('webgl') !== -1) {
                                return null;
                            }
                            return origGetContext.apply(this, arguments);
                        };
                    }
                } catch (_) {}

                // Force SDR playback if enabled (prevents HDR WebView stutters on older devices)
                if (window.matchMedia) {
                    var origMatchMedia = window.matchMedia.bind(window);
                    window.matchMedia = function(query) {
                        if (window.__cleanTubeConfig.forceSdr && typeof query === 'string') {
                            var q = query.toLowerCase();
                            if (q.indexOf('dynamic-range: high') !== -1 || q.indexOf('color-gamut: p3') !== -1 || q.indexOf('color-gamut: rec2020') !== -1) {
                                return {
                                    matches: false,
                                    media: query,
                                    onchange: null,
                                    addListener: function() {},
                                    removeListener: function() {},
                                    addEventListener: function() {},
                                    removeEventListener: function() {},
                                    dispatchEvent: function() { return false; }
                                };
                            }
                        }
                        return origMatchMedia(query);
                    };
                }

                // Quality Guard capped at 1080p max (excludes 1440p/4K/8K while keeping Auto ABR intact)
                if (window.MediaSource && MediaSource.isTypeSupported) {
                    var origSupported = MediaSource.isTypeSupported.bind(MediaSource);
                    MediaSource.isTypeSupported = function(mime) {
                        if (typeof mime === 'string') {
                            var cfg = window.__cleanTubeConfig;
                            var hMatch = mime.match(/height=(\d+)/i);
                            if (hMatch) {
                                var h = parseInt(hMatch[1], 10);
                                var cap = Math.min(cfg.maxHeight || 1080, 1080);
                                if (h > cap) return false;
                            }
                            if (mime.indexOf('height=2160') !== -1 || mime.indexOf('height=1440') !== -1 || mime.indexOf('height=4320') !== -1) {
                                return false;
                            }
                            if (!cfg.allow60HighRes && mime.indexOf('framerate=60') !== -1 && (cfg.maxHeight || 1080) <= 480) {
                                return false;
                            }
                        }
                        return origSupported(mime);
                    };
                }

                // Inject CSS to hide ad overlays, promoted feed tiles, and strip dark/black backdrops behind video titles
                var style = document.getElementById('cleantube-ad-css');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'cleantube-ad-css';
                    style.textContent = [
                        'ytd-ad-slot-renderer',
                        'ytm-promoted-sparkles-web-renderer',
                        'ytm-promoted-video-renderer',
                        'ytlr-ad-slot-renderer',
                        '.ytp-ad-overlay-container',
                        '.ytp-ad-image-overlay',
                        '.ytp-ad-text-overlay',
                        '#player-ads',
                        '.ad-interrupting .ytp-ad-module'
                    ].join(',') + ' { display: none !important; opacity: 0 !important; pointer-events: none !important; } ' +
                    [
                        '.ytp-gradient-top',
                        '.ytp-gradient-bottom',
                        '.ytp-chrome-top',
                        '.ytp-title',
                        '.ytp-title-text',
                        '.ytp-title-link',
                        '.ytp-title-channel',
                        'ytlr-tile-renderer .ytlr-tile-metadata',
                        'ytlr-metadata-overlay-renderer',
                        '.ytlr-overlay-metadata',
                        '.ytlr-player-overlay-top',
                        '.ytlr-watch-metadata-renderer',
                        '.ytlr-video-title',
                        'ytlr-compact-video-renderer [class*="metadata"]',
                        '[class*="title-container"]',
                        '[class*="scrim"]',
                        '[class*="gradient-top"]',
                        '[class*="gradient-bottom"]',
                        'ytm-video-with-context-renderer .media-item-metadata',
                        'ytm-compact-video-renderer .compact-media-item-metadata',
                        '.slim-video-information-header',
                        '.player-controls-top',
                        '.video-title-wrapper'
                    ].join(',') + ' { background: transparent !important; background-color: transparent !important; background-image: none !important; box-shadow: none !important; } ' +
                    '.ytp-title-text, .ytlr-video-title { text-shadow: 0 1px 3px rgba(0,0,0,0.65) !important; } ' +
                    '[data-cleantube-hidden="1"] { display: none !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }

                function matchSidebarKey(el) {
                    var label = ((el.getAttribute('aria-label') || '') + ' ' + (el.textContent || '')).trim().toLowerCase();
                    var href = (el.getAttribute('href') || '').toLowerCase();
                    var a = el.querySelector ? el.querySelector('a[href]') : null;
                    if (a && a.getAttribute) {
                        href = href + ' ' + (a.getAttribute('href') || '').toLowerCase();
                    }
                    if (label === 'home' || href === '/' || href.endsWith('/tv#/') || href.endsWith('/tv')) return 'home';
                    if (label === 'shorts' || href.indexOf('/shorts') !== -1) return 'shorts';
                    if (label === 'subscriptions' || href.indexOf('/subscriptions') !== -1) return 'subscriptions';
                    if (label === 'history' || href.indexOf('/history') !== -1) return 'history';
                    if (label === 'playlists' || href.indexOf('/playlists') !== -1) return 'playlists';
                    if (label === 'watch later' || href.indexOf('list=wl') !== -1) return 'watch_later';
                    if (label === 'liked videos' || href.indexOf('list=ll') !== -1) return 'liked_videos';
                    if (label === 'explore' || label === 'trending' || href.indexOf('/explore') !== -1 || href.indexOf('/trending') !== -1) return 'explore';
                    return null;
                }

                function applySidebarVisibility() {
                    try {
                        var hidden = (window.__cleanTubeConfig && window.__cleanTubeConfig.hiddenSidebarKeys) || [];
                        var selectors = [
                            'ytlr-guide-entry-renderer',
                            'ytlr-pivot-bar-item-renderer',
                            'ytd-guide-entry-renderer',
                            'ytd-mini-guide-entry-renderer',
                            'ytm-guide-entry-renderer',
                            'ytm-pivot-bar-item-renderer',
                            '[role="navigation"] [role="tab"]',
                            '[role="navigation"] a'
                        ];
                        var items = document.querySelectorAll(selectors.join(','));
                        for (var i = 0; i < items.length; i++) {
                            var el = items[i];
                            var key = matchSidebarKey(el);
                            if (key && hidden.indexOf(key) !== -1) {
                                el.setAttribute('data-cleantube-hidden', '1');
                            } else if (el.getAttribute('data-cleantube-hidden') === '1') {
                                el.removeAttribute('data-cleantube-hidden');
                            }
                        }
                    } catch (_) {}
                }

                function applyQualityControl() {
                    try {
                        var cfg = window.__cleanTubeConfig || {};
                        var maxH = Math.min(cfg.maxHeight || 1080, 1080);
                        // Hide resolutions > 1080p (1440p, 4K, 8K) in YouTube player quality menus
                        var menuItems = document.querySelectorAll('.ytp-quality-menu .ytp-menuitem, [role="menuitem"], .ytlr-quality-menu-item');
                        for (var i = 0; i < menuItems.length; i++) {
                            var txt = (menuItems[i].textContent || '').toLowerCase();
                            if (txt.indexOf('1440p') !== -1 || txt.indexOf('2160p') !== -1 || txt.indexOf('4320p') !== -1 || txt.indexOf('4k') !== -1 || txt.indexOf('8k') !== -1 ||
                                (maxH < 1080 && txt.indexOf('1080p') !== -1) ||
                                (maxH < 720 && txt.indexOf('720p') !== -1) ||
                                (maxH < 480 && txt.indexOf('480p') !== -1)) {
                                menuItems[i].style.display = 'none';
                            } else if (txt.indexOf('p') !== -1 && menuItems[i].style.display === 'none') {
                                menuItems[i].style.display = '';
                            }
                        }
                        // Only force a specific resolution if user chose one; keep Auto dynamic by default
                        var player = document.getElementById('movie_player');
                        if (player && cfg.ytQualityToken && cfg.lastAppliedQualityToken !== cfg.ytQualityToken) {
                            cfg.lastAppliedQualityToken = cfg.ytQualityToken;
                            if (typeof player.setPlaybackQualityRange === 'function') {
                                player.setPlaybackQualityRange(cfg.ytQualityToken, cfg.ytQualityToken);
                            }
                            if (typeof player.setPlaybackQuality === 'function') {
                                player.setPlaybackQuality(cfg.ytQualityToken);
                            }
                        }
                    } catch (_) {}
                }

                function applyAspectRatio() {
                    try {
                        var mode = (window.__cleanTubeConfig && window.__cleanTubeConfig.aspectRatio) || 'fit';
                        var styleEl = document.getElementById('cleantube-aspect-css');
                        if (!styleEl) {
                            styleEl = document.createElement('style');
                            styleEl.id = 'cleantube-aspect-css';
                            (document.head || document.documentElement).appendChild(styleEl);
                        }
                        if (mode === 'fit') {
                            styleEl.textContent = '';
                            return;
                        }
                        var cw = window.innerWidth || document.documentElement.clientWidth || 1280;
                        var ch = window.innerHeight || document.documentElement.clientHeight || 720;
                        var playerEl = document.querySelector('#movie_player, .html5-video-player');
                        if (playerEl && playerEl.clientWidth > 0 && playerEl.clientHeight > 0) {
                            cw = playerEl.clientWidth;
                            ch = playerEl.clientHeight;
                        }
                        if (mode === 'fill') {
                            styleEl.textContent =
                                '.html5-video-container { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; } ' +
                                'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; object-fit: fill !important; max-width: none !important; max-height: none !important; transform: none !important; }';
                        } else if (mode === 'zoom') {
                            styleEl.textContent =
                                '.html5-video-container { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; } ' +
                                'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; object-fit: cover !important; max-width: none !important; max-height: none !important; transform: none !important; }';
                        } else if (mode === '16_9' || mode === '4_3') {
                            var ratio = (mode === '16_9') ? (16 / 9) : (4 / 3);
                            var targetW = cw;
                            var targetH = Math.round(cw / ratio);
                            if (targetH > ch) {
                                targetH = ch;
                                targetW = Math.round(ch * ratio);
                            }
                            var leftPx = Math.max(0, Math.round((cw - targetW) / 2));
                            var topPx = Math.max(0, Math.round((ch - targetH) / 2));
                            styleEl.textContent =
                                '.html5-video-container { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; } ' +
                                'video, video.html5-main-video { width: ' + targetW + 'px !important; height: ' + targetH + 'px !important; left: ' + leftPx + 'px !important; top: ' + topPx + 'px !important; object-fit: fill !important; max-width: none !important; max-height: none !important; transform: none !important; }';
                        }
                    } catch (_) {}
                }

                window.__cleanTubeApplyAll = function() {
                    applySidebarVisibility();
                    applyQualityControl();
                    applyAspectRatio();
                };
                window.addEventListener('resize', applyAspectRatio);
                window.__cleanTubeApplyAll();

                // Periodic ad skipper, UI cleanup, and playback telemetry loop
                var lastReportedSec = -1;
                var lastVideoId = '';
                var lastEndedId = '';
                setInterval(function() {
                    window.__cleanTubeApplyAll();

                    if (window.__cleanTubeConfig.adBlock) {
                        var skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, [class*="skip-ad"]');
                        if (skipBtn) {
                            skipBtn.click();
                            notifyAdBlocked(1);
                        }
                        var adShowing = document.querySelector('.ad-showing, .ad-interrupting');
                        var v = document.querySelector('video');
                        if (adShowing && v && isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.3) {
                            v.muted = true;
                            v.currentTime = v.duration - 0.1;
                            notifyAdBlocked(1);
                        }
                    }

                    // Extract current video metadata & progress
                    try {
                        var video = document.querySelector('video');
                        var url = window.location.href;
                        var m = url.match(/[?&]v=([a-zA-Z0-9_-]{11})/) || url.match(/\/shorts\/([a-zA-Z0-9_-]{11})/);
                        var vid = m ? m[1] : '';
                        if (video && vid) {
                            var cur = Math.floor(video.currentTime || 0);
                            var dur = Math.floor(isFinite(video.duration) ? video.duration : 0);
                            var titleEl = document.querySelector('h1.ytd-watch-metadata, .slim-video-information-title, .ytlr-video-title, [class*="video-title"], title');
                            var title = titleEl ? (titleEl.textContent || document.title || '').replace(' - YouTube', '').trim() : '';
                            var chanEl = document.querySelector('#channel-name a, .slim-owner-icon-and-title, .ytlr-channel-name, [class*="channel-name"]');
                            var chan = chanEl ? (chanEl.textContent || '').trim() : '';
                            if (vid !== lastVideoId || Math.abs(cur - lastReportedSec) >= 3 || video.ended) {
                                lastVideoId = vid;
                                lastReportedSec = cur;
                                if (window.CleanTubeBridge && window.CleanTubeBridge.onPlaybackState) {
                                    window.CleanTubeBridge.onPlaybackState(
                                        vid,
                                        title,
                                        chan,
                                        cur,
                                        dur,
                                        !video.paused,
                                        !!video.ended
                                    );
                                }
                            }
                            if (video.ended && lastEndedId !== vid) {
                                lastEndedId = vid;
                                if (window.CleanTubeBridge && window.CleanTubeBridge.onVideoEnded) {
                                    window.CleanTubeBridge.onVideoEnded(vid);
                                }
                            }
                        } else if (!vid && lastVideoId) {
                            lastVideoId = '';
                            lastReportedSec = -1;
                            if (window.CleanTubeBridge && window.CleanTubeBridge.onPlaybackState) {
                                window.CleanTubeBridge.onPlaybackState('', '', '', 0, 0, false, false);
                            }
                        }
                    } catch (_) {}
                }, 1000);
            })();
        """.trimIndent()
    }

    fun pauseAndExitPlaybackScript(): String = """
        (function() {
            try {
                var v = document.querySelector('video');
                if (v) { v.pause(); }
                if (document.activeElement && document.activeElement.blur) {
                    document.activeElement.blur();
                }
            } catch (_) {}
        })();
    """.trimIndent()

    fun blurSidebarAndFocusContentScript(): String = """
        (function() {
            try {
                var active = document.activeElement;
                if (active && active.closest && active.closest('ytlr-guide-section-renderer, ytlr-pivot-bar-renderer, [role="navigation"]')) {
                    if (active.blur) active.blur();
                }
                var main = document.querySelector('ytlr-browse-renderer, ytlr-tv-browse-renderer, #contents, main');
                if (main && typeof main.focus === 'function') {
                    main.focus();
                }
            } catch (_) {}
        })();
    """.trimIndent()

    fun togglePlayPauseScript(): String = """
        (function() {
            var v = document.querySelector('video');
            if (!v) return;
            if (v.paused) { v.play(); } else { v.pause(); }
        })();
    """.trimIndent()

    fun seekBySecondsScript(deltaSeconds: Int): String = """
        (function() {
            var v = document.querySelector('video');
            if (!v) return;
            var target = Math.max(0, (v.currentTime || 0) + ($deltaSeconds));
            if (isFinite(v.duration)) target = Math.min(v.duration, target);
            v.currentTime = target;
        })();
    """.trimIndent()

    fun seekToSecondsScript(seconds: Double): String = """
        (function() {
            var v = document.querySelector('video');
            if (!v) return;
            v.currentTime = $seconds;
        })();
    """.trimIndent()

    fun toggleMuteScript(): String = """
        (function() {
            var v = document.querySelector('video');
            if (!v) return;
            v.muted = !v.muted;
        })();
    """.trimIndent()

    fun dispatchRemoteKeyScript(keyCode: Int, keyName: String): String = """
        (function() {
            var target = document.activeElement || document.body || document;
            ['keydown', 'keyup'].forEach(function(type) {
                var evt = new KeyboardEvent(type, {
                    key: '$keyName',
                    code: '$keyName',
                    keyCode: $keyCode,
                    which: $keyCode,
                    bubbles: true,
                    cancelable: true
                });
                target.dispatchEvent(evt);
            });
        })();
    """.trimIndent()
}
