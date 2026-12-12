package com.example.engine

import android.os.Build
import com.example.data.preferences.CleanTubeSettings

object CleanTubeScripts {

    fun buildBootstrapScript(settings: CleanTubeSettings): String {
        val adBlock = settings.adBlockEnabled
        val forceSdr = settings.forceSdr
        val maxHeight = settings.qualityCap.maxHeight.coerceAtMost(1080)
        val allow60HighRes = settings.qualityCap.allow60FpsHighRes
        val forceHeight = settings.qualityCap.forceHeight?.toString() ?: "null"
        val ytQualityToken = settings.qualityCap.ytQualityToken?.let { "'$it'" } ?: "null"
        val aspectRatio = settings.aspectRatio.cssMode
        val rememberAspectRatio = settings.rememberAspectRatio
        val showEndScreenCards = settings.showEndScreenCards
        val audioSyncOffsetMs = settings.audioSyncOffsetMs
        val lockLiveQuality = settings.lockLiveQuality
        val preferHardwareAvcOrVp9 = Build.VERSION.SDK_INT < 34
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
                    rememberAspectRatio: $rememberAspectRatio,
                    showEndScreenCards: $showEndScreenCards,
                    audioSyncOffsetMs: $audioSyncOffsetMs,
                    lockLiveQuality: $lockLiveQuality,
                    preferHardwareAvcOrVp9: $preferHardwareAvcOrVp9,
                    audioBufferMarginSeconds: 8,
                    hiddenSidebarKeys: $hiddenSidebarJson,
                    lastAppliedQualityToken: null,
                    lastAspectCss: '',
                    lastEndScreenCss: null
                };
                if (window.__cleanTubeInstalled) {
                    if (window.__cleanTubeApplyAudioSyncOffset) window.__cleanTubeApplyAudioSyncOffset();
                    if (window.__cleanTubeApplyAspectRatioNow) window.__cleanTubeApplyAspectRatioNow();
                    if (window.__cleanTubeApplyEndScreenNow) window.__cleanTubeApplyEndScreenNow();
                    if (window.__cleanTubeApplyAll) window.__cleanTubeApplyAll();
                    return;
                }
                window.__cleanTubeInstalled = true;
                window.__cleanTubeAudioBuffers = [];
                window.__cleanTubeVideoBuffers = [];

                var scheduleIdle = window.requestIdleCallback
                    ? function(fn) { window.requestIdleCallback(fn, { timeout: 300 }); }
                    : function(fn) { setTimeout(fn, 16); };

                function notifyAdBlocked(count) {
                    try {
                        if (window.CleanTubeBridge && window.CleanTubeBridge.onAdBlocked) {
                            window.CleanTubeBridge.onAdBlocked(count || 1);
                        }
                    } catch (_) {}
                }

