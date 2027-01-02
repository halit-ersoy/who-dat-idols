(function () {
    'use strict';

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    function formatDate(value) {
        if (!value) return '-';
        try {
            return new Date(value).toLocaleString('tr-TR', {
                day: '2-digit',
                month: '2-digit',
                year: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch (e) {
            return String(value);
        }
    }

    function canViewAccountLinks() {
        const roles = (window.currentAdmin && Array.isArray(window.currentAdmin.roles))
            ? window.currentAdmin.roles
            : [];
        return roles.includes('ROLE_SUPER_ADMIN')
            || roles.includes('ROLE_KURUCU')
            || roles.includes('ROLE_GELISTIRICI');
    }

    function riskBadge(level, score) {
        if (level === 'HIGH') {
            return `<span style="display:inline-flex;align-items:center;gap:4px;padding:3px 9px;border-radius:999px;font-size:0.75rem;font-weight:700;background:rgba(239,68,68,0.18);color:#fca5a5;border:1px solid rgba(239,68,68,0.45);"><i class="fas fa-triangle-exclamation"></i> Yüksek (${score})</span>`;
        }
        if (level === 'MEDIUM') {
            return `<span style="display:inline-flex;align-items:center;gap:4px;padding:3px 9px;border-radius:999px;font-size:0.75rem;font-weight:700;background:rgba(245,158,11,0.18);color:#fcd34d;border:1px solid rgba(245,158,11,0.45);"><i class="fas fa-circle-exclamation"></i> Orta (${score})</span>`;
        }
        return `<span style="display:inline-flex;align-items:center;gap:4px;padding:3px 9px;border-radius:999px;font-size:0.75rem;font-weight:700;background:rgba(148,163,184,0.16);color:#cbd5e1;border:1px solid rgba(148,163,184,0.35);">Düşük (${score})</span>`;
    }

    function accountStatusBadge(acc) {
        if (!acc) return '';
        if (acc.isBanned) {
            return '<span style="display:inline-block;padding:2px 6px;border-radius:4px;font-size:0.68rem;font-weight:700;background:#dc3545;color:#fff;">Yasaklı</span>';
        }
        if (acc.isDeleted) {
            return '<span style="display:inline-block;padding:2px 6px;border-radius:4px;font-size:0.68rem;font-weight:700;background:#64748b;color:#fff;">Silinmiş</span>';
        }
        return '<span style="display:inline-block;padding:2px 6px;border-radius:4px;font-size:0.68rem;font-weight:700;background:rgba(16,185,129,0.22);color:#6ee7b7;border:1px solid rgba(16,185,129,0.35);">Aktif</span>';
    }

    function decisionBadge(status) {
        if (status === 'CONFIRMED') {
            return '<span style="display:inline-block;padding:2px 8px;border-radius:999px;font-size:0.72rem;font-weight:700;background:rgba(239,68,68,0.2);color:#fca5a5;">Aynı Kişi</span>';
        }
        if (status === 'DISMISSED') {
            return '<span style="display:inline-block;padding:2px 8px;border-radius:999px;font-size:0.72rem;font-weight:700;background:rgba(100,116,139,0.25);color:#cbd5e1;">Yoksayıldı</span>';
        }
        return '<span style="display:inline-block;padding:2px 8px;border-radius:999px;font-size:0.72rem;font-weight:700;background:rgba(59,130,246,0.16);color:#93c5fd;">İncelenmedi</span>';
    }

    function renderAccountCell(acc, onDetail) {
        const nick = escapeHtml(acc.nickname || '-');
        const email = escapeHtml(acc.email || '-');
        const role = escapeHtml(acc.role || 'USER');
        const div = document.createElement('div');
        div.style.cssText = 'display:flex;flex-direction:column;gap:3px;min-width:140px;';
        div.innerHTML = `
            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                <strong style="color:#fff;font-size:0.9rem;">${nick}</strong>
                ${accountStatusBadge(acc)}
            </div>
            <span style="color:#94a3b8;font-size:0.75rem;word-break:break-all;">${email}</span>
            <span style="color:#64748b;font-size:0.72rem;">Rol: ${role}</span>
        `;
        const link = document.createElement('button');
        link.type = 'button';
        link.textContent = 'Detay / Geçmiş';
        link.style.cssText = 'margin-top:2px;align-self:flex-start;background:transparent;border:none;padding:0;color:#60a5fa;font-size:0.73rem;cursor:pointer;text-decoration:underline;';
        link.addEventListener('click', () => onDetail(acc.userId, acc.nickname || ''));
        div.appendChild(link);
        return div;
    }

    function updateSidebarBadge(bannedWithActive) {
        const badge = document.getElementById('sidebar-account-links-badge');
        if (!badge) return;
        const count = Number(bannedWithActive || 0);
        if (count > 0) {
            badge.textContent = String(count);
            badge.style.display = 'inline-block';
        } else {
            badge.style.display = 'none';
        }
    }

    window.fetchAccountLinksClusters = function () {
        if (!canViewAccountLinks()) return;

        const minLevel = document.getElementById('accountLinksLevelFilter')?.value || 'ALL';
        const includeDismissed = Boolean(document.getElementById('accountLinksIncludeDismissed')?.checked);
        const onlyWithBanned = Boolean(document.getElementById('accountLinksOnlyBanned')?.checked);
        const search = document.getElementById('accountLinksSearchInput')?.value?.trim() || '';

        const params = new URLSearchParams({
            minLevel,
            includeDismissed: String(includeDismissed),
            onlyWithBanned: String(onlyWithBanned),
            search
        });

        const tbody = document.getElementById('accountLinksTableBody');
        if (tbody) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;padding:24px;color:#94a3b8;"><i class="fas fa-spinner fa-spin"></i> Yükleniyor...</td></tr>';
        }

        fetch(`/admin/account-links/clusters?${params.toString()}`)
            .then(async res => {
                if (!res.ok) throw new Error(`HTTP ${res.status}`);
                return res.json();
            })
            .then(data => {
                const summary = data.summary || {};
                const trackedEl = document.getElementById('alStatTrackedUsers');
                const flaggedEl = document.getElementById('alStatFlaggedPairs');
                const highEl = document.getElementById('alStatHighRisk');
                const bannedLinkedEl = document.getElementById('alStatBannedLinked');

                if (trackedEl) trackedEl.textContent = String(summary.trackedUsers ?? 0);
                if (flaggedEl) flaggedEl.textContent = String(summary.totalFlaggedPairs ?? 0);
                if (highEl) highEl.textContent = String(summary.highRiskPairs ?? 0);
                if (bannedLinkedEl) bannedLinkedEl.textContent = String(summary.bannedWithActiveLinked ?? 0);
                updateSidebarBadge(summary.bannedWithActiveLinked);

                if (!tbody) return;
                tbody.innerHTML = '';
                const pairs = Array.isArray(data.pairs) ? data.pairs : [];
                if (pairs.length === 0) {
                    const tr = document.createElement('tr');
                    tr.innerHTML = '<td colspan="6" style="text-align:center;padding:28px;color:#94a3b8;">Bu filtreye uygun ilişkili hesap eşleşmesi bulunamadı. Yeni girişler ve aktif oturumlar otomatik olarak kaydedildikçe burada görünecektir.</td>';
                    tbody.appendChild(tr);
                    return;
                }

                pairs.forEach(pair => {
                    const tr = document.createElement('tr');
                    if (pair.hasBannedAndActive && pair.decisionStatus !== 'DISMISSED') {
                        tr.style.background = 'rgba(239,68,68,0.08)';
                    }

                    const tdA = document.createElement('td');
                    tdA.appendChild(renderAccountCell(pair.accountA, window.openAccountLinkDetail));

                    const tdB = document.createElement('td');
                    tdB.appendChild(renderAccountCell(pair.accountB, window.openAccountLinkDetail));

                    const tdEvidence = document.createElement('td');
                    const reasonsHtml = (pair.reasons || [])
                        .map(r => `<span style="display:inline-block;padding:2px 7px;margin:2px 4px 2px 0;border-radius:6px;font-size:0.72rem;background:rgba(255,255,255,0.06);color:#e2e8f0;border:1px solid rgba(255,255,255,0.1);">${escapeHtml(r)}</span>`)
                        .join('');
                    const platformsHtml = (pair.platforms || [])
                        .map(p => p === 'bldizi'
                            ? '<span style="display:inline-block;padding:1px 6px;margin-right:4px;border-radius:4px;font-size:0.68rem;font-weight:700;background:rgba(236,72,153,0.2);color:#f9a8d4;">BLDizi</span>'
                            : '<span style="display:inline-block;padding:1px 6px;margin-right:4px;border-radius:4px;font-size:0.68rem;font-weight:700;background:rgba(16,185,129,0.2);color:#6ee7b7;">WDI</span>')
                        .join('');
                    tdEvidence.innerHTML = `
                        <div style="margin-bottom:5px;display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                            ${riskBadge(pair.riskLevel, pair.score)}
                            ${platformsHtml}
                        </div>
                        <div style="line-height:1.5;">${reasonsHtml}</div>
                    `;

                    const tdLast = document.createElement('td');
                    tdLast.style.cssText = 'white-space:nowrap;font-size:0.8rem;color:#cbd5e1;';
                    tdLast.textContent = formatDate(pair.lastSeenAt);

                    const tdStatus = document.createElement('td');
                    tdStatus.innerHTML = decisionBadge(pair.decisionStatus);
                    if (pair.decisionNote) {
                        const noteEl = document.createElement('div');
                        noteEl.style.cssText = 'font-size:0.7rem;color:#94a3b8;margin-top:4px;max-width:160px;';
                        noteEl.textContent = pair.decisionNote;
                        tdStatus.appendChild(noteEl);
                    }

                    const tdActions = document.createElement('td');
                    const actWrap = document.createElement('div');
                    actWrap.style.cssText = 'display:flex;flex-wrap:wrap;gap:6px;';

                    const canBanEither = !pair.accountA.isBanned || !pair.accountB.isBanned;
                    if (canBanEither) {
                        const banBtn = document.createElement('button');
                        banBtn.type = 'button';
                        banBtn.className = 'btn btn-sm';
                        banBtn.style.cssText = 'background:rgba(220,53,69,0.22);color:#fca5a5;border:1px solid rgba(220,53,69,0.45);padding:5px 9px;font-size:0.74rem;border-radius:6px;cursor:pointer;';
                        banBtn.innerHTML = '<i class="fas fa-ban"></i> Birlikte Yasakla';
                        banBtn.addEventListener('click', () => handleBanPair(pair));
                        actWrap.appendChild(banBtn);
                    }

                    if (pair.decisionStatus !== 'CONFIRMED') {
                        const confirmBtn = document.createElement('button');
                        confirmBtn.type = 'button';
                        confirmBtn.style.cssText = 'background:rgba(245,158,11,0.16);color:#fcd34d;border:1px solid rgba(245,158,11,0.35);padding:5px 9px;font-size:0.74rem;border-radius:6px;cursor:pointer;';
                        confirmBtn.innerHTML = '<i class="fas fa-check"></i> Aynı Kişi';
                        confirmBtn.addEventListener('click', () => savePairDecision(pair.accountA.userId, pair.accountB.userId, 'CONFIRMED'));
                        actWrap.appendChild(confirmBtn);
                    }

                    if (pair.decisionStatus !== 'DISMISSED') {
                        const dismissBtn = document.createElement('button');
                        dismissBtn.type = 'button';
                        dismissBtn.style.cssText = 'background:rgba(100,116,139,0.2);color:#cbd5e1;border:1px solid rgba(100,116,139,0.4);padding:5px 9px;font-size:0.74rem;border-radius:6px;cursor:pointer;';
                        dismissBtn.innerHTML = '<i class="fas fa-eye-slash"></i> Yoksay';
                        dismissBtn.addEventListener('click', () => savePairDecision(pair.accountA.userId, pair.accountB.userId, 'DISMISSED'));
                        actWrap.appendChild(dismissBtn);
                    } else {
                        const resetBtn = document.createElement('button');
                        resetBtn.type = 'button';
                        resetBtn.style.cssText = 'background:rgba(59,130,246,0.18);color:#93c5fd;border:1px solid rgba(59,130,246,0.35);padding:5px 9px;font-size:0.74rem;border-radius:6px;cursor:pointer;';
                        resetBtn.innerHTML = '<i class="fas fa-rotate-left"></i> Geri Al';
                        resetBtn.addEventListener('click', () => savePairDecision(pair.accountA.userId, pair.accountB.userId, 'RESET'));
                        actWrap.appendChild(resetBtn);
                    }

                    tdActions.appendChild(actWrap);

                    tr.appendChild(tdA);
                    tr.appendChild(tdB);
                    tr.appendChild(tdEvidence);
                    tr.appendChild(tdLast);
                    tr.appendChild(tdStatus);
                    tr.appendChild(tdActions);
                    tbody.appendChild(tr);
                });
            })
            .catch(err => {
                console.error('Account links fetch error:', err);
                if (tbody) {
                    tbody.innerHTML = `<tr><td colspan="6" style="text-align:center;padding:24px;color:#f87171;">Veriler yüklenemedi: ${escapeHtml(err.message)}</td></tr>`;
                }
            });
    };

    function savePairDecision(userA, userB, status) {
        let note = '';
        if (status === 'DISMISSED') {
            const input = prompt('Yoksayma notu (opsiyonel, örn: Aynı evde kardeşler):', '');
            if (input === null) return;
            note = input.trim();
        } else if (status === 'CONFIRMED') {
            const input = prompt('Onay notu (opsiyonel, örn: Aynı kişi yan hesap):', '');
            if (input === null) return;
            note = input.trim();
        }

        fetch('/admin/account-links/decision', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ userA, userB, status, note })
        })
            .then(async res => {
                const data = await res.json().catch(() => ({}));
                if (!res.ok || !data.success) {
                    throw new Error(data.message || `HTTP ${res.status}`);
                }
                window.fetchAccountLinksClusters();
            })
            .catch(err => alert('Karar kaydedilemedi: ' + err.message));
    }

    function handleBanPair(pair) {
        const reason = prompt(
            `"${pair.accountA.nickname}" ve "${pair.accountB.nickname}" hesaplarını birlikte yasaklamak için neden giriniz:\n(Yetkili roller otomatik korunur.)`,
            'İlişkili hesap / kural ihlali'
        );
        if (!reason || !reason.trim()) return;

        const sharedIps = Array.isArray(pair.sharedIps) ? pair.sharedIps : [];
        const banIps = sharedIps.length > 0 && confirm(
            `Ortak IP adres(ler)ini de yasaklamak ister misiniz?\n${sharedIps.join(', ')}\n\n(Tamam = IP de yasaklansın, İptal = Sadece hesaplar yasaklansın)`
        );

        fetch('/admin/account-links/ban-linked', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                userIds: [pair.accountA.userId, pair.accountB.userId],
                reason: reason.trim(),
                banSharedIps: banIps,
                sharedIps
            })
        })
            .then(async res => {
                const data = await res.json().catch(() => ({}));
                if (!res.ok || !data.success) throw new Error(data.message || `HTTP ${res.status}`);
                let msg = `Yasaklanan hesaplar: ${(data.bannedAccounts || []).join(', ') || '-'}`;
                if (data.bannedIps && data.bannedIps.length) {
                    msg += `\nYasaklanan IP'ler: ${data.bannedIps.join(', ')}`;
                }
                if (data.skipped && data.skipped.length) {
                    msg += `\nKorunan hesaplar: ${data.skipped.map(s => `${s.nickname} (${s.reason})`).join(', ')}`;
                }
                alert(msg);
                window.fetchAccountLinksClusters();
                if (typeof window.fetchUsers === 'function') window.fetchUsers();
            })
            .catch(err => alert('Yasaklama hatası: ' + err.message));
    }

    window.enrichUserTableWithLinks = function () {
        if (!canViewAccountLinks()) return;
        fetch('/admin/account-links/summary-counts')
            .then(res => res.ok ? res.json() : {})
            .then(counts => {
                if (!counts || typeof counts !== 'object') return;
                let bannedLinkedTotal = 0;
                const rows = document.querySelectorAll('#userTable tbody tr[data-user-id]');
                rows.forEach(tr => {
                    const userId = tr.getAttribute('data-user-id');
                    const info = counts[userId];
                    const nickCell = tr.cells[1];
                    if (!nickCell) return;
                    const oldBadge = nickCell.querySelector('.account-link-pill');
                    if (oldBadge) oldBadge.remove();
                    if (!info || !info.count) return;
                    if (info.hasBannedLink) bannedLinkedTotal++;

                    const btn = document.createElement('button');
                    btn.type = 'button';
                    btn.className = 'account-link-pill';
                    const isDanger = Boolean(info.hasBannedLink || info.highRisk);
                    btn.style.cssText = `margin-left:6px;display:inline-flex;align-items:center;gap:4px;padding:2px 7px;border-radius:999px;font-size:0.68rem;font-weight:700;cursor:pointer;border:1px solid ${isDanger ? 'rgba(239,68,68,0.5)' : 'rgba(245,158,11,0.45)'};background:${isDanger ? 'rgba(239,68,68,0.18)' : 'rgba(245,158,11,0.16)'};color:${isDanger ? '#fca5a5' : '#fcd34d'};`;
                    btn.title = info.hasBannedLink
                        ? 'Yasaklı bir hesapla ilişkili! Detay görmek için tıklayın.'
                        : 'Olası ilişkili hesapları gör';
                    btn.innerHTML = `<i class="fas fa-link"></i> ${escapeHtml(info.count)}`;
                    btn.addEventListener('click', (ev) => {
                        ev.stopPropagation();
                        window.openAccountLinkDetail(userId, tr.getAttribute('data-nickname') || '');
                    });
                    nickCell.appendChild(btn);
                });
                if (bannedLinkedTotal > 0) {
                    // Only boost badge if cluster endpoint hasn't already set an exact pair count
                    const badge = document.getElementById('sidebar-account-links-badge');
                    if (badge && badge.style.display === 'none') {
                        badge.textContent = String(bannedLinkedTotal);
                        badge.style.display = 'inline-block';
                    }
                }
            })
            .catch(() => {});
    };

    window.openAccountLinkDetail = function (userId, nickname) {
        if (!canViewAccountLinks()) return;
        const modal = document.getElementById('accountLinkDetailModal');
        const titleEl = document.getElementById('accountLinkDetailTitle');
        const bodyEl = document.getElementById('accountLinkDetailBody');
        if (!modal || !bodyEl) return;

        if (titleEl) {
            titleEl.textContent = `${nickname || 'Kullanıcı'} — İlişkili Hesap & Erişim Geçmişi`;
        }
        bodyEl.innerHTML = '<div style="text-align:center;padding:30px;color:#94a3b8;"><i class="fas fa-spinner fa-spin"></i> Yükleniyor...</div>';
        modal.style.display = 'flex';
        modal.classList.add('active');

        fetch(`/admin/account-links/user/${encodeURIComponent(userId)}`)
            .then(async res => {
                if (!res.ok) throw new Error(`HTTP ${res.status}`);
                return res.json();
            })
            .then(data => {
                bodyEl.innerHTML = '';

                const relTitle = document.createElement('h4');
                relTitle.style.cssText = 'color:#fff;margin:0 0 10px 0;font-size:0.95rem;';
                relTitle.innerHTML = '<i class="fas fa-link" style="color:#f59e0b;"></i> İlişkili Hesaplar';
                bodyEl.appendChild(relTitle);

                const related = Array.isArray(data.relatedAccounts) ? data.relatedAccounts : [];
                if (related.length === 0) {
                    const empty = document.createElement('p');
                    empty.style.cssText = 'color:#94a3b8;font-size:0.86rem;margin-bottom:18px;';
                    empty.textContent = 'Bu hesapla aynı IP veya cihaz üzerinden eşleşen başka bir hesap bulunamadı.';
                    bodyEl.appendChild(empty);
                } else {
                    const list = document.createElement('div');
                    list.style.cssText = 'display:flex;flex-direction:column;gap:8px;margin-bottom:20px;';
                    related.forEach(rel => {
                        const u = rel.user || {};
                        const card = document.createElement('div');
                        card.style.cssText = 'display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;padding:10px 12px;border-radius:10px;background:rgba(15,23,42,0.75);border:1px solid rgba(255,255,255,0.1);';
                        const left = document.createElement('div');
                        left.innerHTML = `
                            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                                <strong style="color:#fff;">${escapeHtml(u.nickname || '-')}</strong>
                                ${accountStatusBadge(u)}
                                ${riskBadge(rel.riskLevel, rel.score)}
                                ${decisionBadge(rel.decisionStatus)}
                            </div>
                            <div style="color:#94a3b8;font-size:0.78rem;margin-top:3px;">${escapeHtml(u.email || '-')}</div>
                            <div style="color:#cbd5e1;font-size:0.76rem;margin-top:4px;">${(rel.reasons || []).map(escapeHtml).join(' • ')}</div>
                        `;
                        const right = document.createElement('div');
                        right.style.cssText = 'display:flex;gap:6px;flex-wrap:wrap;';
                        if (!u.isBanned && !rel.isProtectedRole) {
                            const banBtn = document.createElement('button');
                            banBtn.type = 'button';
                            banBtn.style.cssText = 'background:rgba(220,53,69,0.25);color:#fca5a5;border:1px solid rgba(220,53,69,0.45);padding:6px 10px;border-radius:6px;font-size:0.75rem;cursor:pointer;';
                            banBtn.innerHTML = '<i class="fas fa-ban"></i> Bu Hesabı da Yasakla';
                            banBtn.addEventListener('click', () => {
                                const reason = prompt(`"${u.nickname}" hesabını yasaklama nedeni:`, 'İlişkili hesap / kural ihlali');
                                if (!reason || !reason.trim()) return;
                                fetch('/admin/account-links/ban-linked', {
                                    method: 'POST',
                                    headers: { 'Content-Type': 'application/json' },
                                    body: JSON.stringify({ userIds: [u.userId], reason: reason.trim(), banSharedIps: false })
                                })
                                    .then(r => r.json())
                                    .then(resp => {
                                        if (!resp.success) return alert(resp.message || 'Hata oluştu.');
                                        alert(`"${u.nickname}" yasaklandı.`);
                                        window.openAccountLinkDetail(userId, nickname);
                                    });
                            });
                            right.appendChild(banBtn);
                        }
                        card.appendChild(left);
                        card.appendChild(right);
                        list.appendChild(card);
                    });
                    bodyEl.appendChild(list);
                }

                const histTitle = document.createElement('h4');
                histTitle.style.cssText = 'color:#fff;margin:0 0 10px 0;font-size:0.95rem;';
                histTitle.innerHTML = '<i class="fas fa-network-wired" style="color:#60a5fa;"></i> Erişim Geçmişi (IP &amp; Cihaz)';
                bodyEl.appendChild(histTitle);

                const history = Array.isArray(data.accessHistory) ? data.accessHistory : [];
                if (history.length === 0) {
                    const empty = document.createElement('p');
                    empty.style.cssText = 'color:#94a3b8;font-size:0.86rem;';
                    empty.textContent = 'Henüz kaydedilmiş erişim geçmişi yok.';
                    bodyEl.appendChild(empty);
                } else {
                    const wrap = document.createElement('div');
                    wrap.style.cssText = 'overflow-x:auto;';
                    const table = document.createElement('table');
                    table.className = 'admin-table';
                    table.innerHTML = `
                        <thead>
                            <tr>
                                <th>IP</th>
                                <th>Platform</th>
                                <th>Olay</th>
                                <th>Cihaz</th>
                                <th>Sayı</th>
                                <th>Son Görülme</th>
                            </tr>
                        </thead>
                        <tbody></tbody>
                    `;
                    const hBody = table.querySelector('tbody');
                    history.forEach(h => {
                        const tr = document.createElement('tr');
                        tr.innerHTML = `
                            <td style="font-family:monospace;font-size:0.82rem;">${escapeHtml(h.ipAddress)}</td>
                            <td>${h.platform === 'bldizi' ? 'BLDizi' : 'WDI'}</td>
                            <td>${escapeHtml(h.eventType)}</td>
                            <td>${escapeHtml(h.deviceSummary || '-')}${h.hasDeviceToken ? ' <span title="Cihaz çerezi mevcut" style="color:#34d399;">●</span>' : ''}</td>
                            <td>${escapeHtml(h.hitCount)}</td>
                            <td style="white-space:nowrap;">${formatDate(h.lastSeenAt)}</td>
                        `;
                        hBody.appendChild(tr);
                    });
                    wrap.appendChild(table);
                    bodyEl.appendChild(wrap);
                }
            })
            .catch(err => {
                bodyEl.innerHTML = `<div style="color:#f87171;padding:18px;">Detay yüklenemedi: ${escapeHtml(err.message)}</div>`;
            });
    };

    window.closeAccountLinkDetailModal = function () {
        const modal = document.getElementById('accountLinkDetailModal');
        if (modal) {
            modal.classList.remove('active');
            modal.style.display = 'none';
        }
    };

    let currentBanModalSharedIps = [];

    window.loadBanModalLinkedAccounts = function (userId) {
        const box = document.getElementById('banModalLinkedBox');
        const listEl = document.getElementById('banModalLinkedList');
        const ipOptWrap = document.getElementById('banModalIpOptionWrap');
        const ipCheck = document.getElementById('banModalAlsoBanIps');
        const ipLabel = document.getElementById('banModalIpListLabel');
        currentBanModalSharedIps = [];

        if (!box || !listEl) return;
        box.style.display = 'none';
        listEl.innerHTML = '';
        if (ipCheck) ipCheck.checked = false;
        if (ipOptWrap) ipOptWrap.style.display = 'none';

        if (!canViewAccountLinks() || !userId) return;

        fetch(`/admin/account-links/user/${encodeURIComponent(userId)}`)
            .then(res => res.ok ? res.json() : null)
            .then(data => {
                if (!data) return;
                const related = (data.relatedAccounts || []).filter(r =>
                    r.decisionStatus !== 'DISMISSED' && r.user && !r.user.isBanned && !r.isProtectedRole
                );
                currentBanModalSharedIps = Array.isArray(data.sharedIps) ? data.sharedIps : [];

                if (related.length === 0 && currentBanModalSharedIps.length === 0) {
                    return;
                }

                box.style.display = 'block';
                if (related.length === 0) {
                    listEl.innerHTML = '<div style="font-size:0.8rem;color:#94a3b8;">Aynı IP/cihazla eşleşen aktif başka hesap yok.</div>';
                } else {
                    related.forEach(rel => {
                        const u = rel.user;
                        const label = document.createElement('label');
                        label.style.cssText = 'display:flex;align-items:flex-start;gap:8px;padding:7px 9px;border-radius:8px;background:rgba(255,255,255,0.04);border:1px solid rgba(255,255,255,0.08);cursor:pointer;font-size:0.82rem;color:#e2e8f0;';
                        const cb = document.createElement('input');
                        cb.type = 'checkbox';
                        cb.className = 'ban-linked-account-cb';
                        cb.value = u.userId;
                        cb.style.marginTop = '3px';
                        const info = document.createElement('div');
                        info.innerHTML = `
                            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;">
                                <strong>${escapeHtml(u.nickname || '-')}</strong>
                                ${riskBadge(rel.riskLevel, rel.score)}
                            </div>
                            <div style="font-size:0.74rem;color:#94a3b8;margin-top:2px;">${(rel.reasons || []).map(escapeHtml).join(' • ')}</div>
                        `;
                        label.appendChild(cb);
                        label.appendChild(info);
                        listEl.appendChild(label);
                    });
                }

                if (ipOptWrap && ipLabel && currentBanModalSharedIps.length > 0) {
                    ipOptWrap.style.display = 'block';
                    ipLabel.textContent = `Ortak IP'leri de yasakla (${currentBanModalSharedIps.join(', ')})`;
                }
            })
            .catch(() => {});
    };

    window.getBanModalLinkedSelection = function () {
        const selectedUserIds = Array.from(document.querySelectorAll('.ban-linked-account-cb:checked'))
            .map(cb => cb.value)
            .filter(Boolean);
        const banSharedIps = Boolean(document.getElementById('banModalAlsoBanIps')?.checked);
        return {
            selectedUserIds,
            banSharedIps,
            sharedIps: currentBanModalSharedIps
        };
    };

    document.addEventListener('DOMContentLoaded', () => {
        const refreshBtn = document.getElementById('accountLinksRefreshBtn');
        if (refreshBtn) refreshBtn.addEventListener('click', window.fetchAccountLinksClusters);
        const levelEl = document.getElementById('accountLinksLevelFilter');
        if (levelEl) levelEl.addEventListener('change', window.fetchAccountLinksClusters);
        const dismissedEl = document.getElementById('accountLinksIncludeDismissed');
        if (dismissedEl) dismissedEl.addEventListener('change', window.fetchAccountLinksClusters);
        const bannedEl = document.getElementById('accountLinksOnlyBanned');
        if (bannedEl) bannedEl.addEventListener('change', window.fetchAccountLinksClusters);
        const searchEl = document.getElementById('accountLinksSearchInput');
        if (searchEl) {
            let timer;
            searchEl.addEventListener('input', () => {
                clearTimeout(timer);
                timer = setTimeout(window.fetchAccountLinksClusters, 250);
            });
        }

        const detailModal = document.getElementById('accountLinkDetailModal');
        if (detailModal) {
            detailModal.addEventListener('click', (e) => {
                if (e.target === detailModal) window.closeAccountLinkDetailModal();
            });
        }
    });
})();
