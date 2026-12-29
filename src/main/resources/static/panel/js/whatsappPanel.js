/* WhatsApp Bildirim Servisi Admin Panel Modülü (API anahtarları asla tarayıcıda tutulmaz) */
(function () {
    'use strict';

    const API_BASE = '/admin/whatsapp';
    const DEFAULT_COMMENT_TEMPLATE = '[{site}] Yeni yorum ({gonderen})\n{icerik}: {ozet}';
    const DEFAULT_REPORT_TEMPLATE = '[{site}] Kullanıcı bildirimi\n{bildiren} → {bildirilen}: {ozet}';
    let initialized = false;
    let qrTimer = null;
    let historyPage = 1;

    function esc(val) {
        if (val === null || val === undefined) return '';
        return String(val)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    function showBanner(text, type) {
        const el = document.getElementById('waBanner');
        if (!el) return;
        el.className = 'wa-banner is-visible ' + (type === 'ok' ? 'wa-ok' : type === 'warn' ? 'wa-warn' : 'wa-err');
        el.innerHTML = `<i class="fas ${type === 'ok' ? 'fa-check-circle' : type === 'warn' ? 'fa-exclamation-triangle' : 'fa-times-circle'}"></i><span>${esc(text)}</span>`;
    }

    function clearBanner() {
        const el = document.getElementById('waBanner');
        if (el) el.className = 'wa-banner';
    }

    function fmtDate(iso) {
        if (!iso) return '-';
        try {
            return new Date(iso).toLocaleString('tr-TR', { timeZone: 'Europe/Istanbul' });
        } catch {
            return String(iso);
        }
    }

    function formatApiError(data, status) {
        if (!data) return `HTTP ${status}`;
        const d = data.detail !== undefined ? data.detail : data.message;
        if (typeof d === 'string' && d.trim()) return d;
        if (Array.isArray(d) && d.length) {
            return d.map(item => {
                if (typeof item === 'string') return item;
                if (item && typeof item === 'object') {
                    const field = Array.isArray(item.loc) ? item.loc[item.loc.length - 1] : '';
                    return field ? `${field}: ${item.msg || JSON.stringify(item)}` : (item.msg || JSON.stringify(item));
                }
                return String(item);
            }).join(' | ');
        }
        if (d && typeof d === 'object') {
            return d.message || d.msg || JSON.stringify(d);
        }
        return `HTTP ${status}`;
    }

    async function apiFetch(path, options) {
        const opts = Object.assign({ credentials: 'same-origin', headers: {} }, options || {});
        if (opts.body && !opts.headers['Content-Type']) {
            opts.headers['Content-Type'] = 'application/json';
        }
        const res = await fetch(API_BASE + path, opts);
        let data = {};
        try {
            data = await res.json();
        } catch {
            data = {};
        }
        if (!res.ok) {
            throw new Error(formatApiError(data, res.status));
        }
        return data;
    }

    function stopQrPolling() {
        if (qrTimer) {
            clearInterval(qrTimer);
            qrTimer = null;
        }
    }

    async function loadStatus() {
        const stateEl = document.getElementById('waConnBadge');
        const sessEl = document.getElementById('waSessionName');
        const accEl = document.getElementById('waAccountInfo');
        const qPending = document.getElementById('waCountPending');
        const qAccepted = document.getElementById('waCountAccepted');
        const qDelivered = document.getElementById('waCountDelivered');
        const qFailed = document.getElementById('waCountFailed');
        const qUnknown = document.getElementById('waCountUnknown');

        try {
            const data = await apiFetch('/status');
            if (data.connected) {
                stateEl.innerHTML = `<span class="wa-badge wa-badge-connected"><i class="fas fa-circle"></i> Bağlı (${esc(data.whatsapp_state)})</span>`;
                stopQrPolling();
            } else if (data.waha_reachable) {
                stateEl.innerHTML = `<span class="wa-badge wa-badge-warning"><i class="fas fa-qrcode"></i> Eşleşme Bekleniyor (${esc(data.whatsapp_state)})</span>`;
            } else {
                stateEl.innerHTML = `<span class="wa-badge wa-badge-disconnected"><i class="fas fa-plug-circle-xmark"></i> WAHA Erişilemiyor</span>`;
            }
            if (sessEl) sessEl.textContent = data.session || '-';
            if (accEl) {
                if (data.account && (data.account.pushName || data.account.id)) {
                    accEl.textContent = `${data.account.pushName || ''} (${data.account.id || ''})`.trim();
                } else {
                    accEl.textContent = data.detail || 'Bağlı hesap bilgisi yok';
                }
            }
            const q = data.queue || {};
            if (qPending) qPending.textContent = (q.pending || 0) + (q.retrying || 0) + (q.processing || 0);
            if (qAccepted) qAccepted.textContent = q.accepted || 0;
            if (qDelivered) qDelivered.textContent = q.delivered || 0;
            if (qFailed) qFailed.textContent = q.failed || 0;
            if (qUnknown) qUnknown.textContent = q.unknown || 0;
        } catch (err) {
            stateEl.innerHTML = `<span class="wa-badge wa-badge-disconnected"><i class="fas fa-circle-xmark"></i> Servis Kapalı</span>`;
            if (accEl) accEl.textContent = err.message;
            showBanner(err.message, 'err');
        }
    }

    async function fetchQr(autoPoll) {
        const box = document.getElementById('waQrBox');
        if (!box) return;
        box.innerHTML = `<span style="color:rgba(255,255,255,0.7);"><i class="fas fa-spinner fa-spin"></i> QR kodu alınıyor...</span>`;
        try {
            const qr = await apiFetch('/qr');
            if ((qr.ok || qr.available) && qr.image_base64) {
                box.innerHTML = `
                    <img src="${esc(qr.image_base64)}" alt="WhatsApp QR Kodu">
                    <span style="color:#fde68a;font-size:0.85rem;">Telefonunuzdan WhatsApp → Bağlı Cihazlar ile okutun.</span>
                `;
                if (autoPoll && !qrTimer) {
                    qrTimer = setInterval(async () => {
                        await loadStatus();
                        const badge = document.getElementById('waConnBadge');
                        if (badge && badge.textContent.includes('Bağlı (')) {
                            stopQrPolling();
                            box.innerHTML = `<span style="color:#86efac;"><i class="fas fa-check-circle"></i> WhatsApp hesabı başarıyla bağlandı!</span>`;
                        }
                    }, 5000);
                }
            } else {
                box.innerHTML = `<span style="color:rgba(255,255,255,0.72);">${esc(qr.detail || qr.error || 'QR kodu şu anda alınamadı. Önce oturumu başlatın.')}</span>`;
            }
        } catch (err) {
            box.innerHTML = `<span style="color:#fca5a5;">${esc(err.message)}</span>`;
        }
    }

    async function sessionAction(action) {
        clearBanner();
        if (action === 'logout' && !confirm('WhatsApp oturumundan çıkış yapmak istediğinize emin misiniz? Tekrar QR okutmanız gerekir.')) {
            return;
        }
        try {
            await apiFetch(`/session/${action}`, { method: 'POST' });
            showBanner(`Oturum işlemi gönderildi: ${action}`, 'ok');
            await loadStatus();
            if (action === 'start' || action === 'restart') {
                setTimeout(() => fetchQr(true), 1200);
            }
            if (action === 'stop' || action === 'logout') {
                stopQrPolling();
            }
        } catch (err) {
            showBanner(err.message, 'err');
        }
    }

    async function loadSettings() {
        try {
            const s = await apiFetch('/settings');
            const setVal = (id, v) => {
                const el = document.getElementById(id);
                if (el && v !== undefined && v !== null) el.value = v;
            };
            setVal('waSetDefaultRecipient', s.default_recipient);
            setVal('waSetAdminPhone', s.admin_phone);
            setVal('waSetAlertGroup', s.server_alert_group_id);
            setVal('waSetAlertGroupAlias', s.alert_group_alias || 'ekip');
            const autoChk = document.getElementById('waSetAutoNotify');
            if (autoChk) autoChk.checked = s.auto_notify_enabled !== false;
            setVal('waSetDedup', s.deduplication_seconds);
            setVal('waSetMaxRetries', s.max_retries);
            setVal('waSetRateLimit', s.rate_limit_per_minute);
            setVal('waSetMsgRetention', s.message_retention_days);
            setVal('waSetLogRetention', s.log_retention_days);
            setVal('waSetSession', s.waha_session);
            setVal('waSetServerName', s.server_name);
            setVal('waSetCommentTemplate', s.comment_template || DEFAULT_COMMENT_TEMPLATE);
            setVal('waSetReportTemplate', s.report_template || DEFAULT_REPORT_TEMPLATE);
        } catch (err) {
            showBanner(err.message, 'err');
        }
    }

    async function saveSettings(e) {
        e.preventDefault();
        clearBanner();
        const intOrUndef = (id) => {
            const raw = document.getElementById(id)?.value;
            const n = parseInt(raw, 10);
            return Number.isFinite(n) ? n : undefined;
        };
        const payload = {
            default_recipient: document.getElementById('waSetDefaultRecipient').value.trim(),
            admin_phone: document.getElementById('waSetAdminPhone').value.trim(),
            server_alert_group_id: document.getElementById('waSetAlertGroup').value.trim(),
            alert_group_alias: document.getElementById('waSetAlertGroupAlias')?.value.trim() || 'ekip',
            auto_notify_enabled: document.getElementById('waSetAutoNotify')?.checked !== false,
            deduplication_seconds: intOrUndef('waSetDedup'),
            max_retries: intOrUndef('waSetMaxRetries'),
            rate_limit_per_minute: intOrUndef('waSetRateLimit'),
            message_retention_days: intOrUndef('waSetMsgRetention'),
            log_retention_days: intOrUndef('waSetLogRetention'),
            waha_session: document.getElementById('waSetSession').value.trim(),
            server_name: document.getElementById('waSetServerName').value.trim(),
            comment_template: document.getElementById('waSetCommentTemplate')?.value.trim() || DEFAULT_COMMENT_TEMPLATE,
            report_template: document.getElementById('waSetReportTemplate')?.value.trim() || DEFAULT_REPORT_TEMPLATE
        };
        try {
            await apiFetch('/settings', { method: 'PUT', body: JSON.stringify(payload) });
            showBanner('WhatsApp servis ayarları kaydedildi.', 'ok');
            await loadStatus();
        } catch (err) {
            showBanner(err.message, 'err');
        }
    }

    async function loadRecipients() {
        const tbody = document.getElementById('waRecipientsBody');
        if (!tbody) return;
        try {
            const rows = await apiFetch('/recipients');
            if (!rows.length) {
                tbody.innerHTML = `<tr><td colspan="5" style="text-align:center;color:rgba(255,255,255,0.5);">Henüz tanımlı alıcı yok.</td></tr>`;
                return;
            }
            tbody.innerHTML = rows.map(r => `
                <tr>
                    <td><strong>${esc(r.alias)}</strong></td>
                    <td>${esc(r.phone)}</td>
                    <td>${esc(r.display_name || '-')}</td>
                    <td>${r.enabled ? '<span class="wa-status-pill wa-st-delivered">Aktif</span>' : '<span class="wa-status-pill wa-st-failed">Pasif</span>'}</td>
                    <td>
                        <button type="button" class="wa-btn wa-btn-danger wa-btn-sm" data-del-recipient="${esc(r.alias)}">
                            <i class="fas fa-trash"></i> Sil
                        </button>
                    </td>
                </tr>
            `).join('');
            tbody.querySelectorAll('[data-del-recipient]').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const alias = btn.getAttribute('data-del-recipient');
                    if (!confirm(`"${alias}" alıcısını silmek istiyor musunuz?`)) return;
                    try {
                        await apiFetch('/recipients/' + encodeURIComponent(alias), { method: 'DELETE' });
                        showBanner('Alıcı silindi.', 'ok');
                        await loadRecipients();
                    } catch (err) {
                        showBanner(err.message, 'err');
                    }
                });
            });
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="5" style="text-align:center;color:#fca5a5;">${esc(err.message)}</td></tr>`;
        }
    }

    async function saveRecipient(e) {
        e.preventDefault();
        clearBanner();
        const payload = {
            alias: document.getElementById('waRecAlias').value.trim(),
            phone: document.getElementById('waRecPhone').value.trim(),
            display_name: document.getElementById('waRecName').value.trim(),
            enabled: document.getElementById('waRecEnabled').checked
        };
        try {
            await apiFetch('/recipients', { method: 'POST', body: JSON.stringify(payload) });
            e.target.reset();
            document.getElementById('waRecEnabled').checked = true;
            showBanner('Alıcı kaydedildi.', 'ok');
            await loadRecipients();
        } catch (err) {
            showBanner(err.message, 'err');
        }
    }

    async function loadGroupAliases() {
        const tbody = document.getElementById('waGroupsBody');
        if (!tbody) return;
        try {
            const rows = await apiFetch('/group-aliases');
            if (!rows.length) {
                tbody.innerHTML = `<tr><td colspan="5" style="text-align:center;color:rgba(255,255,255,0.5);">Henüz tanımlı grup takma adı yok.</td></tr>`;
                return;
            }
            tbody.innerHTML = rows.map(g => `
                <tr>
                    <td><strong>${esc(g.alias)}</strong></td>
                    <td><code>${esc(g.group_id)}</code></td>
                    <td>${esc(g.display_name || '-')}</td>
                    <td>${g.enabled ? '<span class="wa-status-pill wa-st-delivered">Aktif</span>' : '<span class="wa-status-pill wa-st-failed">Pasif</span>'}</td>
                    <td>
                        <button type="button" class="wa-btn wa-btn-danger wa-btn-sm" data-del-group="${esc(g.alias)}">
                            <i class="fas fa-trash"></i> Sil
                        </button>
                    </td>
                </tr>
            `).join('');
            tbody.querySelectorAll('[data-del-group]').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const alias = btn.getAttribute('data-del-group');
                    if (!confirm(`"${alias}" grubunu silmek istiyor musunuz?`)) return;
                    try {
                        await apiFetch('/group-aliases/' + encodeURIComponent(alias), { method: 'DELETE' });
                        showBanner('Grup takma adı silindi.', 'ok');
                        await loadGroupAliases();
                    } catch (err) {
                        showBanner(err.message, 'err');
                    }
                });
            });
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="5" style="text-align:center;color:#fca5a5;">${esc(err.message)}</td></tr>`;
        }
    }

    async function saveGroupAlias(e) {
        e.preventDefault();
        clearBanner();
        const payload = {
            alias: document.getElementById('waGrpAlias').value.trim(),
            group_id: document.getElementById('waGrpId').value.trim(),
            display_name: document.getElementById('waGrpName').value.trim(),
            enabled: document.getElementById('waGrpEnabled').checked
        };
        try {
            await apiFetch('/group-aliases', { method: 'POST', body: JSON.stringify(payload) });
            e.target.reset();
            document.getElementById('waGrpEnabled').checked = true;
            showBanner('Grup takma adı kaydedildi.', 'ok');
            await loadGroupAliases();
        } catch (err) {
            showBanner(err.message, 'err');
        }
    }

    async function loadWahaGroups() {
        const box = document.getElementById('waLiveGroupsWrap');
        if (!box) return;
        box.innerHTML = `<span style="color:rgba(255,255,255,0.65);"><i class="fas fa-spinner fa-spin"></i> Bağlı hesaptaki gruplar çekiliyor...</span>`;
        try {
            const data = await apiFetch('/groups?includeWaha=true');
            if (!data.waha_supported || !Array.isArray(data.waha_groups) || !data.waha_groups.length) {
                box.innerHTML = `<span style="color:#fde68a;">${esc(data.waha_error || 'Bağlı gruptan kayıt bulunamadı veya oturum bağlı değil.')}</span>`;
                return;
            }
            box.innerHTML = `<div class="wa-table-wrap"><table class="admin-table"><thead><tr><th>Grup Adı</th><th>Grup ID</th><th></th></tr></thead><tbody>` +
                data.waha_groups.map(g => `
                    <tr>
                        <td>${esc(g.name || '-')}</td>
                        <td><code>${esc(g.id || '')}</code></td>
                        <td><button type="button" class="wa-btn wa-btn-sm" data-pick-gid="${esc(g.id || '')}" data-pick-name="${esc(g.name || '')}">Seç</button></td>
                    </tr>
                `).join('') + `</tbody></table></div>`;
            box.querySelectorAll('[data-pick-gid]').forEach(btn => {
                btn.addEventListener('click', () => {
                    document.getElementById('waGrpId').value = btn.getAttribute('data-pick-gid');
                    document.getElementById('waGrpName').value = btn.getAttribute('data-pick-name');
                });
            });
        } catch (err) {
            box.innerHTML = `<span style="color:#fca5a5;">${esc(err.message)}</span>`;
        }
    }

    async function loadQueueAndHistory(page) {
        if (page) historyPage = page;
        const qBody = document.getElementById('waQueueBody');
        const hBody = document.getElementById('waHistoryBody');
        const sourceFilter = document.getElementById('waHistorySourceFilter')?.value || '';
        const statusFilter = document.getElementById('waHistoryStatusFilter')?.value || '';
        const levelFilter = document.getElementById('waHistoryLevelFilter')?.value || '';

        if (qBody) {
            try {
                const q = await apiFetch('/queue?limit=50');
                const items = q.items || [];
                if (!items.length) {
                    qBody.innerHTML = `<tr><td colspan="6" style="text-align:center;color:rgba(255,255,255,0.5);">Bekleyen mesaj yok.</td></tr>`;
                } else {
                    qBody.innerHTML = items.map(m => `
                        <tr>
                            <td>${esc(m.source)}</td>
                            <td>${esc(m.recipient_alias)}</td>
                            <td><span class="wa-status-pill wa-st-${esc(m.status)}">${esc(m.status)}</span></td>
                            <td>${m.attempts}/${m.max_retries}</td>
                            <td>${esc(fmtDate(m.next_attempt_at))}</td>
                            <td>
                                ${(m.status === 'pending' || m.status === 'retrying') ? `<button type="button" class="wa-btn wa-btn-danger wa-btn-sm" data-cancel-id="${esc(m.id)}">İptal</button>` : '-'}
                            </td>
                        </tr>
                    `).join('');
                    qBody.querySelectorAll('[data-cancel-id]').forEach(btn => {
                        btn.addEventListener('click', async () => {
                            try {
                                await apiFetch('/messages/' + encodeURIComponent(btn.getAttribute('data-cancel-id')) + '/cancel', { method: 'POST' });
                                showBanner('Mesaj iptal edildi.', 'ok');
                                await loadQueueAndHistory();
                                await loadStatus();
                            } catch (err) {
                                showBanner(err.message, 'err');
                            }
                        });
                    });
                }
            } catch (err) {
                qBody.innerHTML = `<tr><td colspan="6" style="text-align:center;color:#fca5a5;">${esc(err.message)}</td></tr>`;
            }
        }

        if (hBody) {
            try {
                const params = new URLSearchParams({ page: String(historyPage), pageSize: '20' });
                if (sourceFilter) params.set('source', sourceFilter);
                if (statusFilter) params.set('status', statusFilter);
                if (levelFilter) params.set('level', levelFilter);
                const h = await apiFetch('/history?' + params.toString());
                const items = h.items || [];
                const pageInfo = document.getElementById('waHistoryPageInfo');
                if (pageInfo) pageInfo.textContent = `Sayfa ${h.page} / ${h.total_pages} (Toplam: ${h.total})`;
                document.getElementById('waHistPrevBtn').disabled = h.page <= 1;
                document.getElementById('waHistNextBtn').disabled = h.page >= h.total_pages;

                if (!items.length) {
                    hBody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:rgba(255,255,255,0.5);">Kayıt bulunamadı.</td></tr>`;
                } else {
                    hBody.innerHTML = items.map(m => `
                        <tr>
                            <td>${esc(fmtDate(m.created_at))}</td>
                            <td>${esc(m.source)}</td>
                            <td>${esc(m.level)}</td>
                            <td>${esc(m.recipient_alias)}</td>
                            <td><span class="wa-status-pill wa-st-${esc(m.status)}">${esc(m.status)}</span></td>
                            <td>${esc(m.last_error || (m.suppressed_count ? `Baskılanan: ${m.suppressed_count}` : '-'))}</td>
                            <td>
                                ${['failed', 'cancelled', 'unknown'].includes(m.status) ? `<button type="button" class="wa-btn wa-btn-sm" data-retry-id="${esc(m.id)}"><i class="fas fa-rotate-right"></i> Tekrar</button>` : '-'}
                            </td>
                        </tr>
                    `).join('');
                    hBody.querySelectorAll('[data-retry-id]').forEach(btn => {
                        btn.addEventListener('click', async () => {
                            try {
                                await apiFetch('/retry/' + encodeURIComponent(btn.getAttribute('data-retry-id')), { method: 'POST' });
                                showBanner('Mesaj yeniden kuyruğa eklendi.', 'ok');
                                await loadQueueAndHistory();
                                await loadStatus();
                            } catch (err) {
                                showBanner(err.message, 'err');
                            }
                        });
                    });
                }
            } catch (err) {
                hBody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:#fca5a5;">${esc(err.message)}</td></tr>`;
            }
        }
    }

    async function sendTestMessage(e) {
        e.preventDefault();
        clearBanner();
        const mode = document.getElementById('waTestMode').value;
        const source = document.getElementById('waTestSource')?.value || 'WDI-PANEL';
        const target = document.getElementById('waTestTarget').value.trim();
        const level = document.getElementById('waTestLevel').value;
        const title = document.getElementById('waTestTitle').value.trim() || 'Test Bildirimi';
        const message = document.getElementById('waTestMessage').value.trim();
        if (!target || !message) {
            showBanner('Hedef ve mesaj alanları zorunludur.', 'warn');
            return;
        }
        try {
            let endpoint = '/test/notify';
            let payload = { level, title, message, recipient: target, source };
            if (mode === 'direct') {
                endpoint = '/test/send';
                payload = { recipient: target, message, source };
            } else if (mode === 'group') {
                endpoint = '/test/send-group';
                payload = { group: target, message, source };
            }
            const res = await apiFetch(endpoint, { method: 'POST', body: JSON.stringify(payload) });
            showBanner(`Kuyruğa alındı (${res.status}${res.message_id ? ' • ID: ' + res.message_id : ''}).`, 'ok');
            await loadStatus();
        } catch (err) {
            showBanner(err.message, 'err');
        }
    }

    async function loadAuditLogs() {
        const tbody = document.getElementById('waAuditBody');
        if (!tbody) return;
        try {
            const rows = await apiFetch('/audit-logs?limit=50');
            if (!rows.length) {
                tbody.innerHTML = `<tr><td colspan="5" style="text-align:center;color:rgba(255,255,255,0.5);">Denetim kaydı yok.</td></tr>`;
                return;
            }
            tbody.innerHTML = rows.map(a => `
                <tr>
                    <td>${esc(fmtDate(a.created_at))}</td>
                    <td>${esc(a.actor)}</td>
                    <td><code>${esc(a.action)}</code></td>
                    <td>${esc(a.target || '-')}</td>
                    <td>${esc(a.detail || '-')}</td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="5" style="text-align:center;color:#fca5a5;">${esc(err.message)}</td></tr>`;
        }
    }

    function activateSubtab(name) {
        document.querySelectorAll('.wa-subtab-btn').forEach(b => b.classList.toggle('active', b.getAttribute('data-wa-tab') === name));
        document.querySelectorAll('.wa-tab-pane').forEach(p => p.classList.toggle('active', p.id === 'wa-tab-' + name));
        if (name === 'connection') loadStatus();
        else if (name === 'settings') loadSettings();
        else if (name === 'recipients') { loadRecipients(); loadGroupAliases(); }
        else if (name === 'queue') loadQueueAndHistory(1);
        else if (name === 'audit') loadAuditLogs();
    }

    function initOnce() {
        if (initialized) {
            loadStatus();
            return;
        }
        initialized = true;

        document.querySelectorAll('.wa-subtab-btn').forEach(btn => {
            btn.addEventListener('click', () => activateSubtab(btn.getAttribute('data-wa-tab')));
        });

        document.getElementById('waRefreshStatusBtn')?.addEventListener('click', loadStatus);
        document.getElementById('waFetchQrBtn')?.addEventListener('click', () => fetchQr(true));
        document.getElementById('waSessStartBtn')?.addEventListener('click', () => sessionAction('start'));
        document.getElementById('waSessStopBtn')?.addEventListener('click', () => sessionAction('stop'));
        document.getElementById('waSessRestartBtn')?.addEventListener('click', () => sessionAction('restart'));
        document.getElementById('waSessLogoutBtn')?.addEventListener('click', () => sessionAction('logout'));

        document.getElementById('waSettingsForm')?.addEventListener('submit', saveSettings);
        document.getElementById('waResetCommentTplBtn')?.addEventListener('click', () => {
            const el = document.getElementById('waSetCommentTemplate');
            if (el) el.value = DEFAULT_COMMENT_TEMPLATE;
        });
        document.getElementById('waResetReportTplBtn')?.addEventListener('click', () => {
            const el = document.getElementById('waSetReportTemplate');
            if (el) el.value = DEFAULT_REPORT_TEMPLATE;
        });
        document.getElementById('waRecipientForm')?.addEventListener('submit', saveRecipient);
        document.getElementById('waGroupForm')?.addEventListener('submit', saveGroupAlias);
        document.getElementById('waLoadWahaGroupsBtn')?.addEventListener('click', loadWahaGroups);
        document.getElementById('waTestForm')?.addEventListener('submit', sendTestMessage);

        document.getElementById('waRefreshQueueBtn')?.addEventListener('click', () => loadQueueAndHistory());
        document.getElementById('waHistorySourceFilter')?.addEventListener('change', () => loadQueueAndHistory(1));
        document.getElementById('waHistoryStatusFilter')?.addEventListener('change', () => loadQueueAndHistory(1));
        document.getElementById('waHistoryLevelFilter')?.addEventListener('change', () => loadQueueAndHistory(1));
        document.getElementById('waHistPrevBtn')?.addEventListener('click', () => loadQueueAndHistory(Math.max(1, historyPage - 1)));
        document.getElementById('waHistNextBtn')?.addEventListener('click', () => loadQueueAndHistory(historyPage + 1));
        document.getElementById('waRefreshAuditBtn')?.addEventListener('click', loadAuditLogs);

        loadStatus();
    }

    document.addEventListener('DOMContentLoaded', () => {
        const navLink = document.querySelector('.nav-link[data-section="whatsapp-section"]');
        if (navLink) {
            navLink.addEventListener('click', () => initOnce());
        }
    });
})();
