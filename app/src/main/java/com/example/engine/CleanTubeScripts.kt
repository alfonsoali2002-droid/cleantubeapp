package com.example.engine

import com.example.data.preferences.CleanTubeSettings

object CleanTubeScripts {

    /**
     * Strictly ES5-safe injection script for Android 6.0 (API 23) WebViews:
     * - Only uses var and function (no const/let, arrow functions, or optional chaining)
     * - Strips adPlacements, playerAds, adSlots via JSON.parse, fetch, and XHR hooks
     * - Removes dark backdrop boxes behind video titles and hides end-screen cards cleanly
     * - Caps playback at 1080p, snaps surface alignment for green-line protection, and avoids scroll stutter
     */
    fun buildBootstrapScript(settings: CleanTubeSettings): String {
        val adBlock = settings.adBlockEnabled
        val maxHeight = settings.qualityCap.maxHeight.coerceAtMost(1080)
        val forceHeight = settings.qualityCap.forceHeight?.toString() ?: "null"
        val ytQualityToken = settings.qualityCap.ytQualityToken?.let { "'$it'" } ?: "null"
        val aspectRatio = settings.aspectRatio.cssMode
        val showEndScreenCards = settings.showEndScreenCards
        val safeDecoder = settings.safeVideoDecoder

        return """
            (function() {
                try {
                    window.__cleanTubeConfig = {
                        adBlock: $adBlock,
                        maxHeight: $maxHeight,
                        forceHeight: $forceHeight,
                        ytQualityToken: $ytQualityToken,
                        aspectRatio: '$aspectRatio',
                        showEndScreenCards: $showEndScreenCards,
                        safeDecoder: $safeDecoder,
                        lastAppliedQualityToken: null,
                        lastAspectCss: '',
                        lastEndScreenCss: null
                    };
                    if (window.__cleanTubeInstalled) {
                        if (window.__cleanTubeApplyAll) window.__cleanTubeApplyAll();
                        return;
                    }
                    window.__cleanTubeInstalled = true;

                    function isAdEntry(item) {
                        return !!(item && typeof item === 'object' && (
                            'adSlotRenderer' in item ||
                            'promotedSparklesWebRenderer' in item ||
                            'promotedVideoRenderer' in item ||
                            'compactPromotedVideoRenderer' in item ||
                            'brandVideoSingletonRenderer' in item
                        ));
                    }

                    function stripAdsFromObject(obj, depth) {
                        if (!obj || typeof obj !== 'object' || !window.__cleanTubeConfig.adBlock) return obj;
                        var d = depth || 0;
                        if (d > 10) return obj;
                        if (Object.prototype.toString.call(obj) === '[object Array]') {
                            var arrOut = [];
                            for (var a = 0; a < obj.length; a++) {
                                var entry = obj[a];
                                if (!isAdEntry(entry)) {
                                    arrOut.push(typeof entry === 'object' ? stripAdsFromObject(entry, d + 1) : entry);
                                }
                            }
                            return arrOut;
                        }
                        var adKeys = ['adPlacements', 'playerAds', 'adSlots', 'adBreakHeartbeatParams'];
                        for (var i = 0; i < adKeys.length; i++) {
                            if (adKeys[i] in obj) {
                                delete obj[adKeys[i]];
                            }
                        }
                        var childKeys = ['contents', 'items', 'onResponseReceivedActions', 'continuationItems'];
                        for (var c = 0; c < childKeys.length; c++) {
                            var ck = childKeys[c];
                            if (Object.prototype.toString.call(obj[ck]) === '[object Array]') {
                                obj[ck] = stripAdsFromObject(obj[ck], d + 1);
                            }
                        }
                        for (var key in obj) {
                            if (Object.prototype.hasOwnProperty.call(obj, key) && typeof obj[key] === 'object' && obj[key] !== null) {
                                if (key === 'contents' || key === 'items') continue;
                                if (key === 'tvBrowseRenderer' || key === 'content' || key === 'sectionListRenderer' ||
                                    key === 'itemSectionRenderer' || key === 'shelfRenderer' || key === 'gridRenderer' ||
                                    key === 'tvSurfaceContentRenderer' || key === 'tabRenderer' || key === 'twoColumnBrowseResultsRenderer' ||
                                    key === 'horizontalListRenderer') {
                                    obj[key] = stripAdsFromObject(obj[key], d + 1);
                                }
                            }
                        }
                        return obj;
                    }

                    var origParse = JSON.parse;
                    JSON.parse = function(text, reviver) {
                        var parsed = origParse.call(this, text, reviver);
                        try {
                            if (window.__cleanTubeConfig.adBlock && parsed && typeof parsed === 'object') {
                                if ('adPlacements' in parsed || 'playerAds' in parsed || 'adSlots' in parsed ||
                                    'contents' in parsed || 'continuationContents' in parsed || 'onResponseReceivedActions' in parsed) {
                                    stripAdsFromObject(parsed, 0);
                                }
                            }
                        } catch (e) {}
                        return parsed;
                    };

                    if (typeof window.fetch === 'function') {
                        var origFetch = window.fetch;
                        window.fetch = function(input, init) {
                            return origFetch.apply(this, arguments).then(function(resp) {
                                try {
                                    var reqUrl = (typeof input === 'string') ? input : (input && input.url ? String(input.url) : '');
                                    if (resp && reqUrl.indexOf('/youtubei/v1/') !== -1 && typeof resp.clone === 'function' && window.Response) {
                                        return resp.clone().text().then(function(txt) {
                                            try {
                                                if (window.__cleanTubeConfig && window.__cleanTubeConfig.adBlock &&
                                                    (txt.indexOf('adPlacements') !== -1 || txt.indexOf('playerAds') !== -1 ||
                                                     txt.indexOf('adSlots') !== -1 || txt.indexOf('adSlotRenderer') !== -1)) {
                                                    var cleanedObj = origParse.call(JSON, txt);
                                                    stripAdsFromObject(cleanedObj, 0);
                                                    return new Response(JSON.stringify(cleanedObj), {
                                                        status: resp.status,
                                                        statusText: resp.statusText,
                                                        headers: resp.headers
                                                    });
                                                }
                                            } catch (e) {}
                                            return resp;
                                        }, function() {
                                            return resp;
                                        });
                                    }
                                } catch (e) {}
                                return resp;
                            });
                        };
                    }

                    if (window.Response && Response.prototype && Response.prototype.json) {
                        var origRespJson = Response.prototype.json;
                        Response.prototype.json = function() {
                            return origRespJson.apply(this, arguments).then(function(data) {
                                try {
                                    return stripAdsFromObject(data, 0);
                                } catch (e) {
                                    return data;
                                }
                            });
                        };
                    }

                    if (window.XMLHttpRequest && XMLHttpRequest.prototype) {
                        var origXhrOpen = XMLHttpRequest.prototype.open;
                        var origXhrSend = XMLHttpRequest.prototype.send;
                        XMLHttpRequest.prototype.open = function(method, url) {
                            try {
                                this.__ctUrl = String(url || '');
                            } catch (e) {}
                            return origXhrOpen.apply(this, arguments);
                        };
                        XMLHttpRequest.prototype.send = function() {
                            var xhr = this;
                            try {
                                var u = xhr.__ctUrl || '';
                                if (u.indexOf('/youtubei/v1/') !== -1 && !xhr.__ctHooked) {
                                    xhr.__ctHooked = true;
                                    var protoDesc = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'responseText');
                                    if (protoDesc && protoDesc.get && Object.defineProperty) {
                                        Object.defineProperty(xhr, 'responseText', {
                                            configurable: true,
                                            get: function() {
                                                var raw = protoDesc.get.call(xhr);
                                                try {
                                                    if (xhr.readyState === 4 && window.__cleanTubeConfig && window.__cleanTubeConfig.adBlock &&
                                                        typeof raw === 'string' && raw.length > 0 &&
                                                        (raw.indexOf('adPlacements') !== -1 || raw.indexOf('playerAds') !== -1 ||
                                                         raw.indexOf('adSlots') !== -1 || raw.indexOf('adSlotRenderer') !== -1)) {
                                                        var parsedXhr = origParse.call(JSON, raw);
                                                        stripAdsFromObject(parsedXhr, 0);
                                                        return JSON.stringify(parsedXhr);
                                                    }
                                                } catch (e) {}
                                                return raw;
                                            }
                                        });
                                    }
                                }
                            } catch (e) {}
                            return origXhrSend.apply(this, arguments);
                        };
                    }

                    try {
                        if (navigator.requestMediaKeySystemAccess) {
                            navigator.requestMediaKeySystemAccess = function() {
                                return Promise.reject(new Error('Protected media disabled'));
                            };
                        }
                        if (navigator.mediaCapabilities && navigator.mediaCapabilities.decodingInfo) {
                            var origDecodingInfo = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
                            navigator.mediaCapabilities.decodingInfo = function(config) {
                                try {
                                    var cfg = window.__cleanTubeConfig || {};
                                    var videoCfg = config && config.video;
                                    if (videoCfg && typeof videoCfg.height === 'number') {
                                        var cap = Math.min(cfg.maxHeight || 1080, 1080);
                                        if (videoCfg.height > cap) {
                                            return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                                        }
                                        var cType = String(videoCfg.contentType || '').toLowerCase();
                                        if (cfg.safeDecoder) {
                                            if (cType.indexOf('av01') !== -1 ||
                                                cType.indexOf('av1') !== -1 ||
                                                cType.indexOf('vp09.02') !== -1 ||
                                                cType.indexOf('hev1') !== -1 ||
                                                cType.indexOf('hvc1') !== -1) {
                                                return Promise.resolve({ supported: false, smooth: false, powerEfficient: false });
                                            }
                                            if (!cfg.forceHeight && typeof videoCfg.width === 'number' && (videoCfg.width % 16 !== 0)) {
                                                return Promise.resolve({ supported: true, smooth: false, powerEfficient: false });
                                            }
                                        }
                                    }
                                    if (config && config.keySystemConfiguration) {
                                        var cleanCfg = {};
                                        for (var k in config) {
                                            if (Object.prototype.hasOwnProperty.call(config, k) && k !== 'keySystemConfiguration') {
                                                cleanCfg[k] = config[k];
                                            }
                                        }
                                        return origDecodingInfo(cleanCfg);
                                    }
                                } catch (e) {}
                                return origDecodingInfo(config);
                            };
                        }
                    } catch (e) {}

                    if (window.matchMedia) {
                        var origMatchMedia = window.matchMedia.bind(window);
                        window.matchMedia = function(query) {
                            try {
                                if (window.__cleanTubeConfig.safeDecoder && typeof query === 'string') {
                                    var q = query.toLowerCase();
                                    if (q.indexOf('dynamic-range: high') !== -1 ||
                                        q.indexOf('color-gamut: p3') !== -1 ||
                                        q.indexOf('color-gamut: rec2020') !== -1) {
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
                            } catch (e) {}
                            return origMatchMedia(query);
                        };
                    }

                    if (window.MediaSource && MediaSource.isTypeSupported) {
                        var origSupported = MediaSource.isTypeSupported.bind(MediaSource);
                        MediaSource.isTypeSupported = function(mime) {
                            try {
                                if (typeof mime === 'string') {
                                    var mLower = mime.toLowerCase();
                                    var cfg = window.__cleanTubeConfig || {};
                                    if (cfg.safeDecoder && (
                                        mLower.indexOf('av01') !== -1 ||
                                        mLower.indexOf('codecs="av1') !== -1 ||
                                        mLower.indexOf('vp09.02') !== -1 ||
                                        mLower.indexOf('hev1') !== -1 ||
                                        mLower.indexOf('hvc1') !== -1)) {
                                        return false;
                                    }
                                    var hMatch = mLower.match(/height=(\d+)/);
                                    if (hMatch) {
                                        var h = parseInt(hMatch[1], 10);
                                        var cap = Math.min(cfg.maxHeight || 1080, 1080);
                                        if (h > cap) return false;
                                    }
                                    if (mLower.indexOf('height=2160') !== -1 ||
                                        mLower.indexOf('height=1440') !== -1 ||
                                        mLower.indexOf('height=4320') !== -1) {
                                        return false;
                                    }
                                }
                            } catch (e) {}
                            return origSupported(mime);
                        };
                    }

                    var baseStyle = document.getElementById('cleantube-base-css');
                    if (!baseStyle) {
                        baseStyle = document.createElement('style');
                        baseStyle.id = 'cleantube-base-css';
                        baseStyle.textContent =
                            '*, *::before, *::after { transition-duration: 0.001ms !important; animation-duration: 0.001ms !important; } ' +
                            [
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
                                'ytlr-tile-header-renderer',
                                '.ytlr-tile-header-renderer',
                                'ytlr-metadata-overlay-renderer',
                                '.ytlr-overlay-metadata',
                                '.ytlr-player-overlay-top',
                                '.ytlr-watch-metadata-renderer',
                                '.ytlr-video-title',
                                'ytlr-compact-video-renderer [class*="metadata"]',
                                'ytlr-video-renderer [class*="metadata"]',
                                '[class*="title-container"]',
                                '[class*="scrim"]',
                                '[class*="vignette"]',
                                '[class*="overlay-gradient"]',
                                '[class*="gradient-top"]',
                                '[class*="gradient-bottom"]',
                                '.video-title-wrapper'
                            ].join(',') + ' { background: transparent !important; background-color: transparent !important; background-image: none !important; box-shadow: none !important; } ' +
                            [
                                '.ytp-chrome-bottom',
                                '.ytp-chrome-top',
                                '.ytp-popup',
                                '.ytlr-player-overlay',
                                '.ytlr-overlay'
                            ].join(',') + ' { backdrop-filter: none !important; -webkit-backdrop-filter: none !important; filter: none !important; box-shadow: none !important; }';
                        (document.head || document.documentElement).appendChild(baseStyle);
                    }

                    function applyEndScreenVisibility() {
                        try {
                            var cfg = window.__cleanTubeConfig || {};
                            var showCards = cfg.showEndScreenCards === true;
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
                        } catch (e) {}
                    }

                    function snapEven(px, align16) {
                        var step = align16 ? 16 : 2;
                        var snapped = Math.floor(px / step) * step;
                        return snapped > 0 ? snapped : Math.max(2, Math.floor(px / 2) * 2);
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
                            var cw = window.innerWidth || document.documentElement.clientWidth || 1280;
                            var ch = window.innerHeight || document.documentElement.clientHeight || 720;
                            var playerEl = document.querySelector('#movie_player, .html5-video-player');
                            if (playerEl && playerEl.clientWidth > 0 && playerEl.clientHeight > 0) {
                                cw = playerEl.clientWidth;
                                ch = playerEl.clientHeight;
                            }
                            var containerW = cfg.safeDecoder ? snapEven(cw, true) : cw;
                            var containerH = cfg.safeDecoder ? snapEven(ch, false) : ch;
                            var containerRule =
                                '.html5-video-container { width: ' + containerW + 'px !important; height: ' + containerH + 'px !important; left: 0 !important; top: 0 !important; position: relative !important; margin: 0 !important; overflow: hidden !important; background-color: #000 !important; } ';
                            var nextCss = '';
                            if (mode === 'fill') {
                                nextCss = containerRule +
                                    'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: absolute !important; object-fit: fill !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                            } else if (mode === 'zoom') {
                                nextCss = containerRule +
                                    'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: absolute !important; object-fit: cover !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                            } else if (mode === '16_9' || mode === '4_3') {
                                var ratio = (mode === '16_9') ? (16 / 9) : (4 / 3);
                                var targetW = containerW;
                                var targetH = Math.round(containerW / ratio);
                                if (targetH > containerH) {
                                    targetH = containerH;
                                    targetW = Math.round(containerH * ratio);
                                }
                                if (cfg.safeDecoder) {
                                    targetW = snapEven(targetW, true);
                                    targetH = snapEven(targetH, false);
                                }
                                var leftPx = Math.max(0, snapEven((containerW - targetW) / 2, false));
                                var topPx = Math.max(0, snapEven((containerH - targetH) / 2, false));
                                nextCss = containerRule +
                                    'video, video.html5-main-video { width: ' + targetW + 'px !important; height: ' + targetH + 'px !important; left: ' + leftPx + 'px !important; top: ' + topPx + 'px !important; position: absolute !important; object-fit: fill !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                            } else {
                                nextCss = containerRule +
                                    'video, video.html5-main-video { width: 100% !important; height: 100% !important; left: 0 !important; top: 0 !important; position: absolute !important; object-fit: contain !important; max-width: none !important; max-height: none !important; margin: 0 !important; transform: none !important; }';
                            }
                            if (cfg.lastAspectCss !== nextCss) {
                                cfg.lastAspectCss = nextCss;
                                styleEl.textContent = nextCss;
                            }
                        } catch (e) {}
                    }

                    function applyQualityControl() {
                        try {
                            var cfg = window.__cleanTubeConfig || {};
                            var maxH = Math.min(cfg.maxHeight || 1080, 1080);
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
                            if (player && cfg.ytQualityToken && cfg.lastAppliedQualityToken !== cfg.ytQualityToken) {
                                cfg.lastAppliedQualityToken = cfg.ytQualityToken;
                                if (typeof player.setPlaybackQualityRange === 'function') {
                                    player.setPlaybackQualityRange(cfg.ytQualityToken, cfg.ytQualityToken);
                                }
                                if (typeof player.setPlaybackQuality === 'function') {
                                    player.setPlaybackQuality(cfg.ytQualityToken);
                                }
                            }
                        } catch (e) {}
                    }

                    function bindVideoListeners(video) {
                        try {
                            if (!video || video.__ctBound) return;
                            video.__ctBound = true;
                            video.addEventListener('loadedmetadata', applyAspectRatio);
                            video.addEventListener('loadeddata', function() {
                                applyAspectRatio();
                                applyEndScreenVisibility();
                            });
                            video.addEventListener('playing', applyAspectRatio);
                            video.addEventListener('resize', applyAspectRatio);
                            video.addEventListener('durationchange', applyAspectRatio);
                            video.addEventListener('emptied', applyAspectRatio);
                        } catch (e) {}
                    }

                    window.__cleanTubeApplyAll = function() {
                        try {
                            applyQualityControl();
                            applyAspectRatio();
                            applyEndScreenVisibility();
                            var v = document.querySelector('video');
                            if (v) bindVideoListeners(v);
                        } catch (e) {}
                    };

                    window.addEventListener('resize', applyAspectRatio);
                    window.__cleanTubeApplyAll();

                    var lastReportedVideoId = '';
                    setInterval(function() {
                        try {
                            var v = document.querySelector('video');
                            if (v) bindVideoListeners(v);
                            applyAspectRatio();
                            applyEndScreenVisibility();
                            applyQualityControl();

                            if (window.__cleanTubeConfig && window.__cleanTubeConfig.adBlock) {
                                var skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, [class*="skip-ad"]');
                                if (skipBtn) skipBtn.click();
                                var adShowing = document.querySelector('.ad-showing, .ad-interrupting');
                                if (adShowing && v && isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.3) {
                                    v.muted = true;
                                    v.currentTime = v.duration - 0.1;
                                }
                            }

                            var url = window.location.href || '';
                            var m = url.match(/[?&]v=([a-zA-Z0-9_-]{11})/) || url.match(/\/shorts\/([a-zA-Z0-9_-]{11})/);
                            var playerOpen = !!(v && v.readyState > 0 && !v.ended && !v.paused &&
                                document.querySelector('ytlr-watch-default, .ytlr-watch-default, #movie_player'));
                            var vid = (v && m) ? m[1] : (playerOpen ? '__playing__' : '');
                            if (vid !== lastReportedVideoId) {
                                lastReportedVideoId = vid;
                                if (window.CleanTubeBridge && window.CleanTubeBridge.onVideoChanged) {
                                    window.CleanTubeBridge.onVideoChanged(vid);
                                }
                            }
                        } catch (e) {}
                    }, 1500);
                } catch (err) {}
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
            } catch (e) {}
        })();
    """.trimIndent()

    fun blurSidebarAndFocusContentScript(): String = """
        (function() {
            try {
                var active = document.activeElement;
                if (active) {
                    var node = active;
                    while (node && node !== document.body) {
                        var tag = (node.tagName || '').toLowerCase();
                        var role = node.getAttribute ? (node.getAttribute('role') || '') : '';
                        if (tag === 'ytlr-guide-section-renderer' || tag === 'ytlr-pivot-bar-renderer' || role === 'navigation') {
                            if (active.blur) active.blur();
                            break;
                        }
                        node = node.parentNode;
                    }
                }
                var main = document.querySelector('ytlr-browse-renderer, ytlr-tv-browse-renderer, #contents, main');
                if (main && typeof main.focus === 'function') {
                    main.focus();
                } else if (document.body && typeof document.body.focus === 'function') {
                    document.body.focus();
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