                // O(1) key-based ad stripping (no synchronous JSON.stringify on main JS thread)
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
                            return !(
                                'adSlotRenderer' in item ||
                                'promotedSparklesWebRenderer' in item ||
                                'promotedVideoRenderer' in item ||
                                item.adSlotRenderer !== undefined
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

                // MSE SourceBuffer tracking for strict A/V timestamp alignment, Audio Sync Offset, and buffer stability
                function applyOffsetToAudioBuffer(sb) {
                    try {
                        if (!sb || sb.updating) return;
                        var cfg = window.__cleanTubeConfig || {};
                        var targetSec = (cfg.audioSyncOffsetMs || 0) / 1000.0;
                        var appliedSec = sb.__ctAppliedOffsetSec || 0;
                        var delta = targetSec - appliedSec;
                        if (Math.abs(delta) >= 0.001) {
                            sb.timestampOffset = (sb.timestampOffset || 0) + delta;
                            sb.__ctAppliedOffsetSec = targetSec;
                        }
                    } catch (_) {}
                }

                window.__cleanTubeApplyAudioSyncOffset = function() {
                    var list = window.__cleanTubeAudioBuffers || [];
                    for (var i = 0; i < list.length; i++) {
                        applyOffsetToAudioBuffer(list[i]);
                    }
                };

                if (window.MediaSource && MediaSource.prototype && MediaSource.prototype.addSourceBuffer) {
                    var origAddSourceBuffer = MediaSource.prototype.addSourceBuffer;
                    MediaSource.prototype.addSourceBuffer = function(mimeType) {
                        var sb = origAddSourceBuffer.apply(this, arguments);
                        try {
                            var mime = String(mimeType || '').toLowerCase();
                            if (mime.indexOf('audio/') === 0) {
                                sb.__ctKind = 'audio';
                                sb.__ctAppliedOffsetSec = 0;
                                window.__cleanTubeAudioBuffers.push(sb);
                                if (window.__cleanTubeAudioBuffers.length > 6) {
                                    window.__cleanTubeAudioBuffers.shift();
                                }
                                if (sb.appendBuffer) {
                                    var origAppend = sb.appendBuffer;
                                    sb.appendBuffer = function() {
                                        applyOffsetToAudioBuffer(this);
                                        return origAppend.apply(this, arguments);
                                    };
                                }
                                sb.addEventListener('updateend', function() {
                                    applyOffsetToAudioBuffer(sb);
                                });
                            } else if (mime.indexOf('video/') === 0) {
                                sb.__ctKind = 'video';
                                window.__cleanTubeVideoBuffers.push(sb);
                                if (window.__cleanTubeVideoBuffers.length > 6) {
                                    window.__cleanTubeVideoBuffers.shift();
                                }
                            }
                        } catch (_) {}
                        return sb;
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
                            var cfg = window.__cleanTubeConfig || {};
                            var videoCfg = config && config.video;
                            if (videoCfg && typeof videoCfg.height === 'number') {
                                var cap = Math.min(cfg.maxHeight || 1080, 1080);
                                if (videoCfg.height > cap) {
                                    return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                                }
                                var cType = String(videoCfg.contentType || '').toLowerCase();
                                if (cfg.preferHardwareAvcOrVp9 && (cType.indexOf('av01') !== -1 || cType.indexOf('av1') !== -1)) {
                                    return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                                }
                                if (cfg.lockLiveQuality && cfg.forceHeight && videoCfg.height < cfg.forceHeight * 0.6) {
                                    return Promise.resolve({ supported: true, smooth: false, powerEfficient: false });
                                }
                            }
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

                // Quality Guard capped at 1080p max + forces hardware MediaCodec H.264/VP9 over software AV1 at 720p/1080p
                if (window.MediaSource && MediaSource.isTypeSupported) {
                    var origSupported = MediaSource.isTypeSupported.bind(MediaSource);
                    MediaSource.isTypeSupported = function(mime) {
                        if (typeof mime === 'string') {
                            var mLower = mime.toLowerCase();
                            var cfg = window.__cleanTubeConfig;
                            if (cfg.preferHardwareAvcOrVp9 && (mLower.indexOf('av01') !== -1 || mLower.indexOf('codecs="av1') !== -1)) {
                                return false;
                            }
                            var hMatch = mLower.match(/height=(\d+)/);
                            if (hMatch) {
                                var h = parseInt(hMatch[1], 10);
                                var cap = Math.min(cfg.maxHeight || 1080, 1080);
                                if (h > cap) return false;
                            }
                            if (mLower.indexOf('height=2160') !== -1 || mLower.indexOf('height=1440') !== -1 || mLower.indexOf('height=4320') !== -1) {
                                return false;
                            }
                            if (!cfg.allow60HighRes && mLower.indexOf('framerate=60') !== -1 && (cfg.maxHeight || 1080) <= 480) {
                                return false;
                            }
                        }
                        return origSupported(mime);
                    };
                }

                // Inject CSS: block ad overlays, remove black title backdrops, simplify blur/shadow effects, and enable lightweight card recycling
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
                    [
                        '.ytp-chrome-bottom',
                        '.ytp-chrome-top',
                        '.ytp-popup',
                        '.ytlr-player-overlay',
                        '.ytlr-overlay',
                        '.player-controls-content'
                    ].join(',') + ' { backdrop-filter: none !important; -webkit-backdrop-filter: none !important; filter: none !important; box-shadow: none !important; } ' +
                    [
                        'ytlr-tile-renderer',
                        'ytlr-compact-video-renderer',
                        'ytm-video-with-context-renderer',
                        'ytm-compact-video-renderer',
                        'ytd-compact-video-renderer'
                    ].join(',') + ' { content-visibility: auto; contain: layout style paint; contain-intrinsic-size: 320px 220px; } ' +
                    '[data-cleantube-hidden="1"] { display: none !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }

                function isLiveStream(video) {
                    if (!video) return false;
                    if (!isFinite(video.duration) || video.duration === 0) {
                        if (video.seekable && video.seekable.length > 0) return true;
                    }
                    return !!document.querySelector('.ytp-live, ytlr-live-badge, [is-live], .ytp-time-display.ytp-live');
                }

                function getBufferedEndNear(buffers, t) {
                    for (var i = 0; i < buffers.length; i++) {
                        try {
                            var b = buffers[i].buffered;
                            for (var r = 0; r < b.length; r++) {
                                if (t >= b.start(r) - 0.5 && t <= b.end(r) + 0.5) {
                                    return b.end(r);
                                }
                            }
                        } catch (_) {}
                    }
                    return -1;
                }

                var lastSyncCorrectionMs = 0;
                var lastDroppedFrames = 0;

                function syncVideoFramesToAudioClock(video, reason) {
                    try {
                        if (!video || video.paused || video.ended) return;
                        var now = Date.now();
                        if (now - lastSyncCorrectionMs < 2000) return;

                        var t = video.currentTime || 0;
                        var audioEnd = getBufferedEndNear(window.__cleanTubeAudioBuffers || [], t);
                        var videoEnd = getBufferedEndNear(window.__cleanTubeVideoBuffers || [], t);

                        // Recover cleanly if seeking/buffering left audio & video buffers misaligned
                        if (audioEnd > 0 && videoEnd > 0) {
                            var aheadAudio = audioEnd - t;
                            var aheadVideo = videoEnd - t;
                            if ((reason === 'seeked' || reason === 'playing') && aheadAudio > 0.25 && aheadVideo > 0.25) {
                                lastSyncCorrectionMs = now;
                                video.currentTime = t + 0.001;
                                return;
                            }
                        }

                        // Sync to audio clock if MediaCodec frame drops accumulate
                        if (typeof video.getVideoPlaybackQuality === 'function') {
                            var q = video.getVideoPlaybackQuality();
                            var dropped = q ? (q.droppedVideoFrames || 0) : 0;
                            if (dropped - lastDroppedFrames >= 12) {
                                lastDroppedFrames = dropped;
                                if (aheadAudio > 0.5 && aheadVideo > 0.5) {
                                    lastSyncCorrectionMs = now;
                                    video.currentTime = t + 0.001;
                                }
                            } else if (dropped < lastDroppedFrames) {
                                lastDroppedFrames = dropped;
                            }
                        }
                    } catch (_) {}
                }

                function maintainLiveBufferAndQuality(video) {
                    try {
                        if (!video || video.paused || video.ended) return;
                        if (!isLiveStream(video)) {
                            if (video.playbackRate !== 1.0 && Math.abs(video.playbackRate - 1.0) <= 0.06) {
                                video.playbackRate = 1.0;
                            }
                            return;
                        }
                        if (!video.seekable || video.seekable.length === 0) return;
                        var seekEnd = video.seekable.end(video.seekable.length - 1);
                        var liveLag = seekEnd - (video.currentTime || 0);

                        // Maintain a steady ~3.5s-6.0s live buffer so faces and motion stay sharp
                        if (liveLag < 1.5) {
                            if (video.playbackRate !== 0.97) video.playbackRate = 0.97;
                        } else if (liveLag > 24.0) {
                            video.currentTime = Math.max(0, seekEnd - 4.5);
                            if (video.playbackRate !== 1.0) video.playbackRate = 1.0;
                        } else if (liveLag > 11.0) {
                            if (video.playbackRate !== 1.03) video.playbackRate = 1.03;
                        } else if (liveLag >= 3.2 && liveLag <= 8.0 && video.playbackRate !== 1.0) {
                            video.playbackRate = 1.0;
                        }
                    } catch (_) {}
                }

                function bindVideoSyncListeners(video) {
                    if (!video || video.__ctSyncBound) return;
                    video.__ctSyncBound = true;
                    video.addEventListener('seeked', function() {
                        lastDroppedFrames = 0;
                        syncVideoFramesToAudioClock(video, 'seeked');
                    });
                    video.addEventListener('playing', function() {
                        syncVideoFramesToAudioClock(video, 'playing');
                        applyAspectRatio();
                    });
                    video.addEventListener('waiting', function() {
                        lastSyncCorrectionMs = 0;
                    });
                    video.addEventListener('loadeddata', function() {
                        window.__cleanTubeApplyAudioSyncOffset();
                        applyAspectRatio();
                        applyEndScreenVisibility();
                    });
                    video.addEventListener('loadedmetadata', applyAspectRatio);
                    video.addEventListener('resize', applyAspectRatio);
                    video.addEventListener('durationchange', applyAspectRatio);
                    video.addEventListener('emptied', applyAspectRatio);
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

                        var player = document.getElementById('movie_player');
                        var video = document.querySelector('video');
                        var live = isLiveStream(video);
                        if (player && cfg.ytQualityToken) {
                            var shouldEnforce = (cfg.lastAppliedQualityToken !== cfg.ytQualityToken) ||
                                (live && cfg.lockLiveQuality && typeof player.getPlaybackQuality === 'function' && player.getPlaybackQuality() !== cfg.ytQualityToken);
                            if (shouldEnforce) {
                                cfg.lastAppliedQualityToken = cfg.ytQualityToken;
                                if (typeof player.setPlaybackQualityRange === 'function') {
                                    player.setPlaybackQualityRange(cfg.ytQualityToken, cfg.ytQualityToken);
                                }
                                if (typeof player.setPlaybackQuality === 'function') {
                                    player.setPlaybackQuality(cfg.ytQualityToken);
                                }
                            }
                        }
                    } catch (_) {}
                }

                function applyEndScreenVisibility() {
                    try {
                        var cfg = window.__cleanTubeConfig || {};
                        var showCards = cfg.showEndScreenCards !== false;
                        var styleEl = document.getElementById('cleantube-endscreen-css');
                        if (!styleEl) {
                            styleEl = document.createElement('style');
                            styleEl.id = 'cleantube-endscreen-css';
                            (document.head || document.documentElement).appendChild(styleEl);
                        }
                        var nextCss = showCards ? '' : [
                            '.ytp-ce-element',
                            '.ytp-ce-video',
                            '.ytp-ce-playlist',
                            '.ytp-ce-channel',
                            '.ytp-ce-website',
                            '.ytp-ce-merchandise',
                            '.ytp-ce-covering-overlay',
                            '.ytp-ce-element-shadow',
                            '.ytp-ce-shadow',
                            '[class*="ytp-ce-"]',
                            '.ytp-endscreen-content',
                            '.ytp-endscreen-previous',
                            '.ytp-endscreen-next',
                            '.html5-endscreen',
                            '.ytp-autonav-endscreen-countdown-overlay',
                            '.ytp-autonav-endscreen-upnext-container',
                            '.ytp-upnext',
                            '.ytp-cards-teaser',
                            '.ytp-cards-button',
                            'ytlr-endscreen-renderer',
                            'ytlr-endscreen-overlay-renderer',
                            '[class*="ytlr-endscreen"]',
                            '.ytlr-player-endscreen',
                            'ytlr-up-next-renderer',
                            '[class*="endscreen-card"]',
                            'ytm-endscreen-renderer',
                            'ytm-player-endscreen'
                        ].join(',') + ' { display: none !important; opacity: 0 !important; visibility: hidden !important; pointer-events: none !important; }';
                        if (cfg.lastEndScreenCss !== nextCss) {
                            cfg.lastEndScreenCss = nextCss;
                            styleEl.textContent = nextCss;
                        }
                    } catch (_) {}
                }

                function applyAspectRatio() {
                    try {
                        var cfg = window.__cleanTubeConfig || {};
                        var mode = cfg.aspectRatio || 'fit';
                        var styleEl = document.getElementById('cleantube-aspect-css');
                        if (!styleEl) {
                            styleEl = document.createElement('style');
                            styleEl.id = 'cleantube-aspect-css';
                            (document.head || document.documentElement).appendChild(styleEl);
                        }
                        var containerRule =
                            '.html5-video-container { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: relative !important; margin: 0 !important; } ';
                        var nextCss = '';
                        if (mode === 'fill') {
                            nextCss = containerRule +
                                'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: absolute !important; object-fit: fill !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                        } else if (mode === 'zoom') {
                            nextCss = containerRule +
                                'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: absolute !important; object-fit: cover !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                        } else if (mode === '16_9' || mode === '4_3') {
                            var cw = window.innerWidth || document.documentElement.clientWidth || 1280;
                            var ch = window.innerHeight || document.documentElement.clientHeight || 720;
                            var playerEl = document.querySelector('#movie_player, .html5-video-player');
                            if (playerEl && playerEl.clientWidth > 0 && playerEl.clientHeight > 0) {
                                cw = playerEl.clientWidth;
                                ch = playerEl.clientHeight;
                            }
                            var ratio = (mode === '16_9') ? (16 / 9) : (4 / 3);
                            var targetW = cw;
                            var targetH = Math.round(cw / ratio);
                            if (targetH > ch) {
                                targetH = ch;
                                targetW = Math.round(ch * ratio);
                            }
                            var leftPx = Math.max(0, Math.round((cw - targetW) / 2));
                            var topPx = Math.max(0, Math.round((ch - targetH) / 2));
                            nextCss = containerRule +
                                'video, video.html5-main-video { width: ' + targetW + 'px !important; height: ' + targetH + 'px !important; left: ' + leftPx + 'px !important; top: ' + topPx + 'px !important; position: absolute !important; object-fit: fill !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                        } else {
                            // Keep consistent full-frame Fit (Original) across resolution changes & new videos
                            nextCss = containerRule +
                                'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: absolute !important; object-fit: contain !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                        }
                        if (cfg.lastAspectCss !== nextCss) {
                            cfg.lastAspectCss = nextCss;
                            styleEl.textContent = nextCss;
                        }
                    } catch (_) {}
                }

                window.__cleanTubeApplyAspectRatioNow = applyAspectRatio;
                window.__cleanTubeApplyEndScreenNow = applyEndScreenVisibility;
                window.__cleanTubeApplyAll = function() {
                    scheduleIdle(function() {
                        applySidebarVisibility();
                        applyQualityControl();
                        applyAspectRatio();
                        applyEndScreenVisibility();
                    });
                };
                window.addEventListener('resize', function() {
                    applyAspectRatio();
                });
                applyAspectRatio();
                applyEndScreenVisibility();
                window.__cleanTubeApplyAll();

                // Fast lightweight A/V sync & live buffer watchdog (no DOM scans)
                setInterval(function() {
                    var v = document.querySelector('video');
                    if (v) {
                        bindVideoSyncListeners(v);
                        syncVideoFramesToAudioClock(v, 'tick');
                        maintainLiveBufferAndQuality(v);
                    }
                }, 500);

                // Throttled ad skipper, UI cleanup, and playback telemetry loop (offloaded to idle callbacks where DOM-heavy)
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
                }, 1250);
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
