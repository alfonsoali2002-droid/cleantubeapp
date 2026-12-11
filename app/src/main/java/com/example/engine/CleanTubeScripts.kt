package com.example.engine

import com.example.data.preferences.CleanTubeSettings
import com.example.data.preferences.QualityCap

object CleanTubeScripts {

    fun buildBootstrapScript(settings: CleanTubeSettings): String {
        val adBlock = settings.adBlockEnabled
        val forceSdr = settings.forceSdr
        val maxHeight = settings.qualityCap.maxHeight
        val allow60HighRes = settings.qualityCap.allow60FpsHighRes

        return """
            (function() {
                if (window.__cleanTubeInstalled) {
                    window.__cleanTubeConfig = {
                        adBlock: $adBlock,
                        forceSdr: $forceSdr,
                        maxHeight: $maxHeight,
                        allow60HighRes: $allow60HighRes
                    };
                    return;
                }
                window.__cleanTubeInstalled = true;
                window.__cleanTubeConfig = {
                    adBlock: $adBlock,
                    forceSdr: $forceSdr,
                    maxHeight: $maxHeight,
                    allow60HighRes: $allow60HighRes
                };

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

                // Quality Guard for Android 5-7 / weaker hardware
                if (window.MediaSource && MediaSource.isTypeSupported) {
                    var origSupported = MediaSource.isTypeSupported.bind(MediaSource);
                    MediaSource.isTypeSupported = function(mime) {
                        if (typeof mime === 'string') {
                            var cfg = window.__cleanTubeConfig;
                            if (!cfg.allow60HighRes && (mime.indexOf('framerate=60') !== -1 || mime.indexOf('height=2160') !== -1 || mime.indexOf('height=1440') !== -1)) {
                                return false;
                            }
                            if (cfg.maxHeight <= 720 && mime.indexOf('height=1080') !== -1) {
                                return false;
                            }
                        }
                        return origSupported(mime);
                    };
                }

                // Inject CSS to hide ad overlays and promoted feed tiles
                var style = document.createElement('style');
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
                ].join(',') + ' { display: none !important; opacity: 0 !important; pointer-events: none !important; }';
                (document.head || document.documentElement).appendChild(style);

                // Periodic ad skipper & playback telemetry loop
                var lastReportedSec = -1;
                var lastVideoId = '';
                var lastEndedId = '';
                setInterval(function() {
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
                        var m = url.match(/[?&]v=([a-zA-Z0-9_-]{11})/);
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
                        }
                    } catch (_) {}
                }, 1000);
            })();
        """.trimIndent()
    }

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
