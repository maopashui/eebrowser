package com.ee.browser.feature.pagemode

/**
 * Novel-oriented text mode: extract chapter text, block ad taps,
 * and advance to the next page/chapter after the reader reaches the end.
 */
internal object NovelReaderScript {
    const val STYLE_ID = "ee-text-mode-style"
    const val READER_ID = "ee-novel-reader"

    val INJECT = """
        (function(){
          if (window.__eeTextModeBooting) return;
          window.__eeTextModeBooting = true;
          var STYLE_ID = '$STYLE_ID';
          var READER_ID = '$READER_ID';

          function ensureStyle(css){
            var s = document.getElementById(STYLE_ID);
            if (!s) {
              s = document.createElement('style');
              s.id = STYLE_ID;
              (document.head || document.documentElement).appendChild(s);
            }
            s.textContent = css;
          }

          var BASE_CSS = [
            'img,picture,video,image{display:none!important;visibility:hidden!important;}',
            'iframe,ins,.adsbygoogle,[id*="google_ads"],[id*="ad-"],[class*="ad-"],[class*="ads"],[id*="adbox"]{display:none!important;visibility:hidden!important;pointer-events:none!important;}',
            'body{display:block!important;visibility:visible!important;pointer-events:auto!important;}'
          ].join('');

          function hideNode(el){
            if (!el || el === document.body || el === document.documentElement) return;
            if (el.id === READER_ID || (el.closest && el.closest('#' + READER_ID))) return;
            el.style.setProperty('display', 'none', 'important');
            el.style.setProperty('visibility', 'hidden', 'important');
            el.style.setProperty('pointer-events', 'none', 'important');
          }

          function looksLikeReaderChrome(el){
            var id = (el.id || '').toLowerCase();
            var cls = String(el.className || '').toLowerCase();
            return /(^|[^a-z])reader|read-?mode|readermode|novel|chapter/.test(id + ' ' + cls);
          }

          function hideAds(){
            if (document.body) {
              document.body.style.removeProperty('display');
              document.body.style.removeProperty('visibility');
              document.body.style.removeProperty('pointer-events');
            }
            document.querySelectorAll([
              'iframe','ins','.adsbygoogle',
              '[id*="google_ads"]','[class*="adsbygoogle"]',
              '[id*="ad-"]','[id*="ad_"]','[id*="ads"]','[id*="adbox"]',
              '[class*="ad-"]','[class*="ad_"]','[class*="ads"]','[class*="adbox"]',
              '[id^="ad"]','[class^="ad "]','[class*=" ad"]','[class$=" ad"]','.ad','#ad'
            ].join(',')).forEach(function(el){
              if (looksLikeReaderChrome(el)) return;
              hideNode(el);
            });
            document.querySelectorAll('body *').forEach(function(el){
              if (el.id === READER_ID || (el.closest && el.closest('#' + READER_ID))) return;
              var st = getComputedStyle(el);
              if (st.position !== 'fixed' && st.position !== 'sticky') return;
              var r = el.getBoundingClientRect();
              var covers = r.width >= window.innerWidth * 0.6 && r.height >= 48;
              var topBar = r.top <= 8 && r.height <= 80;
              if (covers && !topBar) hideNode(el);
            });
          }

          function blockPopups(){
            if (window.__eeTextModeOpenBlocked) return;
            window.__eeTextModeOpenBlocked = true;
            window.__eeTextModeOpen = window.open;
            window.open = function(){ return null; };
          }

          function installClickGuard(){
            if (window.__eeTextModeClickGuard) return;
            window.__eeTextModeClickGuard = function(ev){
              var reader = document.getElementById(READER_ID);
              if (!reader) return;
              if (reader.contains(ev.target)) return;
              ev.preventDefault();
              ev.stopPropagation();
            };
            document.addEventListener('click', window.__eeTextModeClickGuard, true);
            document.addEventListener('mouseup', window.__eeTextModeClickGuard, true);
            document.addEventListener('touchend', window.__eeTextModeClickGuard, true);
          }

          function textOf(el){
            return (el && (el.innerText || el.textContent) || '').replace(/\u00a0/g, ' ').trim();
          }

          function looksLikeCatalog(doc){
            var links = doc.querySelectorAll('a');
            if (links.length < 30) return false;
            var chapterLinks = 0;
            for (var i = 0; i < links.length; i++) {
              var t = textOf(links[i]);
              if (/第.+[章回节]/.test(t) || /chapter\s*\d+/i.test(t)) chapterLinks++;
              if (chapterLinks >= 12) return true;
            }
            return false;
          }

          function contentRoot(doc){
            var sels = [
              '#chaptercontent','#ChapterView','#chapter_content','#htmlContent','#booktxt',
              '#content','#nr','#nr1','#txt','#contents','.chapter-content','.chaptercontent',
              '.Readarea','.read-content','.novelcontent','#novelcontent','article'
            ];
            var best = null;
            var bestLen = 0;
            sels.forEach(function(sel){
              doc.querySelectorAll(sel).forEach(function(el){
                var len = textOf(el).length;
                if (len > bestLen) { best = el; bestLen = len; }
              });
            });
            if (bestLen >= 80) return best;
            var nodes = doc.querySelectorAll('div,section,article,td');
            for (var i = 0; i < nodes.length; i++) {
              var el = nodes[i];
              if (el.querySelector('a') && el.querySelectorAll('a').length > 8) continue;
              var len = textOf(el).length;
              if (len > bestLen && len < 20000) { best = el; bestLen = len; }
            }
            return bestLen >= 180 ? best : null;
          }

          function parsePagination(doc, live){
            var raw = ((doc.body && (doc.body.textContent || doc.body.innerText)) || '').replace(/\u00a0/g, ' ');
            var m = raw.match(/第\s*[\(（]?\s*(\d+)\s*[\/／]\s*(\d+)\s*[\)）]?\s*页/);
            if (m) return { cur: parseInt(m[1], 10), total: parseInt(m[2], 10) };
            m = raw.match(/[\(（]\s*(\d+)\s*[\/／]\s*(\d+)\s*[\)）]\s*页/);
            if (m) return { cur: parseInt(m[1], 10), total: parseInt(m[2], 10) };
            if (live && typeof window.page === 'number' && window.page >= 1) {
              var totalGuess = 0;
              var m2 = raw.match(/\/\s*(\d+)\s*页/);
              if (m2) totalGuess = parseInt(m2[1], 10);
              return { cur: window.page, total: totalGuess || window.page };
            }
            return null;
          }

          function sameSite(href, base){
            try {
              var u = new URL(href, base || location.href);
              return u.host === location.host;
            } catch (e) { return false; }
          }

          function inferPagedUrl(page, href){
            try {
              var u = new URL(href || location.href);
              var m = (u.pathname || '').match(/^(.*\/)(\d+)(?:_(\d+))?\.html?$/i);
              if (!m) return '';
              var nextPath = page <= 1 ? (m[1] + m[2] + '.html') : (m[1] + m[2] + '_' + page + '.html');
              return u.origin + nextPath + (u.search || '');
            } catch (e) { return ''; }
          }

          function inferNextChapterUrl(href){
            try {
              var u = new URL(href || location.href);
              var m = (u.pathname || '').match(/^(.*\/)(\d+)(?:_(\d+))?\.html?$/i);
              if (!m) return '';
              return u.origin + m[1] + (parseInt(m[2], 10) + 1) + '.html' + (u.search || '');
            } catch (e) { return ''; }
          }

          function inferPrevChapterUrl(href){
            try {
              var u = new URL(href || location.href);
              var m = (u.pathname || '').match(/^(.*\/)(\d+)(?:_(\d+))?\.html?$/i);
              if (!m) return '';
              var prev = parseInt(m[2], 10) - 1;
              if (prev < 1) return '';
              return u.origin + m[1] + prev + '.html' + (u.search || '');
            } catch (e) { return ''; }
          }

          function findNavLink(doc, patterns, base){
            var links = doc.querySelectorAll('a');
            for (var i = 0; i < links.length; i++) {
              var a = links[i];
              var t = textOf(a);
              if (!t || t.length > 12) continue;
              var hit = patterns.some(function(p){ return p.test(t); });
              if (!hit) continue;
              var href = a.getAttribute('href') || '';
              if (/^javascript:/i.test(href) || href === '#' || href === '') return a;
              try {
                if (sameSite(new URL(href, base || location.href).href, base)) return a;
              } catch (e) {}
            }
            return null;
          }

          function linkUrl(a, base){
            if (!a) return '';
            var href = a.getAttribute('href') || '';
            if (!href || /^javascript:/i.test(href) || href === '#') return '';
            try { return new URL(href, base || location.href).href; } catch (e) { return ''; }
          }

          function chapterTitle(doc){
            var nodes = doc.querySelectorAll('h1,h2,.title,.bookname,#title,.chapter-title');
            var fallback = '';
            for (var i = 0; i < nodes.length; i++) {
              var t = textOf(nodes[i]).replace(/^\d+\s*[）\).、]\s*/, '');
              if (!t || t.length < 2 || t.length >= 40) continue;
              if (/第.+[章回节]|chapter\s*\d+/i.test(t)) return t;
              if (!fallback && !/^(笔趣阁|起点|首页|目录)$/.test(t)) fallback = t;
            }
            var dt = (doc.title || '').split(/[-_|]/)[0].trim();
            if (/第.+[章回节]|chapter\s*\d+/i.test(dt)) return dt;
            if (fallback) return fallback;
            if (dt && dt !== '笔趣阁') return dt;
            return '正文';
          }

          function extractParagraphs(root){
            var html = root.innerHTML || '';
            html = html.replace(/<\s*br\s*\/?\s*>/gi, '\n');
            html = html.replace(/<\/\s*p\s*>/gi, '\n');
            html = html.replace(/<\/\s*div\s*>/gi, '\n');
            var tmp = document.createElement('div');
            tmp.innerHTML = html;
            var text = (tmp.innerText || tmp.textContent || '').replace(/\r/g, '');
            return text.split(/\n+/).map(function(s){
              s = s.trim();
              if (/[\u4e00-\u9fff]/.test(s)) s = s.replace(/[a-zA-Z]+$/g, '').trim();
              return s;
            }).filter(function(s){
              if (!s) return false;
              if (/请收藏|点击关闭|加入书签|点此报错|https?:\/\//i.test(s) && s.length < 80) return false;
              return true;
            });
          }

          function isNovelPage(doc, root, live){
            if (!root) return false;
            if (looksLikeCatalog(doc)) return false;
            var body = textOf(root);
            if (body.length < 80) return false;
            var nav = findNavLink(doc, [/下一章/, /下一页/, /下一頁/, /next chapter/i, /next page/i]);
            var pag = parsePagination(doc, live);
            var known = !!(doc.getElementById('chaptercontent') || doc.getElementById('content') || doc.getElementById('nr'));
            return !!(nav || pag || known);
          }

          function darkMode(){
            return !!document.getElementById('ee-night-style');
          }

          function readerCss(){
            var dark = darkMode();
            var bg = dark ? '#1a1a1a' : '#f6f1e7';
            var fg = dark ? '#e8eaed' : '#2b2b2b';
            var muted = dark ? '#9aa0a6' : '#6b6258';
            var bar = dark ? '#222222' : '#efe8dc';
            var line = dark ? '#2e3033' : '#e0d6c8';
            return BASE_CSS + [
              'html,body{background:' + bg + '!important;color:' + fg + '!important;overflow:hidden!important;}',
              'body>*:not(#' + READER_ID + '){display:none!important;}',
              '#' + READER_ID + '{position:fixed;inset:0;z-index:2147483646;display:flex;flex-direction:column;background:' + bg + ';color:' + fg + ';font-family:Georgia,"Songti SC","Noto Serif SC",serif;}',
              '#' + READER_ID + ' .ee-novel-meta{flex:0 0 auto;padding:10px 18px 0;font-size:12px;color:' + muted + ';}',
              '#' + READER_ID + ' .ee-novel-meta:empty{display:none;}',
              '#' + READER_ID + ' .ee-novel-body{flex:1 1 auto;overflow:auto;-webkit-overflow-scrolling:touch;padding:14px 18px 24px;}',
              '#' + READER_ID + ' .ee-novel-body p{margin:0 0 1em;font-size:20px;line-height:1.85;letter-spacing:0.02em;text-align:justify;color:' + fg + ';}',
              '#' + READER_ID + ' .ee-novel-bar{flex:0 0 auto;display:flex;align-items:center;gap:8px;height:40px;padding:0 12px;box-sizing:border-box;background:' + bar + ';border-top:1px solid ' + line + ';}',
              '#' + READER_ID + ' .ee-novel-bar button{flex:1;border:0;border-radius:10px;padding:0 6px;height:40px;font-size:15px;background:transparent;color:' + fg + ';}',
              '#' + READER_ID + ' .ee-novel-bar button:disabled{opacity:0.35;}',
              '#' + READER_ID + ' .ee-novel-hint{flex:0 0 auto;text-align:center;font-size:12px;color:' + muted + ';padding:0 12px 6px;min-height:18px;}'
            ].join('');
          }

          function readerEl(){
            return document.getElementById(READER_ID);
          }

          function setHint(text){
            var reader = readerEl();
            if (!reader) return;
            var hint = reader.querySelector('.ee-novel-hint');
            if (hint) hint.textContent = text || '';
          }

          function notifyNative(url, title){
            try {
              if (window.EeTextMode && EeTextMode.onReaderNavigated) {
                EeTextMode.onReaderNavigated(url || '', title || '');
              }
            } catch (e) {}
          }

          function decodeHtml(buffer, contentType){
            var charset = '';
            var m = /charset=([^;]+)/i.exec(contentType || '');
            if (m) charset = m[1].trim().replace(/['"]/g, '');
            if (!charset) {
              try {
                var sniff = new TextDecoder('latin1').decode(buffer.slice(0, 1200));
                var m2 = /charset\s*=\s*["']?([\w-]+)/i.exec(sniff);
                if (m2) charset = m2[1];
              } catch (e) {}
            }
            charset = (charset || document.characterSet || 'utf-8').toLowerCase();
            if (charset === 'utf8') charset = 'utf-8';
            if (charset === 'gb2312' || charset === 'gbk') charset = 'gb18030';
            try { return new TextDecoder(charset).decode(buffer); }
            catch (e) { return new TextDecoder('utf-8').decode(buffer); }
          }

          function nextTarget(doc, href, live){
            var pag = parsePagination(doc, live);
            if (pag && pag.total > 1 && pag.cur < pag.total) {
              var pageUrl = inferPagedUrl(pag.cur + 1, href);
              return { kind: 'page', url: pageUrl, label: '下一页' };
            }
            var nextPageLink = findNavLink(doc, [/^下一页$/, /^下一頁$/, /^下页$/, /next page/i], href);
            var nextPageUrl = linkUrl(nextPageLink, href);
            if (nextPageUrl && sameSite(nextPageUrl, href)) {
              return { kind: 'page', url: nextPageUrl, label: '下一页' };
            }
            var nextChapterLink = findNavLink(doc, [/下一章/, /下章/, /next chapter/i], href);
            var nextChapterUrl = linkUrl(nextChapterLink, href);
            if (nextChapterUrl && sameSite(nextChapterUrl, href)) {
              return { kind: 'chapter', url: nextChapterUrl, label: '下一章' };
            }
            var inferred = inferNextChapterUrl(href);
            if (inferred) return { kind: 'chapter', url: inferred, label: '下一章' };
            if (nextChapterLink || (live && typeof window.urlpage === 'function')) {
              return { kind: 'chapter', url: '', label: '下一章', site: true };
            }
            return null;
          }

          function prevTarget(doc, href, live){
            var pag = parsePagination(doc, live);
            if (pag && pag.cur > 1) {
              return { kind: 'page', url: inferPagedUrl(pag.cur - 1, href), label: '上一页' };
            }
            var prevPageLink = findNavLink(doc, [/^上一页$/, /^上一頁$/, /^上页$/], href);
            var prevPageUrl = linkUrl(prevPageLink, href);
            if (prevPageUrl && sameSite(prevPageUrl, href)) {
              return { kind: 'page', url: prevPageUrl, label: '上一页' };
            }
            var prevChapterLink = findNavLink(doc, [/上一章/, /上章/, /previous chapter/i], href);
            var prevChapterUrl = linkUrl(prevChapterLink, href);
            if (prevChapterUrl && sameSite(prevChapterUrl, href)) {
              return { kind: 'chapter', url: prevChapterUrl, label: '上一章' };
            }
            var inferred = inferPrevChapterUrl(href);
            if (inferred) return { kind: 'chapter', url: inferred, label: '上一章' };
            if (prevChapterLink || (live && typeof window.urlpage === 'function')) {
              return { kind: 'chapter', url: '', label: '上一章', site: true };
            }
            return null;
          }

          function callSite(dir){
            try {
              if (typeof window.urlpage === 'function') {
                if (dir === 'catalog') window.urlpage();
                else window.urlpage(dir);
                return true;
              }
            } catch (e) {}
            var map = {
              next: [/下一页/, /下一頁/, /下一章/, /下章/, /next page/i, /next chapter/i],
              prev: [/上一页/, /上一頁/, /上一章/, /上章/, /prev page/i, /previous chapter/i],
              catalog: [/目录/, /目錄/, /书目/, /返回目录/]
            };
            var a = findNavLink(document, map[dir] || []);
            if (!a) return false;
            var href = a.getAttribute('href') || '';
            if (/^javascript:/i.test(href)) {
              a.click();
              return true;
            }
            var url = linkUrl(a);
            if (url && sameSite(url)) return go(url);
            a.click();
            return true;
          }

          function beginHold(){
            try {
              if (window.EeTextMode && EeTextMode.beginTransition) EeTextMode.beginTransition();
            } catch (e) {}
          }

          function endHold(){
            try {
              if (window.EeTextMode && EeTextMode.endTransition) EeTextMode.endTransition();
            } catch (e) {}
          }

          function navigateTarget(target, dir){
            if (!target) return false;
            if (target.url) return go(target.url);
            beginHold();
            return callSite(dir);
          }

          function fillReader(doc, root, href, live){
            var reader = ensureShell();
            if (!reader) return false;
            var pag = parsePagination(doc, live);
            var next = nextTarget(doc, href, live);
            var prev = prevTarget(doc, href, live);
            var paras = extractParagraphs(root);
            if (!paras.length) return false;
            reader.querySelector('.ee-novel-meta').textContent = pag && pag.total ? ('第 ' + pag.cur + '/' + pag.total + ' 页') : '';
            var body = reader.querySelector('.ee-novel-body');
            body.innerHTML = '';
            paras.forEach(function(line){
              var p = document.createElement('p');
              p.textContent = line;
              body.appendChild(p);
            });
            body.scrollTop = 0;
            var prevBtn = reader.querySelector('[data-act="prev"]');
            var nextBtn = reader.querySelector('[data-act="next"]');
            prevBtn.textContent = prev ? prev.label : '上一章';
            nextBtn.textContent = next ? next.label : '下一章';
            prevBtn.disabled = !prev;
            nextBtn.disabled = !next;
            setHint('');
            var runtime = reader.__eeRuntime;
            runtime.userMoved = false;
            runtime.readyAt = Date.now() + 1200;
            if (runtime.autoTimer) {
              clearTimeout(runtime.autoTimer);
              runtime.autoTimer = 0;
            }
            window.__eeTextMode = {
              novel: true,
              next: next,
              prev: prev,
              pagination: pag,
              href: href
            };
            endHold();
            return true;
          }

          function go(url){
            if (!url) return false;
            if (window.__eeTextModeNavigating) return true;
            window.__eeTextModeNavigating = true;
            beginHold();
            location.href = url;
            return true;
          }

          function ensureShell(){
            if (!document.body) return null;
            ensureStyle(readerCss());
            hideAds();
            blockPopups();
            installClickGuard();
            var reader = readerEl();
            if (reader) {
              var oldTitle = reader.querySelector('.ee-novel-title');
              if (oldTitle) oldTitle.remove();
              return reader;
            }
            reader = document.createElement('div');
            reader.id = READER_ID;
            reader.innerHTML =
              '<div class="ee-novel-meta"></div>' +
              '<div class="ee-novel-body"></div>' +
              '<div class="ee-novel-hint"></div>' +
              '<div class="ee-novel-bar">' +
                '<button type="button" data-act="prev" disabled>上一章</button>' +
                '<button type="button" data-act="catalog">目录</button>' +
                '<button type="button" data-act="next" disabled>下一章</button>' +
              '</div>';
            reader.__eeRuntime = { userMoved: false, readyAt: Date.now() + 1200, autoTimer: 0 };
            var body = reader.querySelector('.ee-novel-body');
            function armAutoNext(){
              var state = window.__eeTextMode || {};
              var next = state.next;
              var runtime = reader.__eeRuntime;
              if (!next || window.__eeTextModeNavigating) return;
              if (!runtime.userMoved || Date.now() < runtime.readyAt) return;
              if (body.clientHeight < 80) return;
              if (body.scrollHeight <= body.clientHeight + 24) return;
              var remain = body.scrollHeight - body.clientHeight - body.scrollTop;
              if (remain > 28) {
                if (!window.__eeTextModeNavigating) setHint('');
                if (runtime.autoTimer) { clearTimeout(runtime.autoTimer); runtime.autoTimer = 0; }
                return;
              }
              setHint(next.kind === 'page' ? '即将进入下一页' : '即将进入下一章');
              if (runtime.autoTimer) return;
              runtime.autoTimer = setTimeout(function(){
                runtime.autoTimer = 0;
                if (!runtime.userMoved || window.__eeTextModeNavigating) return;
                var stillRemain = body.scrollHeight - body.clientHeight - body.scrollTop;
                if (stillRemain > 28) return;
                navigateTarget(next, 'next');
              }, 700);
            }
            function markUserMoved(){ reader.__eeRuntime.userMoved = true; }
            body.addEventListener('scroll', armAutoNext, { passive: true });
            body.addEventListener('touchstart', markUserMoved, { passive: true });
            body.addEventListener('touchmove', markUserMoved, { passive: true });
            body.addEventListener('wheel', markUserMoved, { passive: true });
            reader.querySelector('.ee-novel-bar').addEventListener('click', function(ev){
              var btn = ev.target.closest('button');
              if (!btn || window.__eeTextModeNavigating) return;
              var act = btn.getAttribute('data-act');
              var state = window.__eeTextMode || {};
              if (act === 'next') navigateTarget(state.next, 'next');
              else if (act === 'prev') navigateTarget(state.prev, 'prev');
              else if (act === 'catalog') {
                beginHold();
                callSite('catalog');
              }
            });
            document.body.appendChild(reader);
            if (!window.__eeTextModePop) {
              window.__eeTextModePop = function(){
                if (!window.__eeTextMode || !window.__eeTextMode.novel) return;
                go(location.href);
              };
              window.addEventListener('popstate', window.__eeTextModePop);
            }
            return reader;
          }

          function applyLite(){
            var reader = readerEl();
            if (reader) reader.remove();
            ensureStyle(BASE_CSS);
            hideAds();
            blockPopups();
            window.__eeTextMode = { novel: false };
            endHold();
          }

          function boot(attempt){
            try {
              if (document.body) ensureShell();
              var root = contentRoot(document);
              if (isNovelPage(document, root, true) && fillReader(document, root, location.href, true)) {
                window.__eeTextModeBooting = false;
                return;
              }
              if (attempt < 10) {
                setTimeout(function(){ boot(attempt + 1); }, 220);
                return;
              }
              applyLite();
            } catch (e) {
              applyLite();
            }
            window.__eeTextModeBooting = false;
          }

          if (document.getElementById(READER_ID) && window.__eeTextMode && window.__eeTextMode.novel && !window.__eeTextModeNavigating) {
            window.__eeTextModeBooting = false;
            return;
          }
          boot(0);
        })();
    """.trimIndent()

    val REMOVE = """
        (function(){
          var reader = document.getElementById('$READER_ID');
          if (reader) reader.remove();
          var s = document.getElementById('$STYLE_ID');
          if (s) s.remove();
          if (window.__eeTextModeClickGuard) {
            document.removeEventListener('click', window.__eeTextModeClickGuard, true);
            document.removeEventListener('mouseup', window.__eeTextModeClickGuard, true);
            document.removeEventListener('touchend', window.__eeTextModeClickGuard, true);
            window.__eeTextModeClickGuard = null;
          }
          if (window.__eeTextModePop) {
            window.removeEventListener('popstate', window.__eeTextModePop);
            window.__eeTextModePop = null;
          }
          if (window.__eeTextModeOpenBlocked && window.__eeTextModeOpen) {
            window.open = window.__eeTextModeOpen;
          }
          window.__eeTextModeOpenBlocked = false;
          window.__eeTextModeBooting = false;
          window.__eeTextModeNavigating = false;
          window.__eeTextMode = null;
          document.documentElement.style.removeProperty('overflow');
          if (document.body) document.body.style.removeProperty('overflow');
        })();
    """.trimIndent()
}
