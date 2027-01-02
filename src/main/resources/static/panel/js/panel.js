// Admin Live Theme Switcher
window.changeAdminTheme = function (theme) {
    localStorage.setItem('wdi-theme', theme);
    if (theme === 'green') {
        document.documentElement.removeAttribute('data-theme');
    } else {
        document.documentElement.setAttribute('data-theme', theme);
    }
    document.querySelectorAll('.theme-dot').forEach(dot => {
        if (dot.getAttribute('data-color') === theme) {
            dot.classList.add('active');
        } else {
            dot.classList.remove('active');
        }
    });
};

document.addEventListener('DOMContentLoaded', function () {

    const escapeHtml = (unsafe) => {
        if (!unsafe) return '';
        return String(unsafe).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;").replace(/'/g, "&#039;");
    };

    // Sidebar navigation logic
    const navLinks = document.querySelectorAll('.admin-nav .nav-link');
    const sections = document.querySelectorAll('.admin-section');

    navLinks.forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            const targetId = link.getAttribute('data-section');

            // Update active state in nav
            navLinks.forEach(l => l.classList.remove('active'));
            link.classList.add('active');

            // Update Breadcrumb text
            const breadcrumbEl = document.getElementById('headerActiveSectionName');
            if (breadcrumbEl) {
                const linkSpan = link.querySelector('span');
                breadcrumbEl.textContent = linkSpan ? linkSpan.textContent.trim() : link.textContent.trim();
            }

            // Close mobile sidebar if open
            const sidebarEl = document.getElementById('adminSidebar') || document.querySelector('.sidebar');
            if (sidebarEl && sidebarEl.classList.contains('mobile-open')) {
                sidebarEl.classList.remove('mobile-open');
            }

            // Show target section, hide others
            sections.forEach(section => {
                if (section.id === targetId) {
                    section.style.display = 'block';
                } else {
                    section.style.display = 'none';
                }
            });

            // Section-specific on-show hooks
            if (targetId === 'performance-section') {
                if (typeof window.startPerformanceMonitoring === 'function') {
                    window.startPerformanceMonitoring();
                }
            } else {
                if (typeof window.stopPerformanceMonitoring === 'function') {
                    window.stopPerformanceMonitoring();
                }
            }

            if (targetId === 'dashboard-section') {
                fetchLiveActiveUsers();
                fetchStorageStats();
                fetchDashboardStats();
            } else if (targetId === 'hero-section') {
                fetchHeroVideos();
            } else if (targetId === 'ad-section' || targetId === 'commercial-section') {
                fetchCommercials();
                fetchCommercialProbability();
                fetchAdFormatSettings();
            } else if (targetId === 'movie-section') {
                fetchMovies();
            } else if (targetId === 'series-section') {
                fetchSeries();
            } else if (targetId === 'archive-section') {
                fetchHeroVideos();
                fetchCommercials();
                fetchMovies();
                fetchSeries();
            } else if (targetId === 'view-management-section') {
                fetchViewStats();
            } else if (targetId === 'mail-section') {
                if (typeof window.initMailbox === 'function') window.initMailbox();
            } else if (targetId === 'custom-pages-section') {
                if (typeof window.loadCustomPages === 'function') window.loadCustomPages();
            } else if (targetId === 'feedback-section') {
                fetchFeedbacks();
            } else if (targetId === 'content-requests-section') {
                if (typeof window.fetchAdminContentRequests === 'function') window.fetchAdminContentRequests();
                if (typeof window.updateAllDynamicSliders === 'function') {
                    setTimeout(window.updateAllDynamicSliders, 50);
                }
            } else if (targetId === 'security-violations-section') {
                fetchSecurityViolations();
            } else if (targetId === 'banned-ips-section') {
                fetchBannedIps();
            } else if (targetId === 'account-links-section') {
                if (typeof window.fetchAccountLinksClusters === 'function') window.fetchAccountLinksClusters();
            } else if (targetId === 'dmca-section') {
                if (typeof window.loadDmcaNotices === 'function') window.loadDmcaNotices();
            } else if (targetId === 'messages-monitoring-section') {
                fetchAdminConversations();
            } else if (targetId === 'user-reports-section') {
                fetchUserReports();
            } else if (targetId === 'user-section') {
                fetchUsers();
            } else if (targetId === 'update-notes-section') {
                fetchUpdateNotes();
            } else if (targetId === 'streamlive-section') {
                if (typeof window.fetchStreamLiveList === 'function') window.fetchStreamLiveList();
            } else if (targetId === 'system-settings-section') {
                if (typeof fetchMaintenanceStatus === 'function') {
                    fetchMaintenanceStatus();
                }
                if (typeof fetchRegistrationStatus === 'function') {
                    fetchRegistrationStatus();
                }
                if (typeof fetchMainSourceStatus === 'function') {
                    fetchMainSourceStatus();
                }
            }

            // Scroll to top of main content
            document.querySelector('.main-content').scrollTop = 0;
        });
    });


    // Current Logged-in Admin Profile Loader
    function fetchCurrentAdminProfile() {
        fetch('/admin/me')
            .then(res => {
                if (!res.ok) throw new Error('Not logged in');
                return res.json();
            })
            .then(user => {
                const nameEl = document.getElementById('currentAdminName') || document.querySelector('.admin-name');
                if (nameEl) {
                    const displayName = user.displayName || user.fullName || user.name || user.nickname || user.username || 'Admin';
                    nameEl.textContent = displayName;
                    nameEl.title = `@${user.username || displayName}`;
                }
                const avatarEl = document.getElementById('currentAdminAvatar') || document.querySelector('.admin-avatar');
                if (avatarEl) {
                    const displayName = user.displayName || user.fullName || user.name || user.nickname || user.username || 'A';
                    const initial = displayName.trim().charAt(0).toUpperCase();
                    avatarEl.innerHTML = `<span style="font-weight:700;font-size:0.9rem;letter-spacing:0;">${initial}</span>`;
                }
            })
            .catch(err => {
                console.warn('Could not fetch admin user details:', err);
            });
    }

    // Call immediately on page ready
    fetchCurrentAdminProfile();

    // Initialize Theme Dots to reflect current localStorage theme
    const activeTheme = localStorage.getItem('wdi-theme') || 'green';
    document.querySelectorAll('.theme-dot').forEach(dot => {
        if (dot.getAttribute('data-color') === activeTheme) {
            dot.classList.add('active');
        } else {
            dot.classList.remove('active');
        }
    });

    // Mobile Sidebar Toggle Listener
    const sidebarToggleBtn = document.getElementById('sidebarToggleBtn');
    const adminSidebar = document.getElementById('adminSidebar') || document.querySelector('.sidebar');
    if (sidebarToggleBtn && adminSidebar) {
        sidebarToggleBtn.addEventListener('click', function (e) {
            e.stopPropagation();
            adminSidebar.classList.toggle('mobile-open');
        });

        document.addEventListener('click', function (e) {
            if (adminSidebar.classList.contains('mobile-open') && !adminSidebar.contains(e.target) && !sidebarToggleBtn.contains(e.target)) {
                adminSidebar.classList.remove('mobile-open');
            }
        });
    }


    // Helper: Update Poster Preview
    function updatePosterPreview(section, urlOrSource) {
        const preview = document.getElementById(`${section}PosterPreview`);
        if (!preview) return;

        if (!urlOrSource) {
            preview.innerHTML = '<i class="fas fa-image"></i>';
            return;
        }

        preview.innerHTML = `<img src="${urlOrSource}" alt="Poster Önizleme" onerror="this.onerror=null; this.outerHTML='<i class=\'fas fa-image\'></i>'">`;
    }

    // Sayfa açılınca mevcut listeleri çek
    // Dashboard is immediately visible, so we load its specific stats
    fetchLiveActiveUsers();
    fetchStorageStats();
    fetchDashboardStats();

    let cpuChart, ramChart;
    let bandwidthChart;
    const maxDataPoints = 60;

    initSystemResourceCharts();

    // Poll live users every 30 seconds
    setInterval(fetchLiveActiveUsers, 30000);

    function fetchLiveActiveUsers() {
        const activeUsersEl = document.getElementById('statActiveUsers');
        if (!activeUsersEl) return;

        fetch('/api/stats/active-users')
            .then(res => res.json())
            .then(data => {
                activeUsersEl.innerText = data.activeUsers || 0;
            })
            .catch(err => console.error("Live stats error:", err));
    }

    function fetchStorageStats() {
        const container = document.getElementById('storageBarsContainer');
        if (!container) return;

        fetch('/admin/stats/storage')
            .then(res => res.json())
            .then(data => {
                container.innerHTML = '';
                if (!data || data.length === 0) {
                    container.innerHTML = '<div style="font-size:12px; color:#666;">Bilgi yok</div>';
                    return;
                }

                data.forEach(stat => {
                    const isWarning = stat.percentUsed > 90;
                    const item = document.createElement('div');
                    item.className = 'storage-item';
                    item.innerHTML = `
                        <div class="storage-info">
                            <span class="storage-name">${stat.name || 'Disk'}</span>
                            <span>${stat.used} / ${stat.total}</span>
                        </div>
                        <div class="progress-bar-container" title="%${stat.percentUsed} dolu">
                            <div class="progress-bar-fill ${isWarning ? 'warning' : ''}" style="width: ${stat.percentUsed}%"></div>
                        </div>
                    `;
                    container.appendChild(item);
                });
            })
            .catch(err => {
                console.error("Storage stats error:", err);
                container.innerHTML = '<div style="font-size:12px; color:var(--danger);">Hata</div>';
            });
    }

    function initSystemResourceCharts() {
        try {
            const cpuCtx = document.getElementById('cpuChart');
            const ramCtx = document.getElementById('ramChart');
            const bwCtx = document.getElementById('bandwidthChart');

            if (!cpuCtx || !ramCtx || !bwCtx || typeof Chart === 'undefined') {
                console.warn("Chart.js is not loaded or canvas elements are missing.");
                return;
            }

            Chart.defaults.color = '#aaa';
            Chart.defaults.font.family = "'Poppins', sans-serif";

            const commonOptions = {
                responsive: true,
                maintainAspectRatio: false,
                animation: { duration: 0 },
                scales: {
                    x: { display: false },
                    y: { min: 0, max: 100, border: { dash: [4, 4] }, grid: { color: 'rgba(255,255,255,0.1)' } }
                },
                plugins: { legend: { display: false } }
            };

            cpuChart = new Chart(cpuCtx, {
                type: 'line',
                data: {
                    labels: Array(maxDataPoints).fill(''),
                    datasets: [{
                        label: 'CPU (%)',
                        data: Array(maxDataPoints).fill(0),
                        borderColor: '#3498db',
                        backgroundColor: 'rgba(52, 152, 219, 0.2)',
                        fill: true,
                        tension: 0.4,
                        pointRadius: 0
                    }]
                },
                options: commonOptions
            });

            ramChart = new Chart(ramCtx, {
                type: 'line',
                data: {
                    labels: Array(maxDataPoints).fill(''),
                    datasets: [{
                        label: 'RAM (%)',
                        data: Array(maxDataPoints).fill(0),
                        borderColor: '#9b59b6',
                        backgroundColor: 'rgba(155, 89, 182, 0.2)',
                        fill: true,
                        tension: 0.4,
                        pointRadius: 0
                    }]
                },
                options: commonOptions
            });

            bandwidthChart = new Chart(bwCtx, {
                type: 'line',
                data: {
                    labels: Array(maxDataPoints).fill(''),
                    datasets: [{
                        label: 'Trafik (Mbps)',
                        data: Array(maxDataPoints).fill(0),
                        borderColor: '#e67e22',
                        backgroundColor: 'rgba(230, 126, 34, 0.2)',
                        fill: true,
                        tension: 0.4,
                        pointRadius: 0
                    }]
                },
                options: {
                    ...commonOptions,
                    scales: {
                        ...commonOptions.scales,
                        y: {
                            min: 0,
                            border: { dash: [4, 4] },
                            grid: { color: 'rgba(255,255,255,0.1)' },
                            title: { display: true, text: 'Mbps', color: '#666', font: { size: 10 } }
                        }
                    }
                }
            });

            fetchSystemStats();
            setInterval(fetchSystemStats, 500);
        } catch (error) {
            console.error("Error initializing Chart.js:", error);
        }
    }

    function fetchSystemStats() {
        fetch('/admin/system-stats')
            .then(res => res.json())
            .then(data => {
                if (data.error) return;

                // Update CPU
                cpuChart.data.datasets[0].data.shift();
                cpuChart.data.datasets[0].data.push(data.cpu);
                cpuChart.update();

                // Update Hardware Labels
                const cpuLabel = document.getElementById('cpu-hardware-info');
                const ramLabel = document.getElementById('ram-hardware-info');

                if (cpuLabel && data.cpuCores) {
                    cpuLabel.textContent = `${data.cpuCores} Çekirdek`;
                }

                if (ramLabel && data.ramTotal) {
                    const totalGb = Math.round(data.ramTotal / (1024 * 1024 * 1024));
                    ramLabel.textContent = `${totalGb} GB Toplam`;
                }

                // Update RAM Chart (Restored)
                ramChart.data.datasets[0].data.shift();
                ramChart.data.datasets[0].data.push(data.ramPercent);
                ramChart.update();

                // Update Bandwidth
                const bwInfo = document.getElementById('bandwidth-info');
                if (bwInfo && data.bandwidthMbps !== undefined) {
                    bwInfo.textContent = `${data.bandwidthMbps.toFixed(2)} Mbps`;
                    bandwidthChart.data.datasets[0].data.shift();
                    bandwidthChart.data.datasets[0].data.push(data.bandwidthMbps);
                    bandwidthChart.update();
                }
            })
            .catch(err => console.error("System stat error:", err));
    }

    // Role-based UI initialization
    window.currentAdmin = null;
    fetch('/admin/me')
        .then(res => res.json())
        .then(user => {
            window.currentAdmin = user;
            const isSuperAdmin = user.roles.includes('ROLE_SUPER_ADMIN') ||
                user.roles.includes('ROLE_KURUCU') ||
                user.roles.includes('ROLE_GELISTIRICI');
            const isTranslator = user.roles.includes('ROLE_CEVIRMEN');

            // Hide sections based on role
            if (isTranslator) {
                const translatorHiddenSections = [
                    'hero-section', 'ad-section', 'commercial-section', 'calendar-section', 'upcoming-section',
                    'view-management-section', 'comments-section', 'user-section',
                    'announcement-section', 'update-notes-section', 'feedback-section', 'content-requests-section',
                    'security-violations-section', 'banned-ips-section', 'account-links-section', 'system-settings-section', 'performance-section',
                    'whatsapp-section'
                ];
                translatorHiddenSections.forEach(section => {
                    const navLink = document.querySelector(`.nav-link[data-section="${section}"]`);
                    if (navLink) navLink.style.display = 'none';
                });

                // Redirect to movie-section if currently on dashboard (or just default)
                const movieLink = document.querySelector('.nav-link[data-section="movie-section"]');
                if (movieLink) movieLink.click();
            } else if (!isSuperAdmin) {
                // Regular Admin: Hide user management and messages monitoring
                const userNavLink = document.querySelector('.nav-link[data-section="user-section"]');
                if (userNavLink) userNavLink.style.display = 'none';

                const messagesNavLink = document.getElementById('nav-messages-monitoring');
                if (messagesNavLink) messagesNavLink.style.display = 'none';

                const reportsNavLink = document.getElementById('nav-user-reports');
                if (reportsNavLink) reportsNavLink.style.display = 'none';
            }

            // Reports & Monitoring Visibility (ONLY Kurucu & Gelistirici)
            const canMonitorSafety = user.roles.includes('ROLE_KURUCU') || user.roles.includes('ROLE_GELISTIRICI');

            const messagesNavLink = document.getElementById('nav-messages-monitoring');
            if (messagesNavLink && !canMonitorSafety) {
                messagesNavLink.style.display = 'none';
            }

            const reportsNavLink = document.getElementById('nav-user-reports');
            if (reportsNavLink && !canMonitorSafety) {
                reportsNavLink.style.display = 'none';
            }

            // Account Links Visibility (ONLY SUPER_ADMIN, KURUCU, GELISTIRICI)
            const accountLinksNavLink = document.getElementById('nav-account-links');
            const accountLinksSection = document.getElementById('account-links-section');
            if (!isSuperAdmin) {
                if (accountLinksNavLink) accountLinksNavLink.style.display = 'none';
                if (accountLinksSection) accountLinksSection.remove();
            }

            // WhatsApp Notification Service Visibility (ONLY SUPER_ADMIN & GELISTIRICI — hidden from KURUCU, ADMIN, CEVIRMEN)
            const canManageWhatsApp = user.roles.includes('ROLE_SUPER_ADMIN') || user.roles.includes('ROLE_GELISTIRICI');
            const whatsappNavLink = document.getElementById('nav-whatsapp-section');
            const whatsappSection = document.getElementById('whatsapp-section');
            if (!canManageWhatsApp) {
                if (whatsappNavLink) whatsappNavLink.style.display = 'none';
                if (whatsappSection) whatsappSection.remove();
            }

            // Update welcome message
            const welcomeH1 = document.querySelector('.welcome h1');
            if (welcomeH1) welcomeH1.innerText = `Hoş Geldin, ${user.username} 👋`;
        })
        .catch(err => console.error("Admin info error:", err));

    // Archive Filters State
    let archiveSearchQueryMovie = '';
    let archiveSearchQuerySeries = '';
    let currentVisibilityFilter = 'all';

    function applyArchiveFilters() {
        // filter movies
        const movieRows = document.querySelectorAll('#movieTable tbody tr');
        movieRows.forEach(row => {
            if (!row.cells || row.cells.length < 2) return;
            const name = row.cells[1].innerText.toLowerCase();
            const matchesSearch = name.includes(archiveSearchQueryMovie);

            const isHiddenBtn = row.querySelector('.toggle-btn.btn-success');
            const isHidden = !!isHiddenBtn;
            const matchesVis = currentVisibilityFilter === 'all' ||
                (currentVisibilityFilter === 'hidden' && isHidden) ||
                (currentVisibilityFilter === 'visible' && !isHidden);

            row.style.display = (matchesSearch && matchesVis) ? '' : 'none';
        });

        // filter series
        const seriesGroups = document.querySelectorAll('#seriesAccordion .series-group');
        seriesGroups.forEach(group => {
            const h3 = group.querySelector('h3');
            const name = h3 ? h3.innerText.toLowerCase() : '';
            const matchesSearch = name.includes(archiveSearchQuerySeries);

            const isHiddenBtn = group.querySelector('.series-header .toggle-btn.btn-success');
            const isHidden = !!isHiddenBtn;
            const matchesVis = currentVisibilityFilter === 'all' ||
                (currentVisibilityFilter === 'hidden' && isHidden) ||
                (currentVisibilityFilter === 'visible' && !isHidden);

            group.style.display = (matchesSearch && matchesVis) ? '' : 'none';
        });
    }

    // Archive Search for Movies
    const movieSearchInput = document.getElementById('movieArchiveSearch');
    if (movieSearchInput) {
        movieSearchInput.addEventListener('input', function () {
            archiveSearchQueryMovie = this.value.toLowerCase().trim();
            applyArchiveFilters();
        });
    }

    // Archive Search for Series
    const seriesArchiveSearchInput = document.getElementById('seriesArchiveSearch');
    if (seriesArchiveSearchInput) {
        seriesArchiveSearchInput.addEventListener('input', function () {
            archiveSearchQuerySeries = this.value.toLowerCase().trim();
            applyArchiveFilters();
        });
    }

    /* ===========================================================
       CONTENT FILTER SWITCHES (ARCHIVE)
       =========================================================== */
    const filterRadios = document.querySelectorAll('input[name="archiveFilter"]');
    const heroCard = document.getElementById('heroArchiveCard');
    const movieCard = document.getElementById('movieArchiveCard');
    const seriesCard = document.getElementById('seriesArchiveCard');

    if (filterRadios.length > 0 && heroCard && movieCard && seriesCard) {
        function updateArchiveView(selectedVal) {
            heroCard.style.display = 'none';
            movieCard.style.display = 'none';
            seriesCard.style.display = 'none';

            if (selectedVal === 'hero') heroCard.style.display = 'block';
            else if (selectedVal === 'movies') movieCard.style.display = 'block';
            else if (selectedVal === 'series') seriesCard.style.display = 'block';
        }

        filterRadios.forEach(radio => {
            radio.addEventListener('change', function () {
                if (this.checked) updateArchiveView(this.value);
            });
        });

        const checkedRadio = document.querySelector('input[name="archiveFilter"]:checked');
        if (checkedRadio) updateArchiveView(checkedRadio.value);
    }

    const visRadios = document.querySelectorAll('input[name="visibilityFilter"]');
    if (visRadios.length > 0) {
        visRadios.forEach(radio => {
            radio.addEventListener('change', function () {
                if (this.checked) {
                    currentVisibilityFilter = this.value;
                    applyArchiveFilters();
                }
            });
        });
    }

    window.applyArchiveFilters = applyArchiveFilters;

    /* ===========================================================
       TOPLU SİLME (BULK DELETE) YÖNETİMİ
       =========================================================== */
    let selectedMovieIds = new Set();
    let selectedSeriesIds = new Set();
    const btnDeleteMovies = document.getElementById('btnDeleteSelectedMovies');
    const btnDeleteSeries = document.getElementById('btnDeleteSelectedSeries');
    const spanCountMovies = document.getElementById('countSelectedMovies');
    const spanCountSeries = document.getElementById('countSelectedSeries');
    const checkSelectAllMovies = document.getElementById('selectAllMovies');
    const checkSelectAllSeries = document.getElementById('selectAllSeries');

    // -- MOVIE LOGIC --
    if (checkSelectAllMovies) {
        checkSelectAllMovies.addEventListener('change', function () {
            const shouldSelectAll = this.checked;
            const checkboxes = document.querySelectorAll('.movie-checkbox');
            checkboxes.forEach(cb => {
                cb.checked = shouldSelectAll;
                toggleMovieSelection(cb.value, shouldSelectAll);
            });
        });
    }

    window.toggleMovieSelection = function (id, isChecked) {
        if (isChecked) selectedMovieIds.add(id);
        else selectedMovieIds.delete(id);
        updateBulkUI();
    };

    // -- SERIES LOGIC --
    if (checkSelectAllSeries) {
        checkSelectAllSeries.addEventListener('change', function () {
            const shouldSelectAll = this.checked;
            const checkboxes = document.querySelectorAll('.series-checkbox');
            checkboxes.forEach(cb => {
                cb.checked = shouldSelectAll;
                toggleSeriesSelection(cb.value, shouldSelectAll);
            });
        });
    }
    window.toggleSeriesSelection = function (id, isChecked) {
        if (isChecked) selectedSeriesIds.add(id);
        else selectedSeriesIds.delete(id);
        updateBulkUI();
    };

    function updateBulkUI() {
        // Movies
        spanCountMovies.innerText = selectedMovieIds.size;
        btnDeleteMovies.style.display = selectedMovieIds.size > 0 ? 'inline-block' : 'none';

        // Series
        spanCountSeries.innerText = selectedSeriesIds.size;
        btnDeleteSeries.style.display = selectedSeriesIds.size > 0 ? 'inline-block' : 'none';

        // Select All Checkbox state (Movies)
        if (checkSelectAllMovies) {
            const allMovies = document.querySelectorAll('.movie-checkbox');
            if (allMovies.length > 0 && selectedMovieIds.size === allMovies.length) checkSelectAllMovies.checked = true;
            else checkSelectAllMovies.checked = false;
        }

        // Select All Checkbox state (Series)
        if (checkSelectAllSeries) {
            const allSeries = document.querySelectorAll('.series-checkbox');
            if (allSeries.length > 0 && selectedSeriesIds.size === allSeries.length) checkSelectAllSeries.checked = true;
            else checkSelectAllSeries.checked = false;
        }
    }

    if (btnDeleteMovies) {
        btnDeleteMovies.addEventListener('click', function () {
            if (!confirm(`${selectedMovieIds.size} adet filmi silmek istediğinize emin misiniz?`)) return;

            fetch('/admin/delete-movies-bulk', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(Array.from(selectedMovieIds))
            }).then(res => res.text()).then(msg => {
                alert(msg);
                selectedMovieIds.clear();
                updateBulkUI();
                fetchMovies(); // Tabloyu yenile
            }).catch(err => alert("Hata: " + err));
        });
    }

    if (btnDeleteSeries) {
        btnDeleteSeries.addEventListener('click', function () {
            if (!confirm(`${selectedSeriesIds.size} adet diziyi (ve tüm bölümlerini) silmek istediğinize emin misiniz?`)) return;

            fetch('/admin/delete-series-bulk', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(Array.from(selectedSeriesIds))
            }).then(res => res.text()).then(msg => {
                alert(msg);
                selectedSeriesIds.clear();
                updateBulkUI();
                fetchSeries(); // Listeyi yenile
            }).catch(err => alert("Hata: " + err));
        });
    }

    /* ===========================================================
       TAKVİM YÖNETİMİ (GELİŞMİŞ: WDI & BLD, TMDB & TVMAZE)
       =========================================================== */
    const calendarForm = document.getElementById('calendarForm');
    let currentCalendarFilter = 'all';

    function syncCalendarPlatformCards() {
        const checkedRadio = document.querySelector('input[name="calendarPlatform"]:checked');
        const checkedVal = checkedRadio ? checkedRadio.value : 'whodatidols';
        document.querySelectorAll('#calPlatformCards .cal-platform-card').forEach(card => {
            if (card.getAttribute('data-platform') === checkedVal) {
                card.classList.add('active');
            } else {
                card.classList.remove('active');
            }
        });
    }

    if (calendarForm) {
        fetchCalendarEvents();
        syncCalendarPlatformCards();

        // Platform card radio change listener
        document.querySelectorAll('input[name="calendarPlatform"]').forEach(radio => {
            radio.addEventListener('change', syncCalendarPlatformCards);
        });

        // Table filter switch listener
        document.querySelectorAll('input[name="calendarTableFilter"]').forEach(radio => {
            radio.addEventListener('change', function () {
                if (this.checked) {
                    currentCalendarFilter = this.value;
                    fetchCalendarEvents();
                }
            });
        });

        // Poster URL live preview
        const posterUrlInput = document.getElementById('calendarPosterUrl');
        const posterPreview = document.getElementById('calendarPosterPreview');
        const posterImg = document.getElementById('calendarPosterImg');
        if (posterUrlInput && posterPreview && posterImg) {
            posterUrlInput.addEventListener('input', () => {
                const val = posterUrlInput.value.trim();
                if (val) {
                    posterImg.src = val;
                    posterPreview.style.display = 'flex';
                } else {
                    posterPreview.style.display = 'none';
                }
            });
        }

        // Archive Search Logic for Calendar
        const calArchiveInput = document.getElementById('calendarArchiveSearch');
        const calArchiveResults = document.getElementById('calendarArchiveSearchResults');
        const calRefDisplay = document.getElementById('calendarRefDisplay');
        const btnClearCalRef = document.getElementById('btnClearCalendarRef');

        if (calArchiveInput && calArchiveResults) {
            calArchiveInput.addEventListener('input', function () {
                const query = this.value.trim();
                if (query.length < 2) {
                    calArchiveResults.style.display = 'none';
                    return;
                }
                fetch(`/api/search?q=${encodeURIComponent(query)}`)
                    .then(res => res.json())
                    .then(data => {
                        calArchiveResults.innerHTML = '';
                        if (!data || data.length === 0) {
                            calArchiveResults.innerHTML = '<div class="search-result-item">Sonuç bulunamadı</div>';
                        } else {
                            data.slice(0, 10).forEach(item => {
                                const div = document.createElement('div');
                                div.className = 'search-result-item';
                                div.innerHTML = `<span>${item.Name || item.name}</span> <small>${item.Type || item.type || ''}</small>`;
                                div.onclick = () => {
                                    document.getElementById('calendarTitle').value = item.Name || item.name;
                                    if (item.Category || item.category) {
                                        document.getElementById('calendarCategory').value = item.Category || item.category;
                                    }
                                    if (item.Summary || item.summary) {
                                        document.getElementById('calendarSummary').value = item.Summary || item.summary;
                                    }
                                    document.getElementById('calendarSeriesId').value = item.ID || item.id || '';
                                    document.getElementById('calendarSlug').value = item.Slug || item.slug || '';

                                    // Set poster
                                    const posterUrl = `/media/image/${item.ID || item.id}`;
                                    document.getElementById('calendarPosterUrl').value = posterUrl;
                                    if (posterPreview && posterImg) {
                                        posterImg.src = posterUrl;
                                        posterPreview.style.display = 'flex';
                                    }

                                    // Set platform
                                    const isBlItem = item.isBl || item.SeriesType === 'BL' || (item.category && item.category.includes('BL'));
                                    const targetRadio = document.querySelector(`input[name="calendarPlatform"][value="${isBlItem ? 'bldizi' : 'whodatidols'}"]`);
                                    if (targetRadio) targetRadio.checked = true;
                                    syncCalendarPlatformCards();

                                    if (calRefDisplay) {
                                        calRefDisplay.querySelector('strong').innerText = item.Name || item.name;
                                        calRefDisplay.style.display = 'flex';
                                    }
                                    calArchiveResults.style.display = 'none';
                                    calArchiveInput.value = '';
                                };
                                calArchiveResults.appendChild(div);
                            });
                        }
                        calArchiveResults.style.display = 'block';
                    }).catch(err => console.error("Calendar archive search error:", err));
            });

            if (btnClearCalRef) {
                btnClearCalRef.addEventListener('click', () => {
                    document.getElementById('calendarSeriesId').value = '';
                    document.getElementById('calendarSlug').value = '';
                    if (calRefDisplay) calRefDisplay.style.display = 'none';
                });
            }
        }

        // Form Submit
        calendarForm.addEventListener('submit', function (e) {
            e.preventDefault();
            const selectedPlatformRadio = document.querySelector('input[name="calendarPlatform"]:checked');
            const platformVal = selectedPlatformRadio ? selectedPlatformRadio.value : 'whodatidols';

            const data = {
                dayOfWeek: document.getElementById('calendarDay').value,
                title: document.getElementById('calendarTitle').value.trim(),
                episode: document.getElementById('calendarEpisode').value.trim(),
                showTime: '',
                platform: platformVal,
                isBl: platformVal === 'bldizi',
                channel: document.getElementById('calendarChannel').value.trim(),
                category: document.getElementById('calendarCategory').value.trim(),
                posterUrl: document.getElementById('calendarPosterUrl').value.trim(),
                summary: document.getElementById('calendarSummary').value.trim(),
                slug: document.getElementById('calendarSlug').value.trim(),
                seriesId: document.getElementById('calendarSeriesId').value.trim() || null,
                tmdbId: document.getElementById('calendarTmdbId').value ? parseInt(document.getElementById('calendarTmdbId').value) : null,
                tvmazeId: document.getElementById('calendarTvmazeId').value ? parseInt(document.getElementById('calendarTvmazeId').value) : null,
                sortOrder: 0
            };

            const btn = document.getElementById('addEventBtn');
            const originalText = btn.innerHTML;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> EKLENİYOR...';
            btn.disabled = true;

            fetch('/admin/calendar/add', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(data)
            }).then(res => {
                if (res.ok) {
                    calendarForm.reset();
                    if (posterPreview) posterPreview.style.display = 'none';
                    if (calRefDisplay) calRefDisplay.style.display = 'none';
                    document.getElementById('calendarSeriesId').value = '';
                    document.getElementById('calendarSlug').value = '';
                    document.getElementById('calendarTmdbId').value = '';
                    document.getElementById('calendarTvmazeId').value = '';
                    // Reset to WDI
                    const wdiRadio = document.querySelector('input[name="calendarPlatform"][value="whodatidols"]');
                    if (wdiRadio) wdiRadio.checked = true;
                    syncCalendarPlatformCards();

                    fetchCalendarEvents();
                    alert("Etkinlik takvime başarıyla eklendi!");
                } else {
                    res.text().then(msg => alert("Hata: " + msg));
                }
            }).catch(err => alert("Hata: " + err))
                .finally(() => {
                    btn.innerHTML = originalText;
                    btn.disabled = false;
                });
        });
    }

    // Filter Switch helper
    window.filterCalendarTable = function (platform) {
        currentCalendarFilter = platform;
        const targetRadio = document.querySelector(`input[name="calendarTableFilter"][value="${platform}"]`);
        if (targetRadio) targetRadio.checked = true;
        if (typeof window.updateAllDynamicSliders === 'function') {
            window.updateAllDynamicSliders();
        }
        fetchCalendarEvents();
    };

    function fetchCalendarEvents() {
        const fetchUrl = currentCalendarFilter === 'all' ? '/admin/calendar/list?platform=all' : `/admin/calendar/list?platform=${currentCalendarFilter}`;
        fetch(fetchUrl)
            .then(res => {
                if (!res.ok) return fetch('/api/calendar?platform=all');
                return res;
            })
            .then(res => res.json())
            .then(data => {
                const tbody = document.querySelector('#calendarTable tbody');
                if (!tbody) return;
                tbody.innerHTML = '';

                const dayNames = {
                    'monday': 'Pazartesi', 'tuesday': 'Salı', 'wednesday': 'Çarşamba',
                    'thursday': 'Perşembe', 'friday': 'Cuma', 'saturday': 'Cumartesi', 'sunday': 'Pazar'
                };

                let eventsList = [];
                if (Array.isArray(data)) {
                    eventsList = data;
                } else {
                    // Object grouped by days
                    const daysOrder = ['monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday', 'sunday'];
                    daysOrder.forEach(d => {
                        if (data[d]) {
                            data[d].forEach(ev => {
                                ev.dayOfWeek = d;
                                eventsList.push(ev);
                            });
                        }
                    });
                }

                if (eventsList.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 28px; color: rgba(255,255,255,0.45);">Takvimde kayıtlı etkinlik bulunamadı.</td></tr>';
                    return;
                }

                eventsList.forEach(event => {
                    const tr = document.createElement('tr');
                    const dayName = dayNames[(event.dayOfWeek || '').toLowerCase()] || event.dayOfWeek;
                    const poster = event.posterUrl || 'https://via.placeholder.com/60x85?text=No+Poster';

                    let platBadge = '<span class="badge" style="background: rgba(0, 255, 163, 0.16); color: #00ffa3; border: 1px solid rgba(0, 255, 163, 0.35); font-size: 11px; padding: 3px 9px; border-radius: 6px; font-weight: 600;">WDI</span>';
                    if (event.platform === 'bldizi' || event.isBl === true) {
                        platBadge = '<span class="badge" style="background: rgba(255, 64, 129, 0.16); color: #ff4081; border: 1px solid rgba(255, 64, 129, 0.35); font-size: 11px; padding: 3px 9px; border-radius: 6px; font-weight: 600;">BLD</span>';
                    } else if (event.platform === 'all' || event.platform === 'both') {
                        platBadge = '<span class="badge" style="background: rgba(255, 183, 3, 0.16); color: #ffb703; border: 1px solid rgba(255, 183, 3, 0.35); font-size: 11px; padding: 3px 9px; border-radius: 6px; font-weight: 600;">Ortak</span>';
                    }

                    const channelHtml = event.channel
                        ? `<span style="display: inline-block; background: rgba(255,255,255,0.07); border: 1px solid rgba(255,255,255,0.1); padding: 3px 9px; border-radius: 6px; font-size: 11px; color: rgba(255,255,255,0.8);">${event.channel}</span>`
                        : '<span style="color: rgba(255,255,255,0.35);">—</span>';

                    tr.innerHTML = `
                        <td>
                            <img src="${poster}" style="width: 38px; height: 54px; object-fit: cover; border-radius: 6px; border: 1px solid rgba(255,255,255,0.12);" onerror="this.onerror=null;this.src='https://via.placeholder.com/60x85?text=Yok';">
                        </td>
                        <td style="font-weight: 600;">${dayName}</td>
                        <td style="font-weight: 600; color: #fff;">${event.title || '-'}</td>
                        <td>${channelHtml}</td>
                        <td style="color: rgba(255,255,255,0.72);">${event.episode || '—'}</td>
                        <td>${platBadge}</td>
                        <td>
                            <button type="button" class="btn btn-sm btn-danger" onclick='deleteCalendarEvent("${event.id}")'>
                                <i class="fas fa-trash"></i> SİL
                            </button>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });
            })
            .catch(err => console.error("Takvim verisi alınamadı:", err));
    }

    window.deleteCalendarEvent = function (id) {
        if (!confirm("Bu etkinliği takvimden silmek istediğinize emin misiniz?")) return;

        fetch(`/admin/calendar/delete?id=${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) fetchCalendarEvents();
                else res.text().then(msg => alert("Hata: " + msg));
            });
    };

    /* ===========================================================
       HERO YÖNETİMİ
       =========================================================== */
    const heroForm = document.getElementById('heroForm');
    const heroSubmitBtn = document.getElementById('heroSubmitBtn');
    const heroSearchInput = document.getElementById('heroContentSearch');
    const heroSearchResults = document.getElementById('heroSearchResults');
    const selectedContentIdInput = document.getElementById('selectedContentId');
    const selectedContentTypeInput = document.getElementById('selectedContentType');
    const selectedContentDisplay = document.getElementById('selectedContentDisplay');
    const heroContentInput = document.getElementById('heroContent'); // Textarea

    // Archive search logic for Hero (DYNAMIC SEARCH)
    let searchTimeout;

    heroSearchInput.addEventListener('input', function () {
        const query = this.value.trim();

        clearTimeout(searchTimeout);

        if (query.length < 2) {
            heroSearchResults.innerHTML = '';
            heroSearchResults.style.display = 'none';
            return;
        }

        const platform = document.querySelector('input[name="heroPlatform"]:checked')?.value || 'whodatidols';
        searchTimeout = setTimeout(async () => {
            try {
                const response = await fetch(`/admin/hero/search-content?q=${encodeURIComponent(query)}&platform=${encodeURIComponent(platform)}`);
                const data = await response.json();
                renderHeroSearchResults(data);
            } catch (error) {
                console.error('Search error:', error);
            }
        }, 300);
    });

    document.querySelectorAll('input[name="heroPlatform"]').forEach(radio => {
        radio.addEventListener('change', () => {
            const query = heroSearchInput.value.trim();
            if (query.length >= 2) {
                const platform = radio.value;
                fetch(`/admin/hero/search-content?q=${encodeURIComponent(query)}&platform=${encodeURIComponent(platform)}`)
                    .then(res => res.json())
                    .then(renderHeroSearchResults)
                    .catch(err => console.error('Search error:', err));
            }
        });
    });

    function renderHeroSearchResults(results) {
        heroSearchResults.innerHTML = '';
        if (!results || results.length === 0) {
            heroSearchResults.innerHTML = '<div class="search-result-item">Sonuç bulunamadı</div>';
        } else {
            results.slice(0, 10).forEach(item => {
                const div = document.createElement('div');
                div.className = 'search-result-item';

                const name = item.Name || item.name;
                const type = item.Type || item.type;
                const id = item.ID || item.id;
                const isBl = item.isBl === true || item.isBl === 1 || item.isBl === "1";

                const isMovie = type && type.toLowerCase() === 'movie';
                const typeLabel = isMovie ? 'Film' : 'Dizi';
                const blBadge = isBl ? ' <span style="background: rgba(233, 30, 99, 0.2); color: #ff4081; font-size: 0.72rem; padding: 2px 6px; border-radius: 4px; margin-left: 6px;">BL</span>' : '';

                div.innerHTML = `
                    <div class="result-info">
                        <span style="font-weight: 600;">${name}</span>${blBadge}
                        <span class="item-type">${typeLabel}</span>
                    </div>
                `;
                div.onclick = () => selectHeroContent({ id, name, type });
                heroSearchResults.appendChild(div);
            });
        }
        heroSearchResults.style.display = 'block';
    }

    function selectHeroContent(item) {
        selectedContentIdInput.value = item.id;
        selectedContentTypeInput.value = item.type;

        const isMovie = item.type && item.type.toLowerCase() === 'movie';

        selectedContentDisplay.querySelector('strong').innerText = item.name + ' (' + (isMovie ? 'Film' : 'Dizi') + ')';
        selectedContentDisplay.style.display = 'flex';
        heroSearchResults.style.display = 'none';
        heroSearchInput.value = '';
    }

    document.querySelector('.btn-clear').onclick = () => {
        selectedContentIdInput.value = '';
        selectedContentTypeInput.value = '';
        selectedContentDisplay.style.display = 'none';
        heroContentInput.value = '';
    };

    heroForm.addEventListener('submit', function (e) {
        e.preventDefault();
        const contentId = selectedContentIdInput.value;
        const type = selectedContentTypeInput.value;
        const file = document.getElementById('heroFile').files[0];
        const platform = document.querySelector('input[name="heroPlatform"]:checked')?.value || 'whodatidols';

        if (!contentId) {
            alert("Lütfen arşivden bir içerik seçin!");
            return;
        }

        const formData = new FormData();
        formData.append('contentId', contentId);
        formData.append('type', type);
        formData.append('content', heroContentInput.value);
        formData.append('platform', platform);
        if (file) {
            formData.append('file', file);
        }

        uploadDataWithProgress('/admin/add-hero', formData, 'heroForm', 'progressWrapperHero', 'progressBarHero', 'percentHero', () => {
            fetchHeroVideos();
            selectedContentDisplay.style.display = 'none';
            selectedContentIdInput.value = '';
            selectedContentTypeInput.value = '';
            heroContentInput.value = '';
        });
    });

    function fetchHeroVideos() {
        const filterRadio = document.querySelector('input[name="heroArchiveFilter"]:checked');
        const filterVal = filterRadio ? filterRadio.value : 'whodatidols';
        const url = filterVal === 'all' ? '/admin/hero-videos' : `/admin/hero-videos?platform=${encodeURIComponent(filterVal)}`;
        fetch(url)
            .then(res => res.json())
            .then(heroes => {
                renderHeroesTable(heroes);
                window.currentHeroes = heroes;
            })
            .catch(err => console.error("Hero listesi hatasi:", err));
    }

    document.querySelectorAll('input[name="heroArchiveFilter"]').forEach(radio => {
        radio.addEventListener('change', () => {
            fetchHeroVideos();
        });
    });

    window.moveHero = function (index, direction) {
        const heroes = window.currentHeroes;
        if (!heroes) return;

        const newIndex = index + direction;
        if (newIndex < 0 || newIndex >= heroes.length) return;

        // Swap elements
        const temp = heroes[index];
        heroes[index] = heroes[newIndex];
        heroes[newIndex] = temp;

        // Update UI immediately for responsiveness
        renderHeroesTable(heroes);

        // Send new order to server
        const idList = heroes.map(h => h.ID || h.id);
        fetch('/admin/update-hero-order', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(idList)
        }).then(res => {
            if (!res.ok) alert("Sıralama güncellenirken hata oluştu.");
        });
    };

    function renderHeroesTable(heroes) {
        const tbody = document.querySelector('#heroTable tbody');
        tbody.innerHTML = '';
        if (!heroes || heroes.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding: 25px; color: var(--text-dim);"><i class="fas fa-info-circle"></i> Bu platform için kayıtlı hero içeriği bulunmuyor.</td></tr>';
            return;
        }
        heroes.forEach((hero, index) => {
            const tr = document.createElement('tr');
            tr.dataset.id = hero.ID || hero.id;
            const name = hero.name || hero.Name || 'Adsız';
            const type = hero.type || hero.Type || '-';
            const id = hero.ID || hero.id;
            const category = hero.category || hero.Category || '-';
            const platform = (hero.platform || hero.Platform || 'whodatidols').toLowerCase();

            const isImageValue = hero.isImage !== undefined ? hero.isImage : (hero.IsImage !== undefined ? hero.IsImage : hero.ISIMAGE);
            const isImage = isImageValue === true || isImageValue === 1 || isImageValue === "1" || isImageValue === "true";
            const mediaType = isImage ? 'Resim' : 'Video';
            const typeText = `${type === 'Movie' ? 'Film' : 'Dizi'} (${mediaType})`;

            const isBldizi = platform === 'bldizi';
            const platformBadge = isBldizi
                ? '<span class="status-badge" style="background: rgba(233, 30, 99, 0.15); color: #ff4081; border: 1px solid rgba(255, 64, 129, 0.3); font-weight: 600;"><i class="fas fa-heart"></i> BLD</span>'
                : '<span class="status-badge" style="background: rgba(0, 200, 83, 0.15); color: #00e676; border: 1px solid rgba(0, 230, 118, 0.3); font-weight: 600;"><i class="fas fa-play-circle"></i> WhoDatIdols</span>';

            const isFirst = index === 0;
            const isLast = index === heroes.length - 1;

            tr.innerHTML = `
                <td>
                    <div class="order-controls">
                        <span class="order-index">${index + 1}</span>
                        <button class="btn-order" onclick="moveHero(${index}, -1)" title="Yukari Tasi" style="${isFirst ? 'visibility:hidden' : ''}">
                             <i class="fas fa-chevron-up"></i>
                        </button>
                        <button class="btn-order" onclick="moveHero(${index}, 1)" title="Asagi Tasi" style="${isLast ? 'visibility:hidden' : ''}">
                             <i class="fas fa-chevron-down"></i>
                        </button>
                    </div>
                </td>
                <td style="font-weight: 600;">${name}</td>
                <td>${platformBadge}</td>
                <td>${category}</td>
                <td>${typeText}</td>
                <td>
                    <button class="btn btn-sm btn-danger" onclick='deleteHero("${id}", "${name.replace(/'/g, "\'")}")'><i class="fas fa-trash"></i> SIL</button>
                </td>
            `;
            tbody.appendChild(tr);
        });
    }

    window.deleteHero = function (id, name) {
        if (!confirm(`'${name}' hero içeriğini silmek istediğinize emin misiniz?`)) return;
        fetch(`/admin/delete-hero?id=${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) { alert("Başarıyla silindi."); fetchHeroVideos(); }
                else alert("Hata oluştu.");
            });
    };

    /* ===========================================================
       REKLAM / COMMERCIAL YÖNETİMİ & BAĞLANTI BUTONLARI (Call-to-Action)
       =========================================================== */
    const AD_LINK_TYPES = [
        { type: 'appstore', name: 'App Store (Apple)', icon: 'fab fa-apple', defaultTitle: "App Store'dan İndir", chipClass: 'chip-appstore', placeholder: 'https://apps.apple.com/...' },
        { type: 'googleplay', name: 'Google Play Store', icon: 'fab fa-google-play', defaultTitle: "Google Play'den İndir", chipClass: 'chip-googleplay', placeholder: 'https://play.google.com/...' },
        { type: 'website', name: 'Web Sitesi', icon: 'fas fa-globe', defaultTitle: 'Siteyi Ziyaret Et', chipClass: 'chip-website', placeholder: 'https://...' },
        { type: 'download', name: 'Hemen İndir (APK / Dosya)', icon: 'fas fa-download', defaultTitle: 'Hemen İndir', chipClass: 'chip-download', placeholder: 'https://...' },
        { type: 'instagram', name: 'Instagram', icon: 'fab fa-instagram', defaultTitle: "Instagram'da İncele", chipClass: 'chip-instagram', placeholder: 'https://instagram.com/...' },
        { type: 'youtube', name: 'YouTube', icon: 'fab fa-youtube', defaultTitle: "YouTube'da İzle", chipClass: 'chip-youtube', placeholder: 'https://youtube.com/...' },
        { type: 'discord', name: 'Discord', icon: 'fab fa-discord', defaultTitle: "Discord'a Katıl", chipClass: 'chip-discord', placeholder: 'https://discord.gg/...' },
        { type: 'telegram', name: 'Telegram', icon: 'fab fa-telegram', defaultTitle: "Telegram'a Katıl", chipClass: 'chip-telegram', placeholder: 'https://t.me/...' },
        { type: 'twitter', name: 'X (Twitter)', icon: 'fab fa-x-twitter', defaultTitle: "X'te Takip Et", chipClass: 'chip-twitter', placeholder: 'https://x.com/...' },
        { type: 'shop', name: 'Mağaza / Alışveriş', icon: 'fas fa-shopping-bag', defaultTitle: 'Satın Al / İncele', chipClass: 'chip-shop', placeholder: 'https://...' },
        { type: 'custom', name: 'Özel Link (Diğer)', icon: 'fas fa-external-link-alt', defaultTitle: 'Detaylı Bilgi', chipClass: 'chip-custom', placeholder: 'https://...' }
    ];

    function createAdLinkRowHtml(prefix, index, data = {}) {
        const selectedType = data.type || 'appstore';
        const titleVal = data.title || '';
        const urlVal = data.url || '';
        const typeConfig = AD_LINK_TYPES.find(t => t.type === selectedType) || AD_LINK_TYPES[0];

        const optionsHtml = AD_LINK_TYPES.map(t =>
            `<option value="${t.type}" ${t.type === selectedType ? 'selected' : ''}>${t.name}</option>`
        ).join('');

        return `
            <div class="ad-link-row-item" id="${prefix}Row_${index}">
                <div class="ad-link-field-group">
                    <span class="ad-link-field-label"><i class="fas fa-tag"></i> Link Tipi</span>
                    <select class="ad-link-select ${prefix}-type-select" onchange="onAdLinkTypeChange('${prefix}', ${index}, this.value)">
                        ${optionsHtml}
                    </select>
                </div>
                <div class="ad-link-field-group">
                    <span class="ad-link-field-label"><i class="fas fa-heading"></i> Buton Metni</span>
                    <input type="text" class="ad-link-input ${prefix}-title-input" id="${prefix}Title_${index}"
                        value="${titleVal ? escapeHtml(titleVal) : ''}"
                        placeholder="${typeConfig.defaultTitle}">
                </div>
                <div class="ad-link-field-group">
                    <span class="ad-link-field-label"><i class="fas fa-globe"></i> Hedef URL</span>
                    <input type="url" class="ad-link-input ${prefix}-url-input" id="${prefix}Url_${index}"
                        value="${urlVal ? escapeHtml(urlVal) : ''}"
                        placeholder="${typeConfig.placeholder}">
                </div>
                <button type="button" class="btn-remove-link-row" onclick="removeAdLinkRow('${prefix}', ${index})" title="Bu Butonu Sil">
                    <i class="fas fa-trash"></i>
                </button>
            </div>
        `;
    }

    window.removeAdLinkRow = function (prefix, index) {
        const row = document.getElementById(`${prefix}Row_${index}`);
        if (row) {
            row.remove();
        }
    };

    window.onAdLinkTypeChange = function (prefix, index, newType) {
        const titleInput = document.getElementById(`${prefix}Title_${index}`);
        const urlInput = document.getElementById(`${prefix}Url_${index}`);
        const typeConfig = AD_LINK_TYPES.find(t => t.type === newType);
        if (!typeConfig) return;

        if (titleInput && (!titleInput.value || AD_LINK_TYPES.some(t => t.defaultTitle === titleInput.value.trim()))) {
            titleInput.placeholder = typeConfig.defaultTitle;
        }
        if (urlInput) {
            urlInput.placeholder = typeConfig.placeholder;
        }
    };

    function collectAdLinkButtons(containerId, prefix) {
        const container = document.getElementById(containerId);
        if (!container) return [];
        const rows = container.querySelectorAll('.ad-link-row-item');
        const links = [];

        rows.forEach(row => {
            const typeSelect = row.querySelector(`.${prefix}-type-select`);
            const titleInput = row.querySelector(`.${prefix}-title-input`);
            const urlInput = row.querySelector(`.${prefix}-url-input`);

            const type = typeSelect ? typeSelect.value : 'website';
            const typeConfig = AD_LINK_TYPES.find(t => t.type === type) || AD_LINK_TYPES[0];
            let title = titleInput ? titleInput.value.trim() : '';
            if (!title) {
                title = typeConfig.defaultTitle;
            }
            const url = urlInput ? urlInput.value.trim() : '';

            if (url) {
                links.push({
                    type: type,
                    title: title,
                    url: url
                });
            }
        });
        return links;
    }

    let globalCommercialsCache = [];

    const commercialForm = document.getElementById('commercialForm') || document.getElementById('adForm');
    if (commercialForm) {
        commercialForm.addEventListener('submit', function (e) {
            e.preventDefault();
            const nameInput = document.getElementById('commercialName') || document.getElementById('adName');
            const fileInput = document.getElementById('commercialFile') || document.getElementById('adFile');
            const name = nameInput ? nameInput.value : '';
            const file = fileInput && fileInput.files ? fileInput.files[0] : null;

            if (!file) {
                alert("Lütfen bir video dosyası seçin!");
                return;
            }

            const formData = new FormData();
            formData.append('name', name);
            formData.append('file', file);

            const formId = commercialForm.id;
            const progressWrapId = document.getElementById('progressWrapperCommercial') ? 'progressWrapperCommercial' : 'progressWrapperAd';
            const progressBarId = document.getElementById('progressBarCommercial') ? 'progressBarCommercial' : 'progressBarAd';
            const percentId = document.getElementById('percentCommercial') ? 'percentCommercial' : 'percentAd';

            uploadDataWithProgress('/admin/add-commercial', formData, formId, progressWrapId, progressBarId, percentId, () => {
                fetchCommercials();
                if (nameInput) nameInput.value = '';
                const fileContainer = document.getElementById('commercialFileContainer') || document.getElementById('adFileContainer');
                if (fileContainer) {
                    fileContainer.querySelector('.file-name').innerText = 'Dosya seçilmedi';
                    fileContainer.querySelector('input[type="file"]').value = '';
                }
            });
        });
    }

    function fetchCommercials() {
        const commTable = document.getElementById('commercialTable') || document.getElementById('adTable');
        if (!commTable) return;
        fetch('/admin/commercials')
            .then(res => res.json())
            .then(ads => {
                globalCommercialsCache = ads || [];
                const tbody = commTable.querySelector('tbody');
                if (!tbody) return;
                tbody.innerHTML = '';
                ads.forEach(ad => {
                    const uploadDate = ad.uploadDate ? new Date(ad.uploadDate).toLocaleString('tr-TR') : '-';
                    const hiddenClass = ad.hidden ? 'btn-success' : 'btn-secondary';
                    const hiddenIcon = ad.hidden ? 'fa-eye' : 'fa-eye-slash';
                    const hiddenText = ad.hidden ? 'GÖSTER' : 'GİZLE';

                    // Parse link buttons
                    let links = [];
                    if (ad.linkButtons) {
                        try {
                            links = typeof ad.linkButtons === 'string' ? JSON.parse(ad.linkButtons) : ad.linkButtons;
                        } catch (e) {}
                    }

                    let linksHtml = '';
                    if (Array.isArray(links) && links.length > 0) {
                        linksHtml = '<div class="ad-links-badge-group">' + links.map(l => {
                            const cfg = AD_LINK_TYPES.find(t => t.type === l.type) || { icon: 'fas fa-link', chipClass: 'chip-custom' };
                            return `<span class="ad-link-chip ${cfg.chipClass}" title="${escapeHtml(l.url || '')}"><i class="${cfg.icon}"></i> ${escapeHtml(l.title || l.type)}</span>`;
                        }).join('') + '</div>';
                    } else {
                        linksHtml = '<span class="ad-link-none-badge">Buton Yok</span>';
                    }

                    // Main Row
                    const tr = document.createElement('tr');
                    tr.id = `adMainRow_${ad.id}`;
                    tr.innerHTML = `
                        <td style="font-weight: 600;">${escapeHtml(ad.name)}</td>
                        <td>${uploadDate}</td>
                        <td id="adLinksBadgesCell_${ad.id}">${linksHtml}</td>
                        <td>
                            <button class="btn btn-sm btn-expand-ad-links" id="btnExpandAd_${ad.id}" onclick="toggleExpandAdRow('${ad.id}')" title="Bağlantı Butonlarını Yönet">
                                <i class="fas fa-chevron-down"></i> <span>Bağlantılar</span>
                            </button>
                            <button class="btn btn-sm toggle-btn ${hiddenClass}" onclick='toggleCommercialHidden("${ad.id}", ${ad.hidden}, this)'>
                                <i class="fas ${hiddenIcon}"></i> <span>${hiddenText}</span>
                            </button>
                            <button class="btn btn-sm btn-danger" onclick='deleteCommercial("${ad.id}", "${ad.name.replace(/'/g, "\\'")}")'><i class="fas fa-trash"></i> SİL</button>
                        </td>
                    `;
                    tbody.appendChild(tr);

                    // Expandable sub-row directly beneath
                    const expandTr = document.createElement('tr');
                    expandTr.id = `adExpandRow_${ad.id}`;
                    expandTr.className = 'ad-expand-subrow';
                    expandTr.style.display = 'none';
                    expandTr.innerHTML = `
                        <td colspan="4">
                            <div class="ad-expand-box">
                                <div class="ad-expand-header">
                                    <div class="ad-expand-title">
                                        <i class="fas fa-link"></i>
                                        <span><strong>${escapeHtml(ad.name)}</strong> — Reklam Bağlantı Butonları</span>
                                    </div>
                                    <div class="ad-expand-subtitle">
                                        Bu reklam videosu oynatılırken sol üstte <strong>"Reklam"</strong> rozetinin yanında animasyonlu olarak açılacak bağlantı butonlarını (App Store, Google Play, Web Sitesi vb.) buradan ekleyip düzenleyebilirsiniz.
                                    </div>
                                </div>
                                <div class="ad-expand-rows-list" id="adExpandRowsContainer_${ad.id}">
                                    <!-- Dinamik satırlar -->
                                </div>
                                <div class="ad-expand-footer">
                                    <div class="ad-expand-footer-left">
                                        <button type="button" class="btn-add-link-row" onclick="addAdExpandRowItem('${ad.id}')">
                                            <i class="fas fa-plus-circle"></i> Yeni Bağlantı Butonu Ekle
                                        </button>
                                    </div>
                                    <div class="ad-expand-footer-right">
                                        <span id="adExpandSaveStatus_${ad.id}" class="ad-expand-save-msg" style="display: none;"></span>
                                        <button type="button" class="btn btn-sm btn-primary" id="btnSaveAdExpand_${ad.id}" onclick="saveAdExpandLinks('${ad.id}')">
                                            <i class="fas fa-save"></i> DEĞİŞİKLİKLERİ KAYDET
                                        </button>
                                    </div>
                                </div>
                            </div>
                        </td>
                    `;
                    tbody.appendChild(expandTr);
                });
            })
            .catch(err => console.error("Reklam listesi hatası:", err));
    }
    window.fetchCommercials = fetchCommercials;
    window.fetchAds = fetchCommercials;

    /* Reklam Bağlantı Butonlarını Tablo Altında Aşağıya Genişletme & Yönetme */
    let expandRowCounter = 0;
    window.toggleExpandAdRow = function (adId) {
        const subRow = document.getElementById(`adExpandRow_${adId}`);
        const btn = document.getElementById(`btnExpandAd_${adId}`);
        if (!subRow) return;

        const isClosed = subRow.style.display === 'none' || !subRow.style.display;
        if (isClosed) {
            subRow.style.display = 'table-row';
            if (btn) btn.classList.add('open');

            const container = document.getElementById(`adExpandRowsContainer_${adId}`);
            if (container) {
                container.innerHTML = '';
                const ad = globalCommercialsCache.find(a => String(a.id) === String(adId));
                let links = [];
                if (ad && ad.linkButtons) {
                    try {
                        links = typeof ad.linkButtons === 'string' ? JSON.parse(ad.linkButtons) : ad.linkButtons;
                    } catch (e) {}
                }

                if (Array.isArray(links) && links.length > 0) {
                    links.forEach(l => {
                        expandRowCounter++;
                        container.insertAdjacentHTML('beforeend', createAdLinkRowHtml(`adExp_${adId}`, expandRowCounter, l));
                    });
                } else {
                    expandRowCounter++;
                    container.insertAdjacentHTML('beforeend', createAdLinkRowHtml(`adExp_${adId}`, expandRowCounter, {}));
                }
            }
        } else {
            subRow.style.display = 'none';
            if (btn) btn.classList.remove('open');
        }
    };

    window.addAdExpandRowItem = function (adId) {
        const container = document.getElementById(`adExpandRowsContainer_${adId}`);
        if (!container) return;
        expandRowCounter++;
        container.insertAdjacentHTML('beforeend', createAdLinkRowHtml(`adExp_${adId}`, expandRowCounter, {}));
    };

    window.saveAdExpandLinks = function (adId) {
        const links = collectAdLinkButtons(`adExpandRowsContainer_${adId}`, `adExp_${adId}`);
        const saveBtn = document.getElementById(`btnSaveAdExpand_${adId}`);
        const statusSpan = document.getElementById(`adExpandSaveStatus_${adId}`);

        if (saveBtn) {
            saveBtn.disabled = true;
            saveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Kaydediliyor...';
        }

        const formData = new URLSearchParams();
        formData.append('id', adId);
        formData.append('linkButtons', JSON.stringify(links));

        fetch('/admin/update-commercial-links', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded'
            },
            body: formData.toString()
        })
            .then(res => {
                if (!res.ok) throw new Error('Sunucu hatası: ' + res.status);
                return res.text();
            })
            .then(() => {
                // Update local cache
                const ad = globalCommercialsCache.find(a => String(a.id) === String(adId));
                if (ad) {
                    ad.linkButtons = JSON.stringify(links);
                }

                // Update chips badge cell in the main row immediately
                const cell = document.getElementById(`adLinksBadgesCell_${adId}`);
                if (cell) {
                    if (links.length > 0) {
                        cell.innerHTML = '<div class="ad-links-badge-group">' + links.map(l => {
                            const cfg = AD_LINK_TYPES.find(t => t.type === l.type) || { icon: 'fas fa-link', chipClass: 'chip-custom' };
                            return `<span class="ad-link-chip ${cfg.chipClass}" title="${escapeHtml(l.url || '')}"><i class="${cfg.icon}"></i> ${escapeHtml(l.title || l.type)}</span>`;
                        }).join('') + '</div>';
                    } else {
                        cell.innerHTML = '<span class="ad-link-none-badge">Buton Yok</span>';
                    }
                }

                if (statusSpan) {
                    statusSpan.style.display = 'inline-flex';
                    statusSpan.innerHTML = '<i class="fas fa-check-circle"></i> Başarıyla Kaydedildi!';
                    setTimeout(() => {
                        statusSpan.style.display = 'none';
                    }, 3500);
                }
            })
            .catch(err => {
                console.error('Bağlantı güncelleme hatası:', err);
                alert('Bağlantılar kaydedilirken hata oluştu: ' + err.message);
            })
            .finally(() => {
                if (saveBtn) {
                    saveBtn.disabled = false;
                    saveBtn.innerHTML = '<i class="fas fa-save"></i> DEĞİŞİKLİKLERİ KAYDET';
                }
            });
    };

    window.deleteCommercial = function (id, name) {
        if (!confirm(`'${name}' reklamını silmek istediğinize emin misiniz?`)) return;
        fetch(`/admin/delete-commercial?id=${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) {
                    alert("Başarıyla silindi.");
                    fetchCommercials();
                } else {
                    alert("Silinirken hata oluştu.");
                }
            });
    };
    window.deleteAd = window.deleteCommercial;

    /* --- Reklam Gösterim Olasılığı Yönetimi --- */
    function getCommercialProbabilityText(val) {
        const p = parseInt(val, 10);
        if (isNaN(p) || p <= 0) return 'Kapalı (%0 - Hiçbir videoda reklam çıkmaz)';
        if (p < 25) return `Düşük Yoğunluk (%${p})`;
        if (p === 30) return `Varsayılan Seviye (%30)`;
        if (p < 50) return `Orta Seviye (%${p})`;
        if (p < 80) return `Yüksek Yoğunluk (%${p})`;
        if (p < 100) return `Çok Yüksek Yoğunluk (%${p})`;
        return 'Maksimum (%100 - Her açılışta reklam çıkar)';
    }

    function updateCommercialProbabilityUI(val) {
        let p = parseInt(val, 10);
        if (isNaN(p)) p = 0;
        if (p < 0) p = 0;
        if (p > 100) p = 100;

        const rangeEl = document.getElementById('commercialProbabilityRange') || document.getElementById('adProbabilityRange');
        const numberEl = document.getElementById('commercialProbabilityNumberInput') || document.getElementById('adProbabilityNumberInput');
        const displayEl = document.getElementById('commercialProbabilityDisplay') || document.getElementById('adProbabilityDisplay');
        const headerValEl = document.getElementById('commercialProbabilityHeaderVal') || document.getElementById('adProbabilityHeaderVal');
        const rangeValEl = document.getElementById('commercialProbabilityRangeValue') || document.getElementById('adProbabilityRangeValue');
        const descEl = document.getElementById('commercialProbabilityStateDesc') || document.getElementById('adProbabilityStateDesc');

        if (rangeEl && parseInt(rangeEl.value, 10) !== p) rangeEl.value = p;
        if (numberEl && parseInt(numberEl.value, 10) !== p) numberEl.value = p;
        if (displayEl) displayEl.innerText = p;
        if (headerValEl) headerValEl.innerText = `%${p}`;
        if (rangeValEl) rangeValEl.innerText = `%${p}`;
        if (descEl) descEl.innerText = getCommercialProbabilityText(p);
    }

    function fetchCommercialProbability() {
        const rangeEl = document.getElementById('commercialProbabilityRange') || document.getElementById('adProbabilityRange');
        if (!rangeEl) return;

        fetch('/admin/settings/commercial-probability')
            .then(res => {
                if (!res.ok) throw new Error('Ayar alınamadı');
                return res.json();
            })
            .then(data => {
                if (typeof data.probability !== 'undefined') {
                    updateCommercialProbabilityUI(data.probability);
                }
            })
            .catch(err => console.error('Reklam olasılığı alınamadı:', err));
    }
    window.fetchCommercialProbability = fetchCommercialProbability;
    window.fetchAdProbability = fetchCommercialProbability;

    window.onCommercialProbabilityRangeInput = function (val) {
        updateCommercialProbabilityUI(val);
    };
    window.onAdProbabilityRangeInput = window.onCommercialProbabilityRangeInput;

    window.onCommercialProbabilityNumberInput = function (val) {
        if (val === '' || isNaN(val)) return;
        updateCommercialProbabilityUI(val);
    };
    window.onAdProbabilityNumberInput = window.onCommercialProbabilityNumberInput;

    window.saveCommercialProbability = function () {
        const rangeEl = document.getElementById('commercialProbabilityRange') || document.getElementById('adProbabilityRange');
        const numberEl = document.getElementById('commercialProbabilityNumberInput') || document.getElementById('adProbabilityNumberInput');
        const saveBtn = document.getElementById('saveCommercialProbabilityBtn') || document.getElementById('saveAdProbabilityBtn');
        const statusSpan = document.getElementById('commercialProbabilitySaveStatus') || document.getElementById('adProbabilitySaveStatus');

        let rawVal = numberEl ? numberEl.value : (rangeEl ? rangeEl.value : '30');
        let probability = parseInt(rawVal, 10);
        if (isNaN(probability) || probability < 0 || probability > 100) {
            alert('Geçersiz olasılık değeri! Lütfen 0 ile 100 arasında bir değer girin.');
            return;
        }

        if (saveBtn) {
            saveBtn.disabled = true;
            saveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> KAYDEDİLİYOR...';
        }

        const formData = new URLSearchParams();
        formData.append('probability', probability);

        fetch('/admin/settings/commercial-probability', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
            },
            body: formData.toString()
        })
            .then(res => {
                if (!res.ok) throw new Error('Kaydedilirken hata oluştu');
                return res.text();
            })
            .then(msg => {
                updateCommercialProbabilityUI(probability);
                if (statusSpan) {
                    statusSpan.style.display = 'inline-flex';
                    setTimeout(() => {
                        statusSpan.style.display = 'none';
                    }, 3500);
                }
            })
            .catch(err => {
                alert('Ayar kaydedilirken bir hata oluştu: ' + err.message);
            })
            .finally(() => {
                if (saveBtn) {
                    saveBtn.disabled = false;
                    saveBtn.innerHTML = '<i class="fas fa-save"></i> AYARI KAYDET';
                }
            });
    };
    window.saveAdProbability = window.saveCommercialProbability;

    /* ===========================================================
       REKLAM TURLERI ACMA / KAPATMA YONETIMI
       =========================================================== */
    let currentAdSettings = {
        videoAds: true,
        socialBar: true,
        skyscraperAds: true,
        bannerAds: true,
        supportButton: true
    };

    function updateAdStatusBadge(key, enabled) {
        const statusEl = document.getElementById(`adStatus_${key}`);
        if (!statusEl) return;
        if (enabled) {
            statusEl.innerText = 'AÇIK';
            statusEl.style.color = '#10b981';
        } else {
            statusEl.innerText = 'KAPALI';
            statusEl.style.color = '#ef4444';
        }
    }

    function fetchAdFormatSettings() {
        fetch('/admin/settings/ads')
            .then(res => {
                if (!res.ok) throw new Error('Ayar alinamadi');
                return res.json();
            })
            .then(data => {
                currentAdSettings = Object.assign(currentAdSettings, data);
                ['videoAds', 'socialBar', 'skyscraperAds', 'bannerAds', 'supportButton'].forEach(key => {
                    const toggle = document.getElementById(`adToggle_${key}`);
                    if (toggle) {
                        toggle.checked = !!currentAdSettings[key];
                        updateAdStatusBadge(key, toggle.checked);
                    }
                });
            })
            .catch(err => console.error('Reklam ayarlari alinamadi:', err));
    }
    window.fetchAdFormatSettings = fetchAdFormatSettings;

    window.onAdToggleChange = function (key, checked) {
        currentAdSettings[key] = checked;
        updateAdStatusBadge(key, checked);
        saveAdSettingsPayload({ [key]: checked });
    };

    window.toggleAllAds = function (enable) {
        const keys = ['videoAds', 'socialBar', 'skyscraperAds', 'bannerAds', 'supportButton'];
        const payload = {};
        keys.forEach(k => {
            currentAdSettings[k] = enable;
            payload[k] = enable;
            const toggle = document.getElementById(`adToggle_${k}`);
            if (toggle) toggle.checked = enable;
            updateAdStatusBadge(k, enable);
        });
        saveAdSettingsPayload(payload);
    };

    function saveAdSettingsPayload(payload) {
        const msgEl = document.getElementById('adSettingsAutoSaveMsg');
        fetch('/admin/settings/ads', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        })
        .then(res => {
            if (!res.ok) throw new Error('Kaydedilemedi');
            if (msgEl) {
                msgEl.style.display = 'inline-flex';
                setTimeout(() => { msgEl.style.display = 'none'; }, 2500);
            }
        })
        .catch(err => alert('Ayar kaydedilirken hata olustu: ' + err.message));
    }

    /* ===========================================================
       FİLM YÖNETİMİ
       =========================================================== */
    const movieForm = document.getElementById('movieForm');
    const movieCancelBtn = document.getElementById('cancelMovieEditBtn');
    const movieSubmitBtn = document.getElementById('movieSubmitBtn');
    const movieFileInput = document.getElementById('movieFile');
    const movieImageInput = document.getElementById('movieImage');
    const movieIdInput = document.getElementById('movieId');
    const moviePosterUrlInput = document.getElementById('movieImageUrl');

    // Live preview for file selection
    movieImageInput.addEventListener('change', function () {
        if (this.files && this.files[0]) {
            const reader = new FileReader();
            reader.onload = (e) => updatePosterPreview('movie', e.target.result);
            reader.readAsDataURL(this.files[0]);
        }
    });

    // Live preview for URL input
    moviePosterUrlInput.addEventListener('input', function () {
        const url = this.value.trim();
        lastFetchedPosterUrl = url; // Manually entering a URL counts as the source
        updatePosterPreview('movie', url);
    });

    movieForm.addEventListener('submit', function (e) {
        e.preventDefault();
        const movieId = movieIdInput.value;
        const isEditMode = movieId !== "";

        if (isEditMode) {
            const formData = new FormData();
            formData.append('id', movieId);
            formData.append('name', document.getElementById('movieName').value);
            formData.append('category', document.getElementById('movieCategory').value);
            formData.append('summary', document.getElementById('movieSummary').value);
            formData.append('releaseYear', document.getElementById('movieYear').value);
            formData.append('language', document.getElementById('movieLanguage').value);
            formData.append('country', document.getElementById('movieCountry').value);
            formData.append('isAdult', document.getElementById('movieIsAdult') && document.getElementById('movieIsAdult').checked ? 'true' : 'false');
            formData.append('movieType', document.getElementById('movieType') ? document.getElementById('movieType').value : 'Film');

            if (movieImageInput.files.length > 0) {
                formData.append('image', movieImageInput.files[0]);
            }
            if (lastFetchedPosterUrl) {
                formData.append('imageUrl', lastFetchedPosterUrl);
            }
            if (movieFileInput.files.length > 0) {
                formData.append('file', movieFileInput.files[0]);
            }
            if (document.getElementById('movieCastData') && document.getElementById('movieCastData').value) {
                formData.append('castData', document.getElementById('movieCastData').value);
            }
            const movieUpId = document.getElementById('movieUpcomingPublishId') ? document.getElementById('movieUpcomingPublishId').value : '';
            if (movieUpId) {
                formData.append('upcomingPublishId', movieUpId);
            }

            const hasVideoFile = movieFileInput.files.length > 0;
            movieSubmitBtn.innerText = "KONTROL EDİLİYOR...";
            movieSubmitBtn.disabled = true;

            const name = document.getElementById('movieName').value;
            fetch(`/admin/check-movie-collision?name=${encodeURIComponent(name)}&excludeId=${movieId}`)
                .then(r => r.json())
                .then(async check => {
                    if (check.collision) {
                        if (!confirm(check.message)) {
                            movieSubmitBtn.innerHTML = '<i class="fas fa-save"></i> FİLMİ GÜNCELLE';
                            movieSubmitBtn.disabled = false;
                            return;
                        }
                        formData.append('overwrite', 'true');
                    }

                    movieSubmitBtn.innerText = "GÜNCELLENİYOR...";
                    // movieSubmitBtn.disabled = true; // Already disabled

                    if (hasVideoFile) {
                        uploadDataWithProgress('/admin/update-movie', formData, 'movieForm', 'progressWrapperMovie', 'progressBarMovie', 'percentMovie', async (res) => {
                            await saveExternalSources(movieId, 'movie');
                            alert("Film başarıyla güncellendi.");
                            resetMovieForm();
                            fetchMovies();
                        });
                    } else {
                    fetch('/admin/update-movie', {
                        method: 'POST',
                        body: formData
                    }).then(async res => {
                        if (res.status === 409) {
                            const errorData = await res.json();
                            if (confirm(errorData.error || "Çakışma mevcut! Üzerine yazmak ister misiniz?")) {
                                formData.delete('overwrite');
                                formData.append('overwrite', 'true');
                                // Resubmit
                                const overwriteRes = await fetch('/admin/update-movie', { method: 'POST', body: formData });
                                if (overwriteRes.ok) {
                                    return overwriteRes.json();
                                } else {
                                    throw new Error("Üzerine yazma işleminde hata oluştu: " + await overwriteRes.text());
                                }
                            } else {
                                throw new Error("İşlem kullanıcı tarafından iptal edildi.");
                            }
                        }
                        if (!res.ok) throw new Error(await res.text());
                        return res.json();
                    }).then(async data => {
                        const id = data.id || movieId;
                        await saveExternalSources(id, 'movie');
                        alert(data.message || "Film güncellendi.");
                        resetMovieForm(); fetchMovies();
                    }).catch(error => {
                        alert(error.message || error);
                    }).finally(() => {
                        movieSubmitBtn.disabled = false;
                        movieSubmitBtn.innerHTML = '<i class="fas fa-save"></i> FİLMİ GÜNCELLE';
                    });
                    }
                }).catch(err => {
                    alert("Hata: " + err.message);
                    movieSubmitBtn.innerHTML = '<i class="fas fa-save"></i> FİLMİ GÜNCELLE';
                    movieSubmitBtn.disabled = false;
                });
        } else {
            const name = document.getElementById('movieName').value.trim();
            if (!name) {
                alert("Lütfen film adını giriniz!");
                document.getElementById('movieName').focus();
                return;
            }

            const hasMovieFile = movieFileInput.files.length > 0;
            const movieSources = document.querySelectorAll('#movieSourcesList .source-row');
            let hasValidSource = false;
            movieSources.forEach(row => {
                if (row.querySelector('.source-url')?.value.trim()) hasValidSource = true;
            });
            if (!hasMovieFile && !hasValidSource) {
                alert("Lütfen bir film videosu yükleyin veya en az bir dış kaynak (iframe) linki ekleyin!");
                return;
            }

            const formData = new FormData();
            formData.append('name', name);
            formData.append('category', document.getElementById('movieCategory').value);
            formData.append('summary', document.getElementById('movieSummary').value);
            formData.append('releaseYear', document.getElementById('movieYear').value);
            formData.append('language', document.getElementById('movieLanguage').value);
            formData.append('country', document.getElementById('movieCountry').value);
            formData.append('isAdult', document.getElementById('movieIsAdult') && document.getElementById('movieIsAdult').checked ? 'true' : 'false');
            formData.append('movieType', document.getElementById('movieType') ? document.getElementById('movieType').value : 'Film');
            if (movieFileInput.files.length > 0) formData.append('file', movieFileInput.files[0]);
            if (movieImageInput.files.length > 0) formData.append('image', movieImageInput.files[0]);
            if (lastFetchedPosterUrl) formData.append('imageUrl', lastFetchedPosterUrl);
            if (document.getElementById('movieCastData') && document.getElementById('movieCastData').value) {
                formData.append('castData', document.getElementById('movieCastData').value);
            }
            const movieUpId = document.getElementById('movieUpcomingPublishId') ? document.getElementById('movieUpcomingPublishId').value : '';
            if (movieUpId) {
                formData.append('upcomingPublishId', movieUpId);
            }

            movieSubmitBtn.innerText = "KONTROL EDİLİYOR...";
            movieSubmitBtn.disabled = true;

            fetch(`/admin/check-movie-collision?name=${encodeURIComponent(name)}`)
                .then(r => r.json())
                .then(async check => {
                    if (check.collision) {
                        if (!confirm(check.message)) {
                            movieSubmitBtn.innerText = "FİLMİ KAYDET"; // Reset to original text
                            movieSubmitBtn.disabled = false;
                            return;
                        }
                        formData.append('overwrite', 'true');
                    }
                    movieSubmitBtn.innerText = "YÜKLENİYOR...";
                    uploadDataWithProgress('/admin/add-movie', formData, 'movieForm', 'progressWrapperMovie', 'progressBarMovie', 'percentMovie', async (res) => {
                        try {
                            const data = JSON.parse(res);
                            if (data.id) await saveExternalSources(data.id, 'movie');
                        } catch (e) { console.error("Source save error:", e); } // Keep original error logging
                        resetMovieForm(); fetchMovies();
                        if (typeof fetchUpcoming === 'function') fetchUpcoming();
                    });
                }).catch(err => {
                    alert("Hata: " + err.message);
                    movieSubmitBtn.innerText = "FİLMİ KAYDET"; // Reset to original text
                    movieSubmitBtn.disabled = false;
                });
        }
    });

    function fetchMovies() {
        fetch('/admin/movies')
            .then(res => res.json())
            .then(movies => {
                window.currentMovies = movies;
                fetchDashboardStats();
                const tbody = document.querySelector('#movieTable tbody');
                tbody.innerHTML = '';
                movies.forEach(movie => {
                    const tr = document.createElement('tr');
                    const safeId = escapeHtml(movie.id || '');
                    const safeName = escapeHtml(movie.name || '');
                    const safeCat = escapeHtml(movie.category || '');
                    const safeType = escapeHtml(movie.movieType || 'BL');
                    tr.innerHTML = `
                        <td><input type="checkbox" class="movie-checkbox" value="${safeId}"></td>
                        <td style="font-weight: 600;" class="movie-name-cell">
                            ${safeName} ${(movie.movieType === 'BL' || movie.movieType === 'GL' || movie.bl || movie.isBl) ? `<span class="badge" style="background: rgba(233, 30, 99, 0.2); color: #ff4081; border: 1px solid rgba(233, 30, 99, 0.4); font-size: 10px; padding: 2px 6px; border-radius: 4px; margin-left: 6px;">${safeType}</span>` : ''}
                        </td>
                        <td>${escapeHtml(movie.releaseYear ?? '')}</td>
                        <td style="color: var(--text-dim);">${safeCat}</td>
                        <td>
                            <button type="button" class="btn btn-sm toggle-btn ${movie.hidden ? 'btn-success' : 'btn-secondary'}">
                                <i class="fas ${movie.hidden ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${movie.hidden ? 'GÖSTER' : 'GİZLE'}</span>
                            </button>
                            <button type="button" class="btn btn-sm btn-edit"><i class="fas fa-edit"></i> DÜZENLE</button>
                            <button type="button" class="btn btn-sm btn-danger"><i class="fas fa-trash"></i> SİL</button>
                        </td>
                    `;
                    tr.querySelector('.movie-checkbox')?.addEventListener('change', (e) => toggleMovieSelection(movie.id, e.target.checked));
                    const toggleBtn = tr.querySelector('.toggle-btn');
                    toggleBtn?.addEventListener('click', () => toggleMovieHidden(movie.id, movie.hidden, toggleBtn));
                    tr.querySelector('.btn-edit')?.addEventListener('click', (e) => editMovie(movie, e));
                    tr.querySelector('.btn-danger')?.addEventListener('click', () => deleteMovie(movie.id, movie.name || ''));
                    tbody.appendChild(tr);
                });
                if (window.applyArchiveFilters) window.applyArchiveFilters();
            })
            .catch(err => console.error("Film listesi hatası:", err));
    }



    window.editMovie = function (movie, event) {
        lastFetchedPosterUrl = ""; // Reset stale URL
        if (event && (event.shiftKey || event.ctrlKey || event.metaKey)) {
            const url = new URL(window.location.href);
            url.searchParams.set('editMovie', movie.id);
            window.open(url.toString(), '_blank');
            return;
        }
        movieIdInput.value = movie.id || '';
        document.getElementById('movieName').value = movie.name || '';
        document.getElementById('movieCategory').value = movie.category || '';
        document.getElementById('movieSummary').value = movie.summary || '';
        document.getElementById('movieYear').value = movie.releaseYear ?? '';

        // isAdult
        const isAdultCheckbox = document.getElementById('movieIsAdult');
        if (isAdultCheckbox) isAdultCheckbox.checked = movie.adult || movie.isAdult || false;

        // Film Türü
        const movieTypeSelect = document.getElementById('movieType');
        if (movieTypeSelect) {
            movieTypeSelect.value = movie.movieType || (movie.isBl || movie.bl ? 'BL' : 'Film');
        }

        // Country population
        document.getElementById('movieCountry').value = movie.country || 'kr';

        // Language matching (defensive)
        const languageSelect = document.getElementById('movieLanguage');
        const incomingLang = movie.language ? movie.language.trim() : "";

        let found = false;
        for (let i = 0; i < languageSelect.options.length; i++) {
            if (languageSelect.options[i].value === incomingLang) {
                languageSelect.selectedIndex = i;
                found = true;
                break;
            }
        }
        if (!found) languageSelect.value = "Türkçe"; // Default if not found

        // Update Poster Preview
        updatePosterPreview('movie', `/media/image/${movie.id}?t=${Date.now()}`);

        // Setup Delete Main Source Button
        const btnDeleteMovieSource = document.getElementById('btnDeleteMovieSource');
        if (btnDeleteMovieSource) {
            btnDeleteMovieSource.style.display = 'block';
            btnDeleteMovieSource.onclick = () => {
                if (confirm(`'${movie.name}' filminin ana video kaynağını silmek istediğinize emin misiniz? (Film bilgileri ve dış kaynaklar silinmez)`)) {
                    fetch('/admin/delete-movie-source?id=' + movie.id, { method: 'DELETE' })
                        .then(res => {
                            if (res.ok) {
                                alert("Ana kaynak başarıyla silindi.");
                                fetchMovies();
                                resetMovieForm();
                            } else {
                                res.text().then(msg => alert("Hata: " + msg));
                            }
                        });
                }
            };
        }

        const movieBanner = document.getElementById('movieFormStatus');
        if (movieBanner) {
            movieBanner.style.display = 'flex';
            const modeText = document.getElementById('movieFormModeText');
            if (modeText) modeText.innerHTML = `<strong>${escapeHtml(movie.name || "Film")}</strong> (${movie.releaseYear || ''})`;
        }

        movieSubmitBtn.innerHTML = '<i class="fas fa-save"></i> FİLMİ GÜNCELLE';
        movieSubmitBtn.classList.remove('btn-primary');
        movieSubmitBtn.classList.add('btn-edit-mode-active');
        movieSubmitBtn.style.backgroundColor = "";
        movieSubmitBtn.style.color = "";
        movieCancelBtn.style.display = "inline-flex";
        movieFileInput.removeAttribute('required');

        // Switch to movie section
        const movieLink = document.querySelector('.nav-link[data-section="movie-section"]');
        if (movieLink) movieLink.click();
        const mSection = document.getElementById('movie-section');
        if (mSection) mSection.scrollIntoView({ behavior: 'smooth' });

        // Load External Sources
        document.getElementById('movieSourcesList').innerHTML = '';
        fetch(`/media/video/${movie.id}/sources`)
            .then(res => res.json())
            .then(sources => {
                sources.forEach(src => addSourceField('movie', src.sourceName, src.sourceUrl));
            });
    };



    function resetMovieForm() {
        movieForm.reset();
        if (document.getElementById('movieCastData')) document.getElementById('movieCastData').value = '';
        movieIdInput.value = "";
        const movieUpBanner = document.getElementById('movieUpcomingPublishBanner');
        if (movieUpBanner) movieUpBanner.style.display = 'none';
        const movieUpId = document.getElementById('movieUpcomingPublishId');
        if (movieUpId) movieUpId.value = '';
        const movieBanner = document.getElementById('movieFormStatus');
        if (movieBanner) movieBanner.style.display = 'none';
        document.getElementById('movieSourcesList').innerHTML = '';
        movieSubmitBtn.innerHTML = '<i class="fas fa-save"></i> FİLMİ KAYDET';
        movieSubmitBtn.classList.remove('btn-edit-mode-active');
        movieSubmitBtn.classList.add('btn-primary');
        movieSubmitBtn.style.backgroundColor = "";
        movieSubmitBtn.style.color = "";
        movieCancelBtn.style.display = "none";
        updateVideoRequirement('movie');

        const btnDeleteMovieSource = document.getElementById('btnDeleteMovieSource');
        if (btnDeleteMovieSource) {
            btnDeleteMovieSource.style.display = 'none';
            btnDeleteMovieSource.onclick = null;
        }

        if (movieImageInput) movieImageInput.value = "";
        if (moviePosterUrlInput) moviePosterUrlInput.value = "";
        document.getElementById('movieCountry').value = 'kr';
        const isAdultCheckbox = document.getElementById('movieIsAdult');
        if (isAdultCheckbox) isAdultCheckbox.checked = false;
        const movieTypeSelect = document.getElementById('movieType');
        if (movieTypeSelect) movieTypeSelect.value = 'Film';
        lastFetchedPosterUrl = "";
        updatePosterPreview('movie', null);
        resetFileInputs();
    }

    window.deleteMovie = function (id, name) {
        if (!confirm(`'${name}' filmini silmek istediğinize emin misiniz?`)) return;

        fetch(`/admin/delete-movie?id=${id}`, {
            method: 'DELETE'
        }).then(res => {
            if (res.ok) {
                alert("Film başarıyla silindi.");
                fetchMovies();
            } else {
                res.text().then(msg => alert("Hata: " + msg));
            }
        }).catch(err => alert("Silme işlemi sırasında hata oluştu: " + err));
    };


    /* ===========================================================
       DİZİ YÖNETİMİ
       =========================================================== */
    const seriesForm = document.getElementById('seriesForm');
    const seriesIdInput = document.getElementById('seriesId');
    const episodeIdInput = document.getElementById('episodeId');
    const seriesCancelBtn = document.getElementById('cancelSeriesEditBtn');
    const seriesSubmitBtn = document.getElementById('seriesSubmitBtn');
    const seriesFileInput = document.getElementById('seriesFile');
    const seriesImageInput = document.getElementById('seriesImage');
    const seriesPosterUrlInput = document.getElementById('seriesImageUrl');

    // Live preview for file selection
    seriesImageInput.addEventListener('change', function () {
        if (this.files && this.files[0]) {
            const reader = new FileReader();
            reader.onload = (e) => updatePosterPreview('series', e.target.result);
            reader.readAsDataURL(this.files[0]);
        }
    });

    // Live preview for URL input
    seriesPosterUrlInput.addEventListener('input', function () {
        const url = this.value.trim();
        lastFetchedPosterUrl = url;
        updatePosterPreview('series', url);
    });

    // Series existence check
    const seriesNameInput = document.getElementById('seriesName');
    const seriesExistsWarning = document.createElement('div');
    seriesExistsWarning.style.color = 'var(--danger)';
    seriesExistsWarning.style.fontSize = '0.85rem';
    seriesExistsWarning.style.marginTop = '5px';
    seriesExistsWarning.style.display = 'none';
    seriesExistsWarning.innerHTML = '<i class="fas fa-exclamation-triangle"></i> Bu isimde bir dizi zaten mevcut!';
    seriesNameInput.parentNode.appendChild(seriesExistsWarning);

    let checkTimeout;
    seriesNameInput.addEventListener('input', function () {
        const name = this.value.trim();
        const mode = document.querySelector('input[name="seriesMode"]:checked').value;
        const sId = seriesIdInput.value;

        // Only check in "new" mode and when not editing
        if (mode !== 'new' || sId !== "" || name.length < 2) {
            seriesExistsWarning.style.display = 'none';
            return;
        }

        clearTimeout(checkTimeout);
        checkTimeout = setTimeout(async () => {
            try {
                const res = await fetch(`/admin/series/check?name=${encodeURIComponent(name)}`);
                const data = await res.json();
                if (data.exists) {
                    seriesExistsWarning.style.display = 'block';
                } else {
                    seriesExistsWarning.style.display = 'none';
                }
            } catch (e) { console.error("Check failed", e); }
        }, 500);
    });

    seriesForm.addEventListener('submit', async function (e) {
        e.preventDefault();
        const sId = seriesIdInput.value;
        const epId = episodeIdInput.value;
        const mode = document.querySelector('input[name="seriesMode"]:checked').value;

        // Form Mode Handling
        if (sId !== "" && epId === "") {
            // SERIES METADATA EDIT MODE
            const formData = new FormData();
            formData.append('id', sId);
            formData.append('name', document.getElementById('seriesName').value);
            formData.append('category', document.getElementById('seriesCategory').value);
            formData.append('summary', document.getElementById('seriesSummary').value);
            formData.append('language', document.getElementById('seriesLanguage').value);
            formData.append('country', document.getElementById('seriesCountry').value);
            formData.append('seriesType', document.getElementById('seriesType').value);
            formData.append('finalStatus', document.getElementById('seriesStatus').value);
            if (seriesImageInput.files.length > 0) {
                formData.append('image', seriesImageInput.files[0]);
            }
            if (lastFetchedPosterUrl) {
                formData.append('imageUrl', lastFetchedPosterUrl);
            }

            seriesSubmitBtn.innerText = "GÜNCELLENİYOR...";
            seriesSubmitBtn.disabled = true;

            fetch('/admin/update-series', {
                method: 'POST',
                body: formData
            }).then(res => {
                if (!res.ok) {
                    if (res.status === 302 || res.status === 0) {
                        throw new Error("Oturum süresi dolmuş olabilir veya yetki hatası (302). Lütfen sayfayı yenileyip tekrar giriş yapın.");
                    }
                    return res.text().then(text => { throw new Error(`Sunucu Hatası (${res.status}): ${text}`); });
                }
                return res.json();
            }).then(data => {
                alert(data.message || "Dizi bilgileri güncellendi.");
                resetSeriesForm();
                fetchSeries();
            }).catch(err => {
                console.error("Update Series Error:", err);
                alert("Hata: " + err.message);
            }).finally(() => {
                seriesSubmitBtn.disabled = false;
                seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> DİZİ BİLGİSİNİ GÜNCELLE';
            });
            return;
        }

        if (epId !== "") {
            // EPISODE EDIT MODE
            const targetSeriesId = sId || seriesIdInput.value || "";
            const season = parseInt(document.getElementById('seasonNum').value, 10) || 1;
            const episodeNum = parseInt(document.getElementById('episodeNum').value, 10) || 1;
            const hasVideoFile = seriesFileInput.files.length > 0;
            const formData = new FormData();
            formData.append('episodeId', epId);
            formData.append('season', season);
            formData.append('episodeNum', episodeNum);

            // Add finalStatus even in episode edit mode
            let finalStatus = 0;
            const seriesStatusEl = document.getElementById('seriesStatus');
            const episodeSeriesStatusEl = document.getElementById('episodeSeriesStatus');
            if (seriesStatusEl && seriesStatusEl.offsetParent !== null) {
                finalStatus = seriesStatusEl.value;
            } else if (episodeSeriesStatusEl && episodeSeriesStatusEl.offsetParent !== null) {
                finalStatus = episodeSeriesStatusEl.value;
            }
            formData.append('finalStatus', finalStatus);
            formData.append('isAdult', document.getElementById('episodeIsAdult') && document.getElementById('episodeIsAdult').checked ? 'true' : 'false');

            if (hasVideoFile) {
                formData.append('file', seriesFileInput.files[0]);
            }

            seriesSubmitBtn.innerText = "KONTROL EDİLİYOR...";
            seriesSubmitBtn.disabled = true;

            const checkUrl = `/admin/check-episode-collision?seriesId=${encodeURIComponent(targetSeriesId)}&season=${season}&episodeNum=${episodeNum}&excludeId=${encodeURIComponent(epId)}`;
            fetch(checkUrl)
                .then(r => r.json())
                .then(check => {
                    if (check.collision) {
                        if (!confirm(check.message)) {
                            seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> BÖLÜMÜ GÜNCELLE';
                            seriesSubmitBtn.disabled = false;
                            return;
                        }
                        formData.append('overwrite', 'true');
                    }
                    seriesSubmitBtn.innerText = "BÖLÜM GÜNCELLENİYOR...";
                    if (hasVideoFile) {
                    uploadDataWithProgress('/admin/update-episode', formData, 'seriesForm', 'progressWrapperSeries', 'progressBarSeries', 'percentSeries', async (res) => {
                        await saveExternalSources(epId, 'series');
                        alert("Bölüm başarıyla güncellendi.");
                        resetSeriesForm();
                        fetchSeries();
                    });
                    } else {
                        fetch('/admin/update-episode', {
                            method: 'POST',
                            body: formData
                        }).then(async res => {
                            if (!res.ok) {
                                const errText = await res.text();
                                throw new Error(errText);
                            }
                            return res.json();
                        }).then(async data => {
                            await saveExternalSources(epId, 'series');
                            alert(data.message || "Bölüm başarıyla güncellendi.");
                            resetSeriesForm();
                            fetchSeries();
                        }).catch(err => {
                            alert("Bölüm güncelleme hatası: " + err.message);
                        }).finally(() => {
                            seriesSubmitBtn.disabled = false;
                            seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> BÖLÜMÜ GÜNCELLE';
                        });
                    }
                }).catch(err => {
                    alert("Çakışma kontrol hatası: " + err.message);
                    seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> BÖLÜMÜ GÜNCELLE';
                    seriesSubmitBtn.disabled = false;
                });
            return;
        }
        // ADD NEW SERIES or ADD TO EXISTING SERIES (DYNAMIC EPISODE ROWS)
        const cards = document.querySelectorAll('#episodeRowsContainer .episode-card-item');
        if (cards.length === 0) {
            alert("Lütfen en az bir bölüm ekleyin! (Yukarıdaki '+ Bölüm Ekle' butonunu kullanabilirsiniz)");
            return;
        }

        const existingId = document.getElementById('selectedSeriesId').value;
        if (mode === 'existing') {
            if (!existingId) return alert("Lütfen bir dizi seçin!");
        } else {
            const name = seriesNameInput.value.trim();
            if (!name) return alert("Lütfen dizi adını giriniz!");
            try {
                const res = await fetch(`/admin/series/check?name=${encodeURIComponent(name)}`);
                const data = await res.json();
                if (data.exists) {
                    alert("Bu isimde bir dizi zaten mevcut! Lütfen 'Mevcut Seriye Ekle' modunu kullanın.");
                    seriesExistsWarning.style.display = 'block';
                    return;
                }
            } catch (e) { }
        }

        // Validate all cards
        for (let i = 0; i < cards.length; i++) {
            const card = cards[i];
            const sInp = card.querySelector('.ep-input-season');
            const eInp = card.querySelector('.ep-input-episode');
            const sVal = parseInt(sInp ? sInp.value : 0);
            const eVal = parseInt(eInp ? eInp.value : 0);
            if (isNaN(sVal) || sVal < 1 || isNaN(eVal) || eVal < 1) {
                alert(`Lütfen ${i + 1}. bölüm kartı için geçerli bir sezon ve bölüm numarası giriniz.`);
                if (sInp) sInp.focus();
                return;
            }
            const isVideo = card.querySelector('.ep-switch-btn[data-type="video"]')?.classList.contains('active');
            const fileInput = card.querySelector('.ep-video-file-input');
            const hasVideo = isVideo && fileInput && fileInput.files.length > 0;
            const frameUrls = Array.from(card.querySelectorAll('.ep-frame-url')).filter(inp => inp.value.trim() !== '');
            if (!hasVideo && frameUrls.length === 0) {
                alert(`Lütfen ${i + 1}. bölüm için bir video dosyası seçin veya en az bir frame (iframe) linki ekleyin.`);
                return;
            }
        }

        // Start upload process
        seriesSubmitBtn.disabled = true;
        const total = cards.length;
        let currentSeriesId = (mode === 'existing') ? existingId : null;

        const progressWrapper = document.getElementById('progressWrapperSeries');
        const progressBar = document.getElementById('progressBarSeries');
        const percentSpan = document.getElementById('percentSeries');
        const progressStatus = progressWrapper.querySelector('.progress-status');
        progressWrapper.style.display = 'block';

        try {
            for (let i = 0; i < total; i++) {
                const card = cards[i];
                const season = card.querySelector('.ep-input-season').value;
                const episode = card.querySelector('.ep-input-episode').value;
                const isAdult = card.querySelector('.ep-input-adult') && card.querySelector('.ep-input-adult').checked;
                const isVideo = card.querySelector('.ep-switch-btn[data-type="video"]').classList.contains('active');
                const fileInput = card.querySelector('.ep-video-file-input');
                const file = (isVideo && fileInput && fileInput.files.length > 0) ? fileInput.files[0] : null;
                const frameName = card.querySelector('.ep-frame-name') ? card.querySelector('.ep-frame-name').value.trim() : '';
                let frameUrl = card.querySelector('.ep-frame-url') ? card.querySelector('.ep-frame-url').value.trim() : '';

                if (frameUrl) {
                    const match = frameUrl.match(/src=["']([^"']+)["']/i);
                    if (match) frameUrl = match[1];
                }

                seriesSubmitBtn.innerText = `Bölüm ${i + 1} / ${total} Yükleniyor...`;
                progressStatus.innerHTML = `Bölüm ${i + 1} / ${total} (Sezon ${season}, Bölüm ${episode}) Yükleniyor... <span id="percentSeries">0%</span>`;
                progressBar.style.width = '0%';

                const formData = new FormData();
                if (i === 0 && !currentSeriesId) {
                    formData.append('name', document.getElementById('seriesName').value);
                    formData.append('category', document.getElementById('seriesCategory').value);
                    formData.append('summary', document.getElementById('seriesSummary').value);
                    formData.append('year', document.getElementById('seriesYear').value);
                    formData.append('language', document.getElementById('seriesLanguage').value);
                    formData.append('country', document.getElementById('seriesCountry').value);
                    formData.append('seriesType', document.getElementById('seriesType').value);
                    let finalStatus = 0;
                    const seriesStatusEl = document.getElementById('seriesStatus');
                    if (seriesStatusEl) finalStatus = seriesStatusEl.value;
                    formData.append('finalStatus', finalStatus);
                    if (seriesImageInput.files.length > 0) formData.append('image', seriesImageInput.files[0]);
                    if (lastFetchedPosterUrl) formData.append('imageUrl', lastFetchedPosterUrl);
                    if (document.getElementById('seriesCastData') && document.getElementById('seriesCastData').value) {
                        formData.append('castData', document.getElementById('seriesCastData').value);
                    }
                } else {
                    formData.append('existingSeriesId', currentSeriesId);
                }

                if (i === 0) {
                    const seriesUpId = document.getElementById('seriesUpcomingPublishId') ? document.getElementById('seriesUpcomingPublishId').value : '';
                    if (seriesUpId) {
                        formData.append('upcomingPublishId', seriesUpId);
                    }
                }

                formData.append('season', season);
                formData.append('episode', episode);
                formData.append('isAdult', isAdult ? 'true' : 'false');
                formData.append('overwrite', 'true');
                if (file) {
                    formData.append('file', file);
                }

                const resText = await uploadEpisodeSinglePromise('/admin/add-series', formData, progressBar, percentSpan);
                let resData;
                try {
                    resData = JSON.parse(resText);
                } catch(err) {
                    throw new Error("Sunucu yanıtı okunamadı: " + resText);
                }

                if (resData.seriesId) {
                    currentSeriesId = resData.seriesId;
                }
                const episodeId = resData.id;

                // Save all frames for this episode
                if (episodeId) {
                    const frameItems = card.querySelectorAll('.ep-frame-item');
                    let sortIdx = 0;
                    for (let f = 0; f < frameItems.length; f++) {
                        const fItem = frameItems[f];
                        const fNameInput = fItem.querySelector('.ep-frame-name');
                        const fUrlInput = fItem.querySelector('.ep-frame-url');
                        const fName = fNameInput ? fNameInput.value.trim() : '';
                        let fUrl = fUrlInput ? fUrlInput.value.trim() : '';

                        if (fUrl) {
                            fUrl = extractUrlFromIframeOrLink(fUrl);
                            const finalName = fName || getSourceNameFromUrl(fUrl) || '';

                            await fetch('/admin/add-source', {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/json' },
                                body: JSON.stringify({
                                    contentId: episodeId,
                                    sourceName: finalName,
                                    sourceUrl: fUrl,
                                    sortOrder: sortIdx++
                                })
                            });
                        }
                    }
                }
            }

            alert(`Tebrikler! Toplam ${total} adet bölüm başarıyla eklendi.`);
            resetSeriesForm();
            fetchSeries();
            if (typeof fetchUpcoming === 'function') fetchUpcoming();
            if (currentSeriesId) {
                setTimeout(() => {
                    const groups = document.querySelectorAll('#seriesAccordion .series-group');
                    groups.forEach(g => {
                        const cb = g.querySelector('.series-checkbox');
                        if (cb && cb.value === currentSeriesId) {
                            const header = g.querySelector('.series-header');
                            if (header) {
                                toggleAccordion(header);
                                g.scrollIntoView({ behavior: 'smooth' });
                            }
                        }
                    });
                }, 600);
            }
        } catch (err) {
            console.error("Episode batch upload error:", err);
            alert("Hata oluştu: " + err.message);
        } finally {
            seriesSubmitBtn.disabled = false;
            seriesSubmitBtn.innerText = "KAYDET";
            progressWrapper.style.display = 'none';
        }
    });


    function fetchSeries() {
        fetch('/admin/series')
            .then(res => res.json())
            .then(seriesList => {
                window.currentSeries = seriesList;
                fetchDashboardStats(); // Update stats immediately after fetch

                const container = document.getElementById('seriesAccordion');
                const cardGrid = document.getElementById('seriesCardGrid');
                const searchFilter = document.getElementById('seriesSearchFilter');
                const selectedSeriesIdInput = document.getElementById('selectedSeriesId');

                container.innerHTML = '';
                cardGrid.innerHTML = '';

                if (seriesList.length === 0) {
                    container.innerHTML = '<div class="loading-state">Henüz hiç dizi yüklenmemiş.</div>';
                    return;
                }

                // Sort series by name
                seriesList.sort((a, b) => (a.name || "").localeCompare(b.name || "", 'tr'));

                seriesList.forEach(series => {
                    // Populate Card Grid
                    const card = document.createElement('div');
                    card.className = 'series-card';
                    card.dataset.id = series.id;
                    card.dataset.name = (series.name || "").toLowerCase();

                    // Correct poster path using MediaController endpoint
                    const posterPath = `/media/image/${series.id}`;

                    card.innerHTML = `
                        <img src="${posterPath}" class="series-card-poster" onerror="this.onerror=null; this.src='/images/placeholder.webp'">
                        <div class="series-card-info">
                            <div class="series-card-title">${series.name}</div>
                            <div class="series-card-meta">
                                <span><i class="fas fa-calendar-alt"></i> ${series.year || '-'}</span>
                                &bull;
                                <span><i class="fas fa-language"></i> ${series.language || '-'}</span>
                            </div>
                        </div>
                    `;

                    card.onclick = () => {
                        document.querySelectorAll('.series-card').forEach(c => c.classList.remove('selected'));
                        card.classList.add('selected');
                        selectedSeriesIdInput.value = series.id;
                        updatePosterPreview('series', posterPath);
                        fetch(`/admin/episodes-by-series?seriesId=${series.id}`)
                            .then(r => r.json())
                            .then(episodes => {
                                clearAllEpisodeRows(true);
                                if (episodes && episodes.length > 0) {
                                    let maxSeason = 1;
                                    let maxEp = 0;
                                    episodes.forEach(ep => {
                                        const s = ep.seasonNumber || ep.season || 1;
                                        const e = ep.episodeNumber || ep.episode || 1;
                                        if (s > maxSeason) {
                                            maxSeason = s;
                                            maxEp = e;
                                        } else if (s === maxSeason && e > maxEp) {
                                            maxEp = e;
                                        }
                                    });
                                    addEpisodeRow(maxSeason, maxEp + 1);
                                } else {
                                    addEpisodeRow(1, 1);
                                }
                            }).catch(() => {
                                clearAllEpisodeRows(true);
                                addEpisodeRow(1, 1);
                            });
                    };

                    cardGrid.appendChild(card);

                    // Populate Accordion
                    const episodeCount = series.episodeCount || 0;

                    const groupDiv = document.createElement('div');
                    groupDiv.className = 'series-group';

                    const safeSeriesId = escapeHtml(series.id || '');
                    const safeSeriesName = escapeHtml(series.name || '');
                    const safeSeriesCat = escapeHtml(series.category || 'Genel');
                    const safeSeriesLang = escapeHtml(series.language || '-');
                    groupDiv.innerHTML = `
                        <div class="series-header" onclick="toggleAccordion(this)">
                            <div class="series-info" style="display: flex; align-items: center; gap: 15px;">
                                <input type="checkbox" class="series-checkbox" value="${safeSeriesId}">
                                <div class="series-title-wrapper">
                                    <h3>${safeSeriesName}</h3>
                                    <div class="series-meta-info">
                                        <span class="meta-item"><i class="fas fa-tags"></i> ${safeSeriesCat}</span>
                                        <span class="meta-item"><i class="fas fa-globe"></i> ${safeSeriesLang}</span>
                                        <span class="meta-item"><i class="fas fa-video"></i> ${episodeCount} Bölüm</span>
                                        ${series.finalStatus === 1 ? '<span class="meta-item" style="color:#ffc107; font-weight:bold;"><i class="fas fa-check-circle"></i> FİNAL</span>' : ''}
                                        ${series.finalStatus === 2 ? '<span class="meta-item" style="color:var(--primary-color); font-weight:bold;"><i class="fas fa-play-circle"></i> SEZON FİNALİ</span>' : ''}
                                    </div>
                                </div>
                            </div>
                            <div class="series-actions" onclick="event.stopPropagation()">
                                <button type="button" class="btn btn-sm btn-bulk-season" title="Toplu Sezon/Bölüm Ekle">
                                    <i class="fas fa-plus"></i> BÖLÜM EKLE
                                </button>
                                <button type="button" class="btn btn-sm toggle-btn ${series.hidden ? 'btn-success' : 'btn-secondary'}">
                                    <i class="fas ${series.hidden ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${series.hidden ? 'GÖSTER' : 'GİZLE'}</span>
                                </button>
                                <button type="button" class="btn btn-sm btn-edit"><i class="fas fa-edit"></i> DÜZENLE</button>
                                <button type="button" class="btn btn-sm btn-danger"><i class="fas fa-trash"></i> SİL</button>
                            </div>
                        </div>
                        <div class="episodes-list">
                            <div style="padding:15px; color:#666;"><i class="fas fa-spinner fa-spin"></i> Tıklayarak bölümleri yükleyin...</div>
                        </div>
                    `;
                    groupDiv.querySelector('.series-checkbox')?.addEventListener('click', (e) => {
                        e.stopPropagation();
                        toggleSeriesSelection(series.id, e.target.checked);
                    });
                    groupDiv.querySelector('.btn-bulk-season')?.addEventListener('click', (e) => openBulkForSeries(series.id, series.name || '', e));
                    const sToggleBtn = groupDiv.querySelector('.toggle-btn');
                    sToggleBtn?.addEventListener('click', () => toggleSeriesHidden(series.id, series.hidden, sToggleBtn));
                    groupDiv.querySelector('.btn-edit')?.addEventListener('click', (e) => editSeriesMetadata(series, e));
                    groupDiv.querySelector('.btn-danger')?.addEventListener('click', () => deleteSeriesByName(series.name || ''));
                    container.appendChild(groupDiv);
                });
                if (window.applyArchiveFilters) window.applyArchiveFilters();
            })
            .catch(err => {
                console.error("Dizi listesi hatası:", err);
                // More detailed error for debugging
                document.getElementById('seriesAccordion').innerHTML = `<div class="loading-state" style="color:var(--danger);">Veriler alınırken bir hata oluştu: ${err.message}</div>`;
            });

        // Add search filter logic
        const searchInput = document.getElementById('seriesSearchFilter');
        if (searchInput) {
            searchInput.oninput = function () {
                const query = this.value.toLowerCase().trim();
                const cards = document.querySelectorAll('#seriesCardGrid .series-card');
                cards.forEach(card => {
                    const name = card.dataset.name || '';
                    if (name.includes(query)) card.style.display = 'block';
                    else card.style.display = 'none';
                });

                const groups = document.querySelectorAll('#seriesAccordion .series-group');
                groups.forEach(group => {
                    const title = group.querySelector('.series-title-wrapper h3');
                    if (title) {
                        const name = title.innerText.toLowerCase();
                        if (name.includes(query)) group.style.display = 'block';
                        else group.style.display = 'none';
                    }
                });
            };
        }
    }



    // -------------------------------------------------------------
    // EPISODE BUILDER & DYNAMIC ROWS
    // -------------------------------------------------------------
    // -------------------------------------------------------------
    // CHUNKED UPLOAD HELPER (Cloudflare 100MB Bypass)
    // -------------------------------------------------------------
    window.uploadFileInChunks = function (file, progressCallback) {
        return new Promise((resolve, reject) => {
            const CHUNK_SIZE = 15 * 1024 * 1024;
            const totalChunks = Math.ceil(file.size / CHUNK_SIZE);
            const uploadId = 'up_' + Date.now() + '_' + Math.random().toString(36).substring(2, 9);
            let currentChunk = 0;

            function uploadNext() {
                if (currentChunk >= totalChunks) return;

                const start = currentChunk * CHUNK_SIZE;
                const end = Math.min(file.size, start + CHUNK_SIZE);
                const chunkBlob = file.slice(start, end);

                const cData = new FormData();
                cData.append('uploadId', uploadId);
                cData.append('chunkIndex', currentChunk);
                cData.append('totalChunks', totalChunks);
                cData.append('fileName', file.name);
                cData.append('chunk', chunkBlob, file.name);

                const cXhr = new XMLHttpRequest();
                cXhr.upload.addEventListener('progress', function (e) {
                    if (e.lengthComputable && progressCallback) {
                        const loaded = start + e.loaded;
                        const pct = Math.min(99, Math.round((loaded / file.size) * 100));
                        progressCallback(pct, pct + '% (' + (currentChunk + 1) + '/' + totalChunks + ' Parça)');
                    }
                });

                cXhr.addEventListener('load', function () {
                    if (cXhr.status >= 200 && cXhr.status < 300) {
                        try {
                            const res = JSON.parse(cXhr.responseText);
                            if (!res.success) {
                                reject(new Error(res.error || 'Parça yüklenirken hata oluştu.'));
                                return;
                            }
                            if (res.completed) {
                                if (progressCallback) progressCallback(100, 'Parçalar birleştiriliyor...');
                                resolve(res.fileKey);
                                return;
                            }
                            currentChunk++;
                            uploadNext();
                        } catch (err) {
                            reject(new Error('Sunucu yanıtı okunamadı: ' + cXhr.responseText));
                        }
                    } else {
                        reject(new Error('Parça yükleme başarısız (' + cXhr.status + '): ' + cXhr.responseText));
                    }
                });

                cXhr.addEventListener('error', function () {
                    reject(new Error('Ağ bağlantısı hatası oluştu.'));
                });

                cXhr.open('POST', '/admin/upload/chunk');
                cXhr.send(cData);
            }

            uploadNext();
        });
    };

    window.uploadEpisodeSinglePromise = function (url, formData, bar, percentText) {
        const fileObj = formData.get('file');
        const needsChunking = fileObj && (fileObj instanceof File) && fileObj.size > 15 * 1024 * 1024;

        const sendEpisodeData = () => {
            return new Promise((resolve, reject) => {
                const xhr = new XMLHttpRequest();
                xhr.upload.addEventListener("progress", function (e) {
                    if (e.lengthComputable && bar && percentText) {
                        const percent = Math.round((e.loaded / e.total) * 100);
                        bar.style.width = percent + "%";
                        percentText.innerText = percent + "%";
                        if (percent > 99) {
                            percentText.innerText = "İşleniyor...";
                        }
                    }
                });
                xhr.addEventListener("load", function () {
                    if (xhr.status >= 200 && xhr.status < 300) {
                        resolve(xhr.responseText);
                    } else {
                        let errMsg = `Sunucu Hatası (${xhr.status}): ` + xhr.responseText;
                        try {
                            const parsed = JSON.parse(xhr.responseText);
                            if (parsed.error) errMsg = parsed.error;
                        } catch (e) { }
                        reject(new Error(errMsg));
                    }
                });
                xhr.addEventListener("error", function () {
                    reject(new Error("Ağ bağlantısı hatası oluştu."));
                });
                xhr.open("POST", url);
                xhr.send(formData);
            });
        };

        if (needsChunking) {
            if (percentText) percentText.innerText = "Parçalı yükleme başlatılıyor...";
            return window.uploadFileInChunks(fileObj, (pct, status) => {
                if (bar) bar.style.width = pct + "%";
                if (percentText) percentText.innerText = status;
            }).then(fileKey => {
                formData.delete('file');
                formData.append('fileKey', fileKey);
                if (percentText) percentText.innerText = "Kaydediliyor...";
                return sendEpisodeData();
            });
        } else {
            return sendEpisodeData();
        }
    };

    // -------------------------------------------------------------
    // SOURCE & FRAME URL / NAME AUTO-DETECTION HELPERS
    // -------------------------------------------------------------
    function extractUrlFromIframeOrLink(rawStr) {
        if (!rawStr) return '';
        let val = rawStr.trim();
        if (val.toLowerCase().includes('<iframe') && val.toLowerCase().includes('src=')) {
            const match = val.match(/src=["']([^"']+)["']/i);
            if (match && match[1]) {
                val = match[1].trim();
            }
        }
        if (val.startsWith('//')) {
            val = 'https:' + val;
        }
        return val;
    }
    window.extractUrlFromIframeOrLink = extractUrlFromIframeOrLink;

    function getSourceNameFromUrl(urlStr) {
        if (!urlStr) return '';
        let url = extractUrlFromIframeOrLink(urlStr);
        if (!url.startsWith('http://') && !url.startsWith('https://') && !url.startsWith('//')) {
            url = 'https://' + url;
        }
        try {
            const parsedUrl = new URL(url);
            const hostname = parsedUrl.hostname.toLowerCase();
            if (hostname.includes('vidmoly')) return 'VID';
            if (hostname.includes('ok.ru') || hostname.includes('odnoklassniki')) return 'OKRU';
            if (hostname.includes('vk.com') || hostname.includes('vkvideo.ru') || hostname.includes('vk.ru')) return 'VK';
            if (hostname.includes('abyssplayer') || hostname.includes('short.icu')) return 'ABS';
            if (hostname.includes('videa.hu') || hostname.includes('videa')) return 'VIDEA';
            if (hostname.includes('filemoon')) return 'FM';
            if (hostname.includes('youtube.com') || hostname.includes('youtu.be')) return 'YOUTUBE';
            if (hostname.includes('dood') || hostname.includes('ds2play')) return 'DOOD';
            if (hostname.includes('supervideo')) return 'SUPER';
            if (hostname.includes('streamtape')) return 'STREAMTAPE';
            if (hostname.includes('upstream')) return 'UPSTREAM';
            if (hostname.includes('uqload')) return 'UQLOAD';
            if (hostname.includes('mixdrop')) return 'MIXDROP';
            if (hostname.includes('mp4upload')) return 'MP4UPLOAD';
            if (hostname.includes('fembed')) return 'FEMBED';
            if (hostname.includes('sendvid')) return 'SENDVID';
            if (hostname.includes('streamwish')) return 'WISH';
            if (hostname.includes('lulustream')) return 'LULU';

            let cleanHost = hostname.replace(/^www\./, '');
            let parts = cleanHost.split('.');
            if (parts.length > 1) {
                let domainIndex = parts.length - 2;
                if (parts.length >= 3) {
                    const secondToLast = parts[parts.length - 2];
                    if (['co', 'com', 'net', 'org', 'gov', 'edu', 'web', 'com-tr'].includes(secondToLast)) {
                        domainIndex = parts.length - 3;
                    }
                }
                if (domainIndex >= 0) {
                    return parts[domainIndex].toUpperCase();
                }
                return parts[0].toUpperCase();
            }
            return hostname.toUpperCase();
        } catch (err) {
            return '';
        }
    }
    window.getSourceNameFromUrl = getSourceNameFromUrl;

    function autoFillSourceName(urlInp, nameInp) {
        const urlVal = urlInp.value.trim();
        if (!urlVal) return;
        const detectedName = getSourceNameFromUrl(urlVal);
        if (detectedName) {
            const currentName = nameInp.value.trim();
            const previousAutoValue = nameInp.dataset.autoValue || '';
            const isGenericDefault = !currentName ||
                currentName === previousAutoValue ||
                currentName.toLowerCase() === 'ana frame' ||
                currentName.toLowerCase() === 'ana kaynak' ||
                /^frame\s*\d*$/i.test(currentName) ||
                /^kaynak\s*\d*$/i.test(currentName);

            if (isGenericDefault) {
                nameInp.value = detectedName;
                nameInp.dataset.autoValue = detectedName;
            }
        }
    }
    window.autoFillSourceName = autoFillSourceName;

    // -------------------------------------------------------------
    // EPISODE FRAME MANAGEMENT (MULTIPLE FRAMES PER EPISODE)
    // -------------------------------------------------------------
    window.addFrameToEpisodeRow = function (rowId, presetName, presetUrl) {
        const list = document.getElementById(`framesList_${rowId}`);
        if (!list) return;

        const frameId = 'fr_' + Math.random().toString(36).substr(2, 9);
        const count = list.querySelectorAll('.ep-frame-item').length + 1;
        const defaultName = presetName || '';

        const itemDiv = document.createElement('div');
        itemDiv.className = 'ep-frame-item';
        itemDiv.id = `frameItem_${frameId}`;

        itemDiv.innerHTML = `
            <div class="frame-inputs-grid">
                <div class="form-group" style="margin-bottom: 0;">
                    <label style="font-size: 0.75rem; color: #888; margin-bottom: 4px; display: flex; align-items: center; gap: 4px;"><i class="fas fa-tag"></i> Kaynak Adı</label>
                    <input type="text" class="ep-frame-name" placeholder="Örn: VidMoly, Doodle, VK" value="${defaultName}">
                </div>
                <div class="form-group" style="margin-bottom: 0;">
                    <label style="font-size: 0.75rem; color: #888; margin-bottom: 4px; display: flex; align-items: center; gap: 4px;"><i class="fas fa-link"></i> Frame Kodu veya Iframe Linki</label>
                    <input type="text" class="ep-frame-url" placeholder="https://... veya <iframe src='...'></iframe>" value="${presetUrl || ''}">
                </div>
                <button type="button" class="btn-remove-frame" title="Bu Frame'i Sil" onclick="removeFrameFromEpisodeRow('${frameId}')">
                    <i class="fas fa-trash-alt"></i>
                </button>
            </div>
        `;

        const urlInput = itemDiv.querySelector('.ep-frame-url');
        const nameInput = itemDiv.querySelector('.ep-frame-name');

        function handleFrameInput(inputEl) {
            let val = inputEl.value.trim();
            if (val.toLowerCase().includes('<iframe') && val.toLowerCase().includes('src=')) {
                inputEl.value = extractUrlFromIframeOrLink(val);
            }
            autoFillSourceName(inputEl, nameInput);
        }

        urlInput.addEventListener('paste', function (e) {
            const pastedText = (e.clipboardData || window.clipboardData)?.getData('text') || '';
            if (pastedText.toLowerCase().includes('<iframe') && pastedText.toLowerCase().includes('src=')) {
                e.preventDefault();
                const extractedUrl = extractUrlFromIframeOrLink(pastedText);
                this.value = extractedUrl;
                autoFillSourceName(this, nameInput);
            } else {
                setTimeout(() => {
                    handleFrameInput(this);
                }, 30);
            }
        });

        urlInput.addEventListener('input', function () {
            handleFrameInput(this);
        });

        if (presetUrl) {
            handleFrameInput(urlInput);
        }

        list.appendChild(itemDiv);
    };

    window.removeFrameFromEpisodeRow = function (frameId) {
        const item = document.getElementById(`frameItem_${frameId}`);
        if (item) {
            item.remove();
        }
    };

    window.addEpisodeRow = function (presetSeason, presetEpisode, defaultSourceType) {
        const container = document.getElementById('episodeRowsContainer');
        if (!container) return;

        let season = presetSeason;
        let episode = presetEpisode;

        if (season === undefined || episode === undefined) {
            const cards = container.querySelectorAll('.episode-card-item');
            if (cards.length > 0) {
                const lastCard = cards[cards.length - 1];
                const lastS = parseInt(lastCard.querySelector('.ep-input-season').value) || 1;
                const lastE = parseInt(lastCard.querySelector('.ep-input-episode').value) || 1;
                season = lastS;
                episode = lastE + 1;
            } else {
                season = 1;
                episode = 1;
            }
        }

        const isFrameDefault = (defaultSourceType === 'frame');
        const rowId = 'ep_' + Math.random().toString(36).substr(2, 9);
        const cardDiv = document.createElement('div');
        cardDiv.className = 'episode-card-item';
        cardDiv.id = `epCard_${rowId}`;

        cardDiv.innerHTML = `
            <div class="ep-card-topbar">
                <div class="ep-card-title">
                    <span class="ep-badge-pill">Bölüm #<span class="card-seq-num">1</span></span>
                    <strong class="card-tag-preview" id="epTag_${rowId}">Sezon ${season}, Bölüm ${episode}</strong>
                </div>
                <div class="ep-card-actions">
                    <button type="button" class="btn-card-action btn-duplicate" title="Sonraki Bölüm Olarak Çoğalt" onclick="duplicateEpisodeRow('${rowId}')">
                        <i class="fas fa-clone"></i>
                    </button>
                    <button type="button" class="btn-card-action btn-delete" title="Bu Bölümü Sil" onclick="removeEpisodeRow('${rowId}')">
                        <i class="fas fa-trash-alt"></i>
                    </button>
                </div>
            </div>

            <div class="ep-card-content">
                <div class="ep-meta-row">
                    <div class="form-group ep-num-group">
                        <label><i class="fas fa-layer-group"></i> Sezon No</label>
                        <input type="number" class="ep-input-season" min="1" value="${season}" oninput="updateEpisodeCardTag('${rowId}')" required>
                    </div>
                    <div class="form-group ep-num-group">
                        <label><i class="fas fa-video"></i> Bölüm No</label>
                        <input type="number" class="ep-input-episode" min="1" value="${episode}" oninput="updateEpisodeCardTag('${rowId}')" required>
                    </div>
                    <div class="form-group ep-adult-group">
                        <label class="switch">
                            <input type="checkbox" class="ep-input-adult">
                            <span class="slider round"></span>
                        </label>
                        <span class="switch-text" onclick="const cb = this.previousElementSibling.querySelector('input'); cb.checked = !cb.checked;">
                            <i class="fas fa-exclamation-triangle" style="color: #f44336; margin-right: 3px;"></i> +18 İçerik
                        </span>
                    </div>
                </div>

                <div class="ep-source-selection-block">
                    <div class="ep-source-switch">
                        <button type="button" class="ep-switch-btn ${!isFrameDefault ? 'active' : ''}" data-type="video" onclick="setRowSourceType('${rowId}', 'video')">
                            <i class="fas fa-file-video"></i> Ana Kaynak (Video Dosyası)
                        </button>
                        <button type="button" class="ep-switch-btn ${isFrameDefault ? 'active' : ''}" data-type="frame" onclick="setRowSourceType('${rowId}', 'frame')">
                            <i class="fas fa-code"></i> Frame / Dış Kaynak (Iframe)
                        </button>
                    </div>

                    <!-- Panel: Ana Kaynak (Video) -->
                    <div class="source-panel-video" id="videoPanel_${rowId}" style="display: ${!isFrameDefault ? 'block' : 'none'};">
                        <div class="premium-file-input compact ep-file-container">
                            <input type="file" class="ep-video-file-input" accept="video/*" onchange="handleEpisodeRowFile(this, '${rowId}')">
                            <label class="file-label">
                                <i class="fas fa-cloud-upload-alt"></i>
                                <span class="file-text">Bölüm Videosunu Seç veya Sürükle (.mp4)</span>
                                <span class="file-name">Dosya seçilmedi</span>
                            </label>
                        </div>
                    </div>

                    <!-- Panel: Frame (Iframe / Dış Kaynak) -->
                    <div class="source-panel-frame" id="framePanel_${rowId}" style="display: ${isFrameDefault ? 'block' : 'none'};">
                        <div class="ep-frames-header">
                            <span class="ep-frames-title"><i class="fas fa-code"></i> Frame / Iframe Kaynakları</span>
                            <button type="button" class="btn btn-xs btn-outline-custom" onclick="addFrameToEpisodeRow('${rowId}')">
                                <i class="fas fa-plus"></i> Frame Ekle
                            </button>
                        </div>
                        <div class="ep-frames-list" id="framesList_${rowId}">
                            <!-- Dynamic multiple frame items -->
                        </div>
                    </div>
                </div>
            </div>
        `;

        container.appendChild(cardDiv);
        // By default add 1 frame row
        addFrameToEpisodeRow(rowId);
        updateEpisodeRowsMeta();
    };

    window.removeEpisodeRow = function (rowId) {
        const card = document.getElementById(`epCard_${rowId}`);
        if (!card) return;
        card.style.opacity = '0';
        card.style.transform = 'translateY(-8px)';
        card.style.transition = 'all 0.2s ease';
        setTimeout(() => {
            card.remove();
            updateEpisodeRowsMeta();
        }, 200);
    };

    window.clearAllEpisodeRows = function (silent) {
        if (!silent) {
            if (!confirm("Eklenen tüm bölüm satırlarını silmek istediğinize emin misiniz?")) return;
        }
        const container = document.getElementById('episodeRowsContainer');
        if (container) container.innerHTML = '';
        updateEpisodeRowsMeta();
    };

    window.duplicateEpisodeRow = function (rowId) {
        const card = document.getElementById(`epCard_${rowId}`);
        if (!card) return;
        const s = parseInt(card.querySelector('.ep-input-season').value) || 1;
        const e = parseInt(card.querySelector('.ep-input-episode').value) || 1;
        const isFrameActive = card.querySelector('.ep-switch-btn[data-type="frame"]').classList.contains('active');
        
        addEpisodeRow(s, e + 1, isFrameActive ? 'frame' : 'video');
    };

    window.updateEpisodeCardTag = function (rowId) {
        const card = document.getElementById(`epCard_${rowId}`);
        if (!card) return;
        const s = card.querySelector('.ep-input-season').value || 1;
        const e = card.querySelector('.ep-input-episode').value || 1;
        const tag = document.getElementById(`epTag_${rowId}`);
        if (tag) tag.innerText = `Sezon ${s}, Bölüm ${e}`;
    };

    window.setRowSourceType = function (rowId, type) {
        const card = document.getElementById(`epCard_${rowId}`);
        if (!card) return;

        const btns = card.querySelectorAll('.ep-switch-btn');
        btns.forEach(b => {
            if (b.dataset.type === type) b.classList.add('active');
            else b.classList.remove('active');
        });

        const vPanel = document.getElementById(`videoPanel_${rowId}`);
        const fPanel = document.getElementById(`framePanel_${rowId}`);

        if (type === 'video') {
            if (vPanel) vPanel.style.display = 'block';
            if (fPanel) fPanel.style.display = 'none';
        } else {
            if (vPanel) vPanel.style.display = 'none';
            if (fPanel) fPanel.style.display = 'block';
        }
    };

    window.handleEpisodeRowFile = function (input, rowId) {
        const card = document.getElementById(`epCard_${rowId}`);
        if (!card) return;
        const fileNameSpan = card.querySelector('.file-name');
        if (input.files && input.files[0]) {
            if (fileNameSpan) fileNameSpan.innerText = input.files[0].name;
        } else {
            if (fileNameSpan) fileNameSpan.innerText = "Dosya seçilmedi";
        }
    };

    // -------------------------------------------------------------
    // ÇOKLU BÖLÜM SATIRI EKLE MODAL MANAGEMENT
    // -------------------------------------------------------------
    let multiDefaultSourceType = 'video';

    window.openMultiEpisodeModal = function () {
        const container = document.getElementById('episodeRowsContainer');
        let nextSeason = 1;
        let nextEpisode = 1;

        const cards = container ? container.querySelectorAll('.episode-card-item') : [];
        if (cards.length > 0) {
            const lastCard = cards[cards.length - 1];
            nextSeason = parseInt(lastCard.querySelector('.ep-input-season').value) || 1;
            nextEpisode = (parseInt(lastCard.querySelector('.ep-input-episode').value) || 1) + 1;
        } else {
            const existingId = document.getElementById('selectedSeriesId')?.value;
            if (existingId) {
                // If series is selected, attempt to use its existing count
                nextSeason = 1;
                nextEpisode = 1;
            }
        }

        const seasonInput = document.getElementById('multiModalSeason');
        const epInput = document.getElementById('multiModalStartEp');
        const countInput = document.getElementById('multiModalCount');

        if (seasonInput) seasonInput.value = nextSeason;
        if (epInput) epInput.value = nextEpisode;
        if (countInput) countInput.value = 12;

        setMultiDefaultSourceType(multiDefaultSourceType);

        const modal = document.getElementById('multiEpisodeModal');
        if (modal) modal.classList.add('active');
    };

    window.closeMultiEpisodeModal = function () {
        const modal = document.getElementById('multiEpisodeModal');
        if (modal) modal.classList.remove('active');
    };

    window.setMultiDefaultSourceType = function (type) {
        multiDefaultSourceType = type;
        const btnVideo = document.getElementById('multiDefaultTypeVideo');
        const btnFrame = document.getElementById('multiDefaultTypeFrame');
        if (type === 'video') {
            if (btnVideo) btnVideo.classList.add('active');
            if (btnFrame) btnFrame.classList.remove('active');
        } else {
            if (btnVideo) btnVideo.classList.remove('active');
            if (btnFrame) btnFrame.classList.add('active');
        }
    };

    window.confirmAddMultipleRows = function () {
        const season = parseInt(document.getElementById('multiModalSeason').value) || 1;
        const startEp = parseInt(document.getElementById('multiModalStartEp').value) || 1;
        const count = parseInt(document.getElementById('multiModalCount').value) || 1;

        if (count < 1 || count > 100) {
            alert("Lütfen 1 ile 100 arasında bir bölüm sayısı giriniz.");
            return;
        }

        for (let i = 0; i < count; i++) {
            addEpisodeRow(season, startEp + i, multiDefaultSourceType);
        }

        closeMultiEpisodeModal();
    };

    window.promptAddMultipleRows = window.openMultiEpisodeModal;

    window.updateEpisodeRowsMeta = function () {
        const container = document.getElementById('episodeRowsContainer');
        const placeholder = document.getElementById('episodeEmptyPlaceholder');
        const badge = document.getElementById('episodeCountBadge');
        const clearBtn = document.getElementById('btnClearEpisodeRowsBtn');

        const cards = container ? container.querySelectorAll('.episode-card-item') : [];
        const count = cards.length;

        if (badge) badge.innerText = count;
        if (placeholder) placeholder.style.display = count === 0 ? 'block' : 'none';
        if (clearBtn) clearBtn.style.display = count > 0 ? 'inline-flex' : 'none';

        cards.forEach((card, idx) => {
            const seqSpan = card.querySelector('.card-seq-num');
            if (seqSpan) seqSpan.innerText = (idx + 1).toString();
        });
    };

    window.openBulkForSeries = function (seriesId, seriesName, event) {
        if (event) event.stopPropagation();
        resetSeriesForm();

        const modeExistingRadio = document.getElementById('modeExisting');
        if (modeExistingRadio) {
            modeExistingRadio.checked = true;
            toggleSeriesMode();
        }

        const selectedSeriesIdInput = document.getElementById('selectedSeriesId');
        if (selectedSeriesIdInput) {
            selectedSeriesIdInput.value = seriesId;
        }

        document.querySelectorAll('.series-card').forEach(c => {
            if (c.dataset.id === seriesId) c.classList.add('selected');
            else c.classList.remove('selected');
        });

        updatePosterPreview('series', `/media/image/${seriesId}?t=${Date.now()}`);

        fetch(`/admin/episodes-by-series?seriesId=${seriesId}`)
            .then(r => r.json())
            .then(episodes => {
                clearAllEpisodeRows(true);
                if (episodes && episodes.length > 0) {
                    let maxSeason = 1;
                    let maxEp = 1;
                    episodes.forEach(ep => {
                        const s = ep.seasonNumber || ep.season || 1;
                        const e = ep.episodeNumber || ep.episode || 1;
                        if (s > maxSeason) {
                            maxSeason = s;
                            maxEp = e;
                        } else if (s === maxSeason && e > maxEp) {
                            maxEp = e;
                        }
                    });
                    addEpisodeRow(maxSeason, maxEp + 1);
                } else {
                    addEpisodeRow(1, 1);
                }
            }).catch(() => {
                clearAllEpisodeRows(true);
                addEpisodeRow(1, 1);
            });

        const seriesLink = document.querySelector('.nav-link[data-section="series-section"]');
        if (seriesLink) seriesLink.click();
        const section = document.getElementById('episodeBuilderSection');
        if (section) section.scrollIntoView({ behavior: 'smooth' });
    };

    window.toggleEpisodeMethod = function () {};
    window.toggleCustomSeasons = function () {};
    window.updateBulkPreview = function () {};
    window.getBulkSeasonConfigs = function () { return []; };

    window.toggleSeriesMode = function () {
        const mode = document.querySelector('input[name="seriesMode"]:checked').value;
        const existingWrapper = document.getElementById('existingSeriesSelectWrapper');
        const newFields = document.getElementById('newSeriesFields');

        if (mode === 'existing') {
            existingWrapper.style.display = 'block';
            newFields.style.display = 'none';
            fetchSeries();
        } else {
            existingWrapper.style.display = 'none';
            newFields.style.display = 'grid';
            updatePosterPreview('series', null);
        }

        const epMethod = document.querySelector('input[name="episodeMethod"]:checked') ? document.querySelector('input[name="episodeMethod"]:checked').value : 'single';
        if (epMethod === 'bulk') {
            updateBulkSummary();
        } else {
            seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> ' + (mode === 'new' ? 'KAYDET' : 'BÖLÜMÜ KAYDET');
        }
    };

    window.toggleUpcomingCategory = function () {};

    function parseEpisodesFromXML(xmlString, seriesName, cat, summ, lang, year) {
        if (!xmlString) return [];
        try {
            const parser = new DOMParser();
            const xmlDoc = parser.parseFromString(xmlString, "text/xml");
            const seasons = Array.from(xmlDoc.getElementsByTagName("Season"));
            let allEpisodes = [];

            seasons.forEach(season => {
                const seasonNum = season.getAttribute("number");
                const eps = Array.from(season.getElementsByTagName("Episode"));
                eps.forEach(ep => {
                    allEpisodes.push({
                        id: ep.textContent,
                        season: seasonNum,
                        episode: ep.getAttribute("number"),
                        name: seriesName,
                        category: cat,
                        content: summ,
                        language: lang,
                        year: year
                    });
                });
            });

            return allEpisodes.sort((a, b) => {
                if (parseInt(a.season) === parseInt(b.season)) return parseInt(a.episode) - parseInt(b.episode);
                return parseInt(a.season) - parseInt(b.season);
            });
        } catch (e) {
            console.error("XML Parse Hatası:", e);
            return [];
        }
    }

    window.toggleAccordion = function (element) {
        const panel = element.nextElementSibling;
        const isActive = panel.classList.contains('active');
        const seriesId = element.querySelector('.series-checkbox').value;

        // Close others
        document.querySelectorAll('.episodes-list').forEach(p => {
            if (p !== panel && p.classList.contains('active')) {
                p.classList.remove('active');
                p.style.maxHeight = null;
            }
        });

        if (!isActive) {
            panel.classList.add('active');
            panel.innerHTML = '<div style="padding:15px; color:#666;"><i class="fas fa-spinner fa-spin"></i> Bölümler yükleniyor...</div>';
            panel.style.maxHeight = "auto";
            const seriesTitle = element.querySelector('.series-title-wrapper h3')?.innerText?.trim() || '';
            const seriesObj = (window.currentSeries || []).find(s => s.id === seriesId);
            const seriesFinalStatus = seriesObj ? (seriesObj.finalStatus || 0) : 0;

            fetch(`/admin/episodes-by-series?seriesId=${seriesId}`)
                .then(r => r.json())
                .then(episodes => {
                    if (episodes.length === 0) {
                        panel.innerHTML = '<div style="padding:15px; color:#666;">Bölüm bulunamadı.</div>';
                    } else {
                        panel.innerHTML = '';
                        episodes.forEach(ep => {
                            const itemDiv = document.createElement('div');
                            itemDiv.className = 'episode-item';
                            itemDiv.innerHTML = `
                                <div class="episode-title">
                                    <strong>Sezon ${escapeHtml(ep.seasonNumber || ep.season || '-')} - Bölüm ${escapeHtml(ep.episodeNumber || ep.episode || '-')}</strong>
                                </div>
                                <div class="episode-actions">
                                    <button type="button" class="btn btn-sm toggle-btn ${ep.hidden ? 'btn-success' : 'btn-secondary'}">
                                        <i class="fas ${ep.hidden ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${ep.hidden ? 'GÖSTER' : 'GİZLE'}</span>
                                    </button>
                                    <button type="button" class="btn btn-sm btn-edit ep-edit-btn"><i class="fas fa-edit"></i> DÜZENLE</button>
                                    <button type="button" class="btn btn-sm btn-edit ep-copy-btn" style="background:#6c757d;"><i class="fas fa-copy"></i> KOPYALA</button>
                                    <button type="button" class="btn btn-sm btn-danger"><i class="fas fa-trash"></i> SİL</button>
                                </div>
                            `;
                            const epToggleBtn = itemDiv.querySelector('.toggle-btn');
                            epToggleBtn?.addEventListener('click', () => window.toggleEpisodeHidden(ep.id, ep.hidden, seriesId, epToggleBtn));
                            itemDiv.querySelector('.ep-edit-btn')?.addEventListener('click', (e) => editEpisode(ep, e, seriesId, seriesTitle, seriesFinalStatus));
                            itemDiv.querySelector('.ep-copy-btn')?.addEventListener('click', () => preloadEpisodeForm(ep));
                            itemDiv.querySelector('.btn-danger')?.addEventListener('click', () => deleteEpisode(ep.id));
                            panel.appendChild(itemDiv);
                        });
                    }
                    panel.style.maxHeight = panel.scrollHeight + "px";
                })
                .catch(err => {
                    panel.innerHTML = '<div style="padding:15px; color:red;">Bölümler yüklenirken hata oluştu.</div>';
                });
        } else {
            panel.classList.remove('active');
            panel.style.maxHeight = null;
        }
    };

    window.editSeriesMetadata = function (series, event) {
        lastFetchedPosterUrl = ""; // Reset stale URL
        if (event && (event.shiftKey || event.ctrlKey || event.metaKey)) {
            const url = new URL(window.location.href);
            url.searchParams.set('editSeries', series.id);
            window.open(url.toString(), '_blank');
            return;
        }
        resetSeriesForm();
        seriesIdInput.value = series.id || '';
        document.getElementById('seriesName').value = series.name || '';
        document.getElementById('seriesCategory').value = series.category || '';
        document.getElementById('seriesSummary').value = series.summary || series.content || series._content || '';

        // Country population
        document.getElementById('seriesCountry').value = series.country || 'kr';

        // Series Type population
        document.getElementById('seriesType').value = series.seriesType || 'Dizi';

        // Final Status population
        document.getElementById('seriesStatus').value = series.finalStatus || 0;

        // Language matching
        const languageSelect = document.getElementById('seriesLanguage');
        const incomingLang = series.language ? series.language.trim() : "";

        let found = false;
        for (let i = 0; i < languageSelect.options.length; i++) {
            if (languageSelect.options[i].value === incomingLang) {
                languageSelect.selectedIndex = i;
                found = true;
                break;
            }
        }
        if (!found) languageSelect.value = "Korece";

        updatePosterPreview('series', `/media/image/${series.id}?t=${Date.now()}`);

        // Form Layout for Series Edit
        document.getElementById('seriesModeGroup').style.display = 'none';
        if (document.getElementById('episodeMethodGroup')) document.getElementById('episodeMethodGroup').style.display = 'none';
        document.getElementById('newSeriesFields').style.display = 'grid';
        if (document.getElementById('episodeFields')) document.getElementById('episodeFields').style.display = 'none';
        if (document.getElementById('episodeBuilderSection')) document.getElementById('episodeBuilderSection').style.display = 'none';
        if (document.getElementById('episodeSingleEditFields')) document.getElementById('episodeSingleEditFields').style.display = 'none';
        if (document.getElementById('bulkEpisodeFields')) document.getElementById('bulkEpisodeFields').style.display = 'none';
        document.getElementById('seriesPosterGroup').style.display = 'block';

        const statusBanner = document.getElementById('seriesFormStatus');
        if (statusBanner) {
            statusBanner.style.display = 'flex';
            const badgeEl = document.getElementById('seriesFormModeBadge');
            if (badgeEl) badgeEl.innerText = "DİZİ BİLGİSİ DÜZENLEME";
            const modeTextEl = document.getElementById('seriesFormModeText');
            if (modeTextEl) modeTextEl.innerHTML = `<strong>${escapeHtml(series.name || "Dizi")}</strong>`;
        }

        setupSeriesEditMode("DİZİ BİLGİSİNİ GÜNCELLE");

        const seriesLink = document.querySelector('.nav-link[data-section="series-section"]');
        if (seriesLink) seriesLink.click();
        const sSection = document.getElementById('series-section');
        if (sSection) sSection.scrollIntoView({ behavior: 'smooth' });
    };

    window.editEpisode = function (ep, event, sId, sName, sFinalStatus) {
        if (event && (event.shiftKey || event.ctrlKey || event.metaKey)) {
            const url = new URL(window.location.href);
            url.searchParams.set('editEpisode', ep.id);
            // We need parent info to fully preload it in a new tab, but for now we'll fetch it on load if possible
            window.open(url.toString(), '_blank');
            return;
        }
        resetSeriesForm();
        
        const parentId = sId || ep.seriesId || "";
        let parentName = sName || ep.seriesName || ep.name || "";
        if (!parentName && parentId && window.currentSeries) {
            const foundSeries = window.currentSeries.find(s => s.id === parentId);
            if (foundSeries) parentName = foundSeries.name;
        }
        if (!parentName) parentName = "Dizi";

        const seasonVal = (ep.seasonNumber !== undefined && ep.seasonNumber !== null) ? ep.seasonNumber : (ep.season || 1);
        const episodeVal = (ep.episodeNumber !== undefined && ep.episodeNumber !== null) ? ep.episodeNumber : (ep.episode || 1);

        seriesIdInput.value = parentId;
        episodeIdInput.value = ep.id;
        document.getElementById('seasonNum').value = seasonVal;
        document.getElementById('episodeNum').value = episodeVal;

        const epStatusSelect = document.getElementById('episodeSeriesStatus');
        if (epStatusSelect) {
            const statusVal = (sFinalStatus !== undefined && sFinalStatus !== null) ? sFinalStatus : (ep.finalStatus !== undefined ? ep.finalStatus : 0);
            epStatusSelect.value = statusVal;
        }

        const epIsAdultCheckbox = document.getElementById('episodeIsAdult');
        if (epIsAdultCheckbox) epIsAdultCheckbox.checked = ep.isAdult || ep.adult || false;

        // Form Layout for Episode Edit
        document.getElementById('seriesModeGroup').style.display = 'none';
        if (document.getElementById('episodeMethodGroup')) document.getElementById('episodeMethodGroup').style.display = 'none';
        document.getElementById('newSeriesFields').style.display = 'none';
        if (document.getElementById('episodeBuilderSection')) document.getElementById('episodeBuilderSection').style.display = 'none';
        if (document.getElementById('episodeSingleEditFields')) document.getElementById('episodeSingleEditFields').style.display = 'block';
        if (document.getElementById('bulkEpisodeFields')) document.getElementById('bulkEpisodeFields').style.display = 'none';
        document.getElementById('seriesPosterGroup').style.display = 'none';

        if (parentId) {
            updatePosterPreview('series', `/media/image/${parentId}?t=${Date.now()}`);
        }

        const statusBanner = document.getElementById('seriesFormStatus');
        if (statusBanner) {
            statusBanner.style.display = 'flex';
            const badgeEl = document.getElementById('seriesFormModeBadge');
            if (badgeEl) badgeEl.innerText = "BÖLÜM DÜZENLEME MODU";
            const modeTextEl = document.getElementById('seriesFormModeText');
            if (modeTextEl) modeTextEl.innerHTML = `<strong>${escapeHtml(parentName)}</strong> &mdash; ${seasonVal}. Sezon, ${episodeVal}. Bölüm`;
        }

        setupSeriesEditMode("BÖLÜMÜ GÜNCELLE");

        // Setup Delete Main Source Button
        const btnDeleteEpisodeSource = document.getElementById('btnDeleteEpisodeSource');
        if (btnDeleteEpisodeSource) {
            btnDeleteEpisodeSource.style.display = 'block';
            btnDeleteEpisodeSource.onclick = () => {
                if (confirm(`'${parentName}' dizisinin ${seasonVal}. Sezon ${episodeVal}. Bölüm ana video kaynağını silmek istediğinize emin misiniz? (Bölüm bilgileri ve dış kaynaklar silinmez)`)) {
                    fetch('/admin/delete-episode-source?id=' + ep.id, { method: 'DELETE' })
                        .then(res => {
                            if (res.ok) {
                                alert("Ana kaynak başarıyla silindi.");
                                fetchSeries();
                                resetSeriesForm();
                            } else {
                                res.text().then(msg => alert("Hata: " + msg));
                            }
                        });
                }
            };
        }

        // Load External Sources
        document.getElementById('seriesSourcesList').innerHTML = '';
        if (ep.id) {
            fetch(`/media/video/${ep.id}/sources`)
                .then(res => res.json())
                .then(sources => {
                    sources.forEach(src => addSourceField('series', src.sourceName, src.sourceUrl));
                });
        }

        const seriesLink = document.querySelector('.nav-link[data-section="series-section"]');
        if (seriesLink) seriesLink.click();
        const sSection = document.getElementById('series-section');
        if (sSection) sSection.scrollIntoView({ behavior: 'smooth' });
    };

    window.preloadEpisodeForm = function (ep) {
        document.getElementById('seriesName').value = ep.name;
        document.getElementById('seriesCategory').value = ep.category;
        document.getElementById('seriesSummary').value = ep.content;
        document.getElementById('seriesLanguage').value = ep.language;
        document.getElementById('seasonNum').value = ep.season;
        document.getElementById('episodeNum').value = ep.episode;

        alert("Bölüm bilgileri forma kopyalandı.");

        // Switch to series section
        const seriesLink = document.querySelector('.nav-link[data-section="series-section"]');
        if (seriesLink) seriesLink.click();

        // Load External Sources
        document.getElementById('seriesSourcesList').innerHTML = '';
        if (ep.id) {
            fetch(`/media/video/${ep.id}/sources`)
                .then(res => res.json())
                .then(sources => {
                    sources.forEach(src => addSourceField('series', src.sourceName, src.sourceUrl));
                });
        }
    };

    function setupSeriesEditMode(btnText) {
        seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> ' + btnText;
        seriesSubmitBtn.classList.remove('btn-primary');
        seriesSubmitBtn.classList.add('btn-edit-mode-active');
        seriesSubmitBtn.style.backgroundColor = "";
        seriesSubmitBtn.style.color = "";
        seriesCancelBtn.style.display = "inline-flex";
        seriesFileInput.removeAttribute('required');
    }

    window.deleteEpisode = function (id) {
        if (!confirm("Bu bölümü silmek istediğinize emin misiniz?")) return;
        fetch('/admin/delete-episode?id=' + id, { method: 'DELETE' })
            .then(res => {
                if (res.ok) { fetchSeries(); }
                else alert("Hata oluştu.");
            });
    };

    window.deleteSeriesByName = function (name) {
        if (!confirm("'" + name + "' dizisine ait TÜM BÖLÜMLER silinecek. Emin misiniz?")) return;
        fetch('/admin/delete-series-by-name?name=' + encodeURIComponent(name), { method: 'DELETE' })
            .then(res => {
                if (res.ok) { fetchSeries(); }
                else alert("Silme işlemi başarısız oldu.");
            });
    };


    seriesCancelBtn.addEventListener('click', resetSeriesForm);
    function resetSeriesForm() {
        seriesForm.reset();
        if (document.getElementById('seriesCastData')) document.getElementById('seriesCastData').value = '';
        seriesIdInput.value = "";
        episodeIdInput.value = "";
        const seriesUpBanner = document.getElementById('seriesUpcomingPublishBanner');
        if (seriesUpBanner) seriesUpBanner.style.display = 'none';
        const seriesUpId = document.getElementById('seriesUpcomingPublishId');
        if (seriesUpId) seriesUpId.value = '';

        document.getElementById('seriesFormStatus').style.display = 'none';

        seriesSubmitBtn.innerHTML = '<i class="fas fa-save"></i> BÖLÜMÜ / DİZİYİ KAYDET';
        seriesSubmitBtn.classList.remove('btn-edit-mode-active');
        seriesSubmitBtn.classList.add('btn-primary');
        seriesSubmitBtn.style.backgroundColor = "";
        seriesSubmitBtn.style.color = "";
        seriesCancelBtn.style.display = "none";
        updateVideoRequirement('series');

        const btnDeleteEpisodeSource = document.getElementById('btnDeleteEpisodeSource');
        if (btnDeleteEpisodeSource) {
            btnDeleteEpisodeSource.style.display = 'none';
            btnDeleteEpisodeSource.onclick = null;
        }

        // Reset visibility to default (New mode)
        document.getElementById('seriesModeGroup').style.display = 'block';
        document.getElementById('newSeriesFields').style.display = 'grid';
        if (document.getElementById('episodeBuilderSection')) document.getElementById('episodeBuilderSection').style.display = 'block';
        if (document.getElementById('episodeSingleEditFields')) document.getElementById('episodeSingleEditFields').style.display = 'none';
        clearAllEpisodeRows(true);
        addEpisodeRow(1, 1);
        document.getElementById('seriesPosterGroup').style.display = 'block';
        document.getElementById('existingSeriesSelectWrapper').style.display = 'none';
        document.getElementById('modeNew').checked = true;

        if (seriesImageInput) seriesImageInput.value = "";
        if (seriesPosterUrlInput) seriesPosterUrlInput.value = "";
        document.getElementById('seriesCountry').value = 'kr';
        document.getElementById('seriesType').value = 'Dizi';
        const epIsAdultCheckbox = document.getElementById('episodeIsAdult');
        if (epIsAdultCheckbox) epIsAdultCheckbox.checked = false;
        lastFetchedPosterUrl = "";
        updatePosterPreview('series', null);

        // Clear card selection
        document.querySelectorAll('.series-card').forEach(c => c.classList.remove('selected'));
        const selectedSeriesIdInput = document.getElementById('selectedSeriesId');
        if (selectedSeriesIdInput) selectedSeriesIdInput.value = "";
        const searchInput = document.getElementById('seriesSearchFilter');
        if (searchInput) searchInput.value = "";

        // Clear sources
        document.getElementById('seriesSourcesList').innerHTML = '';

        resetFileInputs();
    }

    /* ===========================================================
       ORTAK FONKSİYONLAR
       =========================================================== */
    function uploadDataWithProgress(url, formData, formId, wrapperId, barId, percentId, successCallback) {
        const wrapper = document.getElementById(wrapperId);
        const bar = document.getElementById(barId);
        const percentText = document.getElementById(percentId);
        const btn = document.querySelector('#' + formId + ' button[type="submit"]');
        const originalBtnText = btn ? btn.innerText : '';

        if (btn) {
            btn.disabled = true;
            btn.innerText = "YÜKLENİYOR...";
        }
        if (wrapper) wrapper.style.display = "block";
        if (bar) bar.style.width = "0%";
        if (percentText) percentText.innerText = "0%";

        const fileObj = formData.get('file');
        const needsChunking = fileObj && (fileObj instanceof File) && fileObj.size > 15 * 1024 * 1024;

        const performFinalUpload = () => {
            const xhr = new XMLHttpRequest();
            xhr.upload.addEventListener("progress", function (e) {
                if (e.lengthComputable && bar && percentText) {
                    const percentComplete = Math.round((e.loaded / e.total) * 100);
                    bar.style.width = percentComplete + "%";
                    percentText.innerText = percentComplete + "%";
                    if (percentComplete > 99) {
                        percentText.innerText = "İşleniyor...";
                    }
                }
            });

            xhr.addEventListener("load", async function () {
                if (xhr.status === 200) {
                    alert("İşlem Başarılı!\n" + xhr.responseText);
                    if (successCallback) {
                        await successCallback(xhr.responseText);
                    }
                    const formElement = document.getElementById(formId);
                    if (formElement) formElement.reset();
                    if (wrapper) wrapper.style.display = "none";
                } else if (xhr.status === 409) {
                    let msg = "Çakışma Mümkün!";
                    try {
                        const parsed = JSON.parse(xhr.responseText);
                        msg = parsed.error || xhr.responseText;
                    } catch (e) { msg = xhr.responseText; }

                    if (confirm(msg)) {
                        formData.delete('overwrite');
                        formData.append('overwrite', 'true');
                        uploadDataWithProgress(url, formData, formId, wrapperId, barId, percentId, successCallback);
                        return;
                    } else {
                        if (wrapper) wrapper.style.display = "none";
                    }
                } else {
                    alert("Hata Oluştu: " + xhr.statusText + "\n" + xhr.responseText);
                }
                if (btn) {
                    btn.disabled = false;
                    btn.innerText = originalBtnText;
                }
            });

            xhr.addEventListener("error", function () {
                alert("Ağ Hatası!");
                if (btn) {
                    btn.disabled = false;
                    btn.innerText = originalBtnText;
                }
            });

            xhr.open("POST", url);
            xhr.send(formData);
        };

        if (needsChunking) {
            if (percentText) percentText.innerText = "Parçalı yükleme başlatılıyor...";
            window.uploadFileInChunks(fileObj, (pct, status) => {
                if (bar) bar.style.width = pct + "%";
                if (percentText) percentText.innerText = status;
            }).then(fileKey => {
                formData.delete('file');
                formData.append('fileKey', fileKey);
                if (percentText) percentText.innerText = "Kaydediliyor...";
                performFinalUpload();
            }).catch(err => {
                alert("Yükleme Hatası: " + err.message);
                if (btn) {
                    btn.disabled = false;
                    btn.innerText = originalBtnText;
                }
                if (wrapper) wrapper.style.display = "none";
            });
        } else {
            performFinalUpload();
        }
    }

    /* ===========================================================
       TVMaze AUTO-FETCH MANTIĞI
       =========================================================== */
    const tmdbModal = document.getElementById('tmdbModal');
    const tmdbResultsGrid = document.getElementById('tmdbResults');
    const closeModalBtn = document.querySelector('.close-modal');
    let currentFetchType = 'Movie';
    let lastFetchedPosterUrl = "";

    window.translateText = function (elementId) {
        const textarea = document.getElementById(elementId);
        const text = textarea.value.trim();
        const btn = textarea.parentElement.querySelector('.btn-translate') || document.querySelector(`button[onclick="translateText('${elementId}')"]`);

        if (!text) {
            alert("Lütfen önce çevrilecek bir metin girin veya TVMaze'den getirin.");
            return;
        }

        const originalBtnHtml = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Çevriliyor...';

        fetch('/admin/translate', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
            },
            body: `text=${encodeURIComponent(text)}`
        })
            .then(res => res.text())
            .then(translatedText => {
                if (translatedText.startsWith("Çeviri hatası:")) {
                    alert(translatedText);
                } else {
                    textarea.value = translatedText;
                }
            })
            .catch(err => alert("Hata: " + err))
            .finally(() => {
                btn.disabled = false;
                btn.innerHTML = originalBtnHtml;
            });
    };

    document.getElementById('fetchMovieBtn').addEventListener('click', () => {
        const query = document.getElementById('movieName').value.trim();
        if (!query) return alert("Lütfen aramak için bir film adı girin!");
        currentFetchType = 'Movie';
        const source = document.querySelector('input[name="movieSource"]:checked').value;
        searchMetadata(query, 'movie', source);
    });

    document.getElementById('fetchSeriesBtn').addEventListener('click', () => {
        const query = document.getElementById('seriesName').value.trim();
        if (!query) return alert("Lütfen aramak için bir dizi adı girin!");
        currentFetchType = 'Series';
        const source = document.querySelector('input[name="seriesSource"]:checked').value;
        searchMetadata(query, 'series', source);
    });

    const fetchCalendarMetadataBtn = document.getElementById('fetchCalendarMetadataBtn');
    if (fetchCalendarMetadataBtn) {
        fetchCalendarMetadataBtn.addEventListener('click', () => {
            const query = document.getElementById('calendarTitle').value.trim();
            if (!query) return alert("Lütfen aramak için bir dizi/program adı girin!");
            currentFetchType = 'Calendar';
            const source = document.querySelector('input[name="calendarSource"]:checked') ? document.querySelector('input[name="calendarSource"]:checked').value : 'tvmaze';
            searchMetadata(query, 'series', source);
        });

        const calendarTitleInput = document.getElementById('calendarTitle');
        if (calendarTitleInput) {
            calendarTitleInput.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    fetchCalendarMetadataBtn.click();
                }
            });
        }
    }

    const fetchUpcomingTvMazeBtn = document.getElementById('fetchUpcomingTvMazeBtn');
    if (fetchUpcomingTvMazeBtn) {
        fetchUpcomingTvMazeBtn.addEventListener('click', () => {
            const query = document.getElementById('upcomingName').value.trim();
            if (!query) return alert("Lütfen aramak için bir show adı girin!");
            currentFetchType = 'Upcoming';
            const upcomingType = document.getElementById('upcomingType').value;
            const type = upcomingType === 'Movie' ? 'movie' : 'series';
            const source = document.querySelector('input[name="upcomingSource"]:checked').value;
            searchMetadata(query, type, source);
        });

        const upcomingNameInput = document.getElementById('upcomingName');
        if (upcomingNameInput) {
            upcomingNameInput.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    fetchUpcomingTvMazeBtn.click();
                }
            });
        }
    }

    async function searchMetadata(query, type, source) {
        console.log(`Fetching ${source} (${type}) for:`, query);
        const modalTitle = tmdbModal.querySelector('.modal-header h2');
        if (modalTitle) {
            modalTitle.innerText = source === 'tmdb' ? 'TMDB Arama Sonuçları' : 'TVMaze Arama Sonuçları';
        }
        tmdbResultsGrid.innerHTML = `<div class="loading-state">${source.toUpperCase()} taranıyor...</div>`;
        tmdbModal.style.display = 'block';

        try {
            const fetchUrl = `/public/api/metadata/search?query=${encodeURIComponent(query)}&type=${type}&source=${source}`;
            const response = await fetch(fetchUrl);
            if (!response.ok) throw new Error("Arama hatası");
            const data = await response.json();
            renderMetadataResults(data, type, source);
        } catch (error) {
            console.error("Metadata Search Fetch Error:", error);
            tmdbResultsGrid.innerHTML = '<div class="error-state">Bilgi getirilemedi.</div>';
        }
    }

    function renderMetadataResults(results, type, source) {
        tmdbResultsGrid.innerHTML = '';
        if (!results || results.length === 0) {
            tmdbResultsGrid.innerHTML = '<div class="loading-state">Sonuç bulunamadı.</div>';
            return;
        }

        results.slice(0, 12).forEach(item => {
            let name, image, id, year;

            if (source === 'tvmaze') {
                const show = item.show || item;
                name = show.name;
                image = show.image ? show.image.medium : 'https://via.placeholder.com/210x295?text=No+Poster';
                id = show.id;
                year = show.premiered ? show.premiered.substring(0, 4) : "-";
            } else {
                name = item.title || item.name;
                image = item.poster_path ? `https://image.tmdb.org/t/p/w200${item.poster_path}` : 'https://via.placeholder.com/210x295?text=No+Poster';
                id = item.id;
                year = (item.release_date || item.first_air_date || "").substring(0, 4) || "-";
            }

            const div = document.createElement('div');
            div.className = 'tmdb-item';
            div.innerHTML = `
                <img src="${image}" class="tmdb-poster" alt="${name}">
                <div class="tmdb-info">
                    <div class="tmdb-title">${name}</div>
                    <div class="tmdb-meta">${year}</div>
                </div>
            `;
            div.onclick = () => fetchMetadataDetails(id, type, source);
            tmdbResultsGrid.appendChild(div);
        });
    }

    async function fetchMetadataDetails(id, type, source) {
        tmdbResultsGrid.innerHTML = '<div class="loading-state">Detaylar getiriliyor...</div>';
        try {
            const response = await fetch(`/public/api/metadata/details?id=${id}&type=${type}&source=${source}`);
            const data = await response.json();
            populateFormWithMetadataData(data, type, source);
            tmdbModal.style.display = 'none';
        } catch (error) {
            alert("Detaylar alınırken hata oluştu.");
        }
    }

    function populateFormWithMetadataData(data, type, source) {
        let name, summary, category, image, year, countryCode, language;

        if (source === 'tvmaze') {
            name = data.name;
            summary = data.summary ? data.summary.replace(/<[^>]*>/g, '') : '';
            category = data.genres ? data.genres.join(', ') : '';
            image = data.image ? data.image.original : '';
            year = data.premiered ? data.premiered.substring(0, 4) : '2025';
            language = data.language;
            countryCode = data.network && data.network.country ? data.network.country.code :
                (data.webChannel && data.webChannel.country ? data.webChannel.country.code : '');
        } else {
            name = data.title || data.name;
            summary = data.overview || '';
            category = data.genres ? data.genres.map(g => g.name).join(', ') : '';
            image = data.poster_path ? `https://image.tmdb.org/t/p/original${data.poster_path}` : '';
            year = (data.release_date || data.first_air_date || '2025').substring(0, 4);
            language = data.original_language;
            countryCode = data.origin_country && data.origin_country.length > 0 ? data.origin_country[0] :
                (data.production_countries && data.production_countries.length > 0 ? data.production_countries[0].iso_3166_1 : '');
        }

        lastFetchedPosterUrl = image;

        const countryMap = {
            'KR': 'kr', 'TH': 'th', 'CN': 'cn', 'JP': 'jp', 'TR': 'tr',
            'US': 'us', 'BE': 'be', 'CH': 'ch', 'HK': 'hk',
            'CA': 'ca', 'ES': 'es', 'IN': 'in', 'VN': 'vn',
            'KH': 'kh', 'EE': 'ee', 'DE': 'de', 'FR': 'fr',
            'HR': 'hr', 'NL': 'nl', 'GB': 'gb', 'AT': 'at', 'IT': 'it',
            'PL': 'pl', 'AR': 'ar', 'BR': 'br', 'IE': 'ie', 'AU': 'au', 'PT': 'pt'
        };
        const mappedCountry = countryMap[countryCode] || countryCode;
        const langMap = {
            'Korean': 'Korece', 'ko': 'Korece',
            'English': 'İngilizce', 'en': 'İngilizce',
            'Japanese': 'Japonca', 'ja': 'Japonca',
            'Turkish': 'Türkçe', 'tr': 'Türkçe',
            'th': 'Tayca',
            'Indonesian': 'Endonezce', 'id': 'Endonezce',
            'French': 'Fransızca', 'fr': 'Fransızca',
            'Dutch': 'Flemenkçe', 'nl': 'Flemenkçe',
            'German': 'Almanca', 'de': 'Almanca',
            'Filipino': 'Filipince', 'tl': 'Filipince', 'fil': 'Filipince',
            'Spanish': 'İspanyolca', 'es': 'İspanyolca',
            'Hindi': 'Hintçe', 'hi': 'Hintçe',
            'Vietnamese': 'Vietnamca', 'vi': 'Vietnamca',
            'Khmer': 'Kmerce', 'km': 'Kmerce',
            'Croatian': 'Hırvatça', 'hr': 'Hırvatça',
            'Italian': 'İtalyanca', 'it': 'İtalyanca',
            'Polish': 'Lehçe', 'pl': 'Lehçe',
            'Portuguese': 'Portekizce', 'pt': 'Portekizce',
            'Irish': 'İrlandaca', 'ga': 'İrlandaca'
        };
        const mappedLang = langMap[language] || 'Korece';

        if (currentFetchType === 'Calendar') {
            const calTitle = document.getElementById('calendarTitle');
            if (calTitle) calTitle.value = name || '';
            const calPoster = document.getElementById('calendarPosterUrl');
            if (calPoster) calPoster.value = image || '';
            lastFetchedPosterUrl = image;

            const calCat = document.getElementById('calendarCategory');
            if (calCat) calCat.value = category || '';

            const calChan = document.getElementById('calendarChannel');
            if (calChan) {
                let chan = '';
                if (source === 'tvmaze') {
                    chan = (data.network && data.network.name) ? data.network.name :
                        (data.webChannel && data.webChannel.name ? data.webChannel.name : '');
                } else {
                    chan = (data.networks && data.networks.length > 0) ? data.networks[0].name : '';
                }
                calChan.value = chan;
            }

            const calSummary = document.getElementById('calendarSummary');
            if (calSummary) calSummary.value = summary || '';

            const calTmdb = document.getElementById('calendarTmdbId');
            if (calTmdb) calTmdb.value = (source === 'tmdb') ? data.id : '';
            const calTvmaze = document.getElementById('calendarTvmazeId');
            if (calTvmaze) calTvmaze.value = (source === 'tvmaze') ? data.id : '';

            // Auto-detect day if TVMaze schedule is available
            if (source === 'tvmaze' && data.schedule && data.schedule.days && data.schedule.days.length > 0) {
                const calDay = document.getElementById('calendarDay');
                if (calDay) calDay.value = data.schedule.days[0].toLowerCase();
            }

            // Auto-detect BL platform
            const checkText = ((name || '') + ' ' + (category || '') + ' ' + (summary || '')).toLowerCase();
            if (/\b(bl|boys'?\s*love|yaoi|shounen\s*ai|gay|lgbt|gl|yuri)\b/i.test(checkText)) {
                const blRadio = document.querySelector('input[name="calendarPlatform"][value="bldizi"]');
                if (blRadio) blRadio.checked = true;
            }
            syncCalendarPlatformCards();

            // Poster Preview
            const preview = document.getElementById('calendarPosterPreview');
            const previewImg = document.getElementById('calendarPosterImg');
            if (preview && previewImg) {
                if (image) {
                    previewImg.src = image;
                    preview.style.display = 'flex';
                } else {
                    preview.style.display = 'none';
                }
            }
            return;
        }

        if (currentFetchType === 'StreamLive') {
            const slTitle = document.getElementById('streamLiveTitle');
            if (slTitle) slTitle.value = name;
            const slImg = document.getElementById('streamLiveImageUrl');
            if (slImg) slImg.value = image;
            lastFetchedPosterUrl = image;

            const slDesc = document.getElementById('streamLiveDescription');
            if (slDesc) slDesc.value = summary || '';

            const slDur = document.getElementById('streamLiveDuration');
            const dur = data.runtime || (data.episode_run_time && data.episode_run_time.length ? data.episode_run_time[0] : null) || data.averageRuntime;
            if (slDur && dur) slDur.value = dur;

            updatePosterPreview('streamLive', image);
            return;
        }

        if (currentFetchType === 'Upcoming') {
            const upName = document.getElementById('upcomingName');
            if (upName) upName.value = name;
            const upImg = document.getElementById('upcomingImageUrl');
            if (upImg) upImg.value = image;
            lastFetchedPosterUrl = image;

            const upSummary = document.getElementById('upcomingSummary');
            if (upSummary) upSummary.value = summary || '';
            const upCats = document.getElementById('upcomingCategories');
            if (upCats) upCats.value = category || '';
            const upCast = document.getElementById('upcomingCastData');
            if (upCast && data.cast) upCast.value = JSON.stringify(data.cast);
            const upYear = document.getElementById('upcomingReleaseYear');
            if (upYear) upYear.value = year || '';
            const upCountry = document.getElementById('upcomingCountry');
            if (upCountry) upCountry.value = mappedCountry || '';
            const upLang = document.getElementById('upcomingLanguage');
            if (upLang) upLang.value = mappedLang || '';
            const upDur = document.getElementById('upcomingDuration');
            if (upDur && data.runtime) upDur.value = data.runtime;

            const relDate = (source === 'tvmaze') ? data.premiered : (data.release_date || data.first_air_date);
            const upDate = document.getElementById('upcomingDatetime');
            if (upDate) {
                if (relDate && relDate.length >= 10 && new Date(relDate).getTime() >= Date.now()) {
                    upDate.value = `${relDate.substring(0, 10)}T18:00`;
                } else {
                    const tomorrow = new Date();
                    tomorrow.setDate(tomorrow.getDate() + 1);
                    const yyyy = tomorrow.getFullYear();
                    const mm = String(tomorrow.getMonth() + 1).padStart(2, '0');
                    const dd = String(tomorrow.getDate()).padStart(2, '0');
                    upDate.value = `${yyyy}-${mm}-${dd}T20:00`;
                }
            }

            const checkStr = ((name || '') + ' ' + (category || '') + ' ' + (summary || '')).toLowerCase();
            const genreSelect = document.getElementById('upcomingGenre');
            if (genreSelect) {
                if (/\b(gl|girls'?\s*love|yuri|lesbian)\b/i.test(checkStr)) {
                    genreSelect.value = 'GL';
                } else if (/\b(bl|boys'?\s*love|yaoi|shounen\s*ai|gay|lgbt|lgbtq)\b/i.test(checkStr)) {
                    genreSelect.value = 'BL';
                }
            }

            updatePosterPreview('upcoming', image);
            return;
        } else if (type === 'movie' || type === 'Movie') {
            document.getElementById('movieName').value = name;
            document.getElementById('movieYear').value = year;
            document.getElementById('movieSummary').value = summary;
            document.getElementById('movieCategory').value = category;
            document.getElementById('movieImageUrl').value = image;
            document.getElementById('movieLanguage').value = mappedLang;
            if (data.cast && document.getElementById('movieCastData')) {
                document.getElementById('movieCastData').value = JSON.stringify(data.cast);
            }
            if (document.getElementById('movieCountry')) {
                const countryOption = Array.from(document.getElementById('movieCountry').options)
                    .find(o => o.value === mappedCountry || o.text === mappedCountry);
                if (countryOption) document.getElementById('movieCountry').value = countryOption.value;
            }
            updatePosterPreview('movie', image);
        } else if (type === 'series' || type === 'Series') {
            document.getElementById('seriesName').value = name;
            document.getElementById('seriesYear').value = year;
            document.getElementById('seriesSummary').value = summary;
            document.getElementById('seriesCategory').value = category;
            document.getElementById('seriesImageUrl').value = image;
            document.getElementById('seriesLanguage').value = mappedLang;
            document.getElementById('seriesType').value = 'Dizi';
            if (data.cast && document.getElementById('seriesCastData')) {
                document.getElementById('seriesCastData').value = JSON.stringify(data.cast);
            }
            if (document.getElementById('seriesCountry')) {
                const countryOption = Array.from(document.getElementById('seriesCountry').options)
                    .find(o => o.value === mappedCountry || o.text === mappedCountry);
                if (countryOption) document.getElementById('seriesCountry').value = countryOption.value;
            }
            updatePosterPreview('series', image);
        } else if (type === 'Upcoming' || type === 'upcoming') {
            document.getElementById('upcomingName').value = name;
            document.getElementById('upcomingImageUrl').value = image;
            if (document.getElementById('upcomingSummary')) document.getElementById('upcomingSummary').value = summary || '';
            if (document.getElementById('upcomingCastData') && data.cast) document.getElementById('upcomingCastData').value = JSON.stringify(data.cast);
            if (document.getElementById('upcomingReleaseYear')) document.getElementById('upcomingReleaseYear').value = year || '';
            if (document.getElementById('upcomingCountry')) document.getElementById('upcomingCountry').value = mappedCountry || '';
            if (document.getElementById('upcomingLanguage')) document.getElementById('upcomingLanguage').value = mappedLang || '';
            if (document.getElementById('upcomingDuration') && data.runtime) document.getElementById('upcomingDuration').value = data.runtime;
            updatePosterPreview('upcoming', image);
        }
    }

    closeModalBtn.onclick = () => {
        tmdbModal.classList.remove('active');
        tmdbModal.style.display = 'none'; // Keep both for safety during transition
    };

    // --- Profile Photo Preview ---
    window.openProfilePhotoPreview = function (element, url) {
        if (element.dataset.hasPhoto === 'false') return;

        console.log("Opening profile photo preview:", url);
        const modal = document.getElementById('profilePhotoModal');
        const enlargedImg = document.getElementById('enlargedProfilePhoto');
        if (modal && enlargedImg) {
            enlargedImg.src = url;
            modal.classList.add('active');
        } else {
            console.error("Profile photo modal elements not found!");
        }
    };

    document.querySelectorAll('.close-profile-photo-modal').forEach(btn => {
        btn.onclick = () => {
            const modal = document.getElementById('profilePhotoModal');
            if (modal) modal.classList.remove('active');
        };
    });

    window.addEventListener('click', (e) => {
        const tmdbModal = document.getElementById('tmdbModal');
        const banModal = document.getElementById('banModal');
        const profilePhotoModal = document.getElementById('profilePhotoModal');

        if (e.target == tmdbModal) {
            tmdbModal.classList.remove('active');
            tmdbModal.style.display = 'none';
        }
        if (e.target == banModal) banModal.classList.remove('active');
        if (e.target == profilePhotoModal) profilePhotoModal.classList.remove('active');
        const multiModal = document.getElementById('multiEpisodeModal');
        if (e.target == multiModal) multiModal.classList.remove('active');
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            const modals = document.querySelectorAll('.modal');
            modals.forEach(m => {
                m.classList.remove('active');
                if (m.id === 'tmdbModal') m.style.display = 'none';
            });
        }
    });
    // --- End Profile Photo Preview ---

    /**
     * DASHBOARD STATS CALCULATOR
     * Fetches counts from the server for Dashboard
     */
    function fetchDashboardStats() {
        fetch('/admin/dashboard-stats')
            .then(res => res.json())
            .then(data => {
                if (data.error) return;

                const movieEl = document.getElementById('statTotalMovies');
                if (movieEl) movieEl.innerText = data.movies || 0;

                const seriesEl = document.getElementById('statTotalSeries');
                if (seriesEl) seriesEl.innerText = data.series || 0;

                const epEl = document.getElementById('statTotalEpisodes');
                if (epEl) epEl.innerText = data.episodes || 0;

                const usersEl = document.getElementById('statTotalUsers');
                if (usersEl) usersEl.innerText = data.users || 0;
            })
            .catch(err => console.error("Dashboard stats error:", err));
    }

    /* ===========================================================
       PREMIUM DOSYA YÜKLEME MANTIĞI
       =========================================================== */
    window.handleFileSelect = function (input) {
        const container = input.closest('.premium-file-input');
        const nameSpan = container.querySelector('.file-name');

        if (input.files && input.files[0]) {
            const file = input.files[0];
            nameSpan.innerText = file.name;
            container.classList.add('has-file');

            // Boyut kontrolü uyarısı (opsiyonel görsel feedback)
            const sizeMB = file.size / (1024 * 1024);
            if (sizeMB > 95) {
                nameSpan.innerHTML = `<i class="fas fa-exclamation-triangle"></i> ${file.name} (Büyük Dosya)`;
                nameSpan.style.color = "var(--danger)";
            } else {
                nameSpan.style.color = "";
            }
        } else {
            nameSpan.innerText = "Dosya seçilmedi";
            container.classList.remove('has-file');
        }
    };

    function resetFileInputs() {
        document.querySelectorAll('.premium-file-input').forEach(container => {
            const input = container.querySelector('input[type="file"]');
            const nameSpan = container.querySelector('.file-name');
            if (input) input.value = '';
            if (nameSpan) nameSpan.innerText = "Dosya seçilmedi";
            container.classList.remove('has-file');
        });
    }

    // Drag and Drop Logic
    document.querySelectorAll('.premium-file-input').forEach(container => {
        const input = container.querySelector('input[type="file"]');

        ['dragenter', 'dragover', 'dragleave', 'drop'].forEach(eventName => {
            container.addEventListener(eventName, preventDefaults, false);
        });

        function preventDefaults(e) {
            e.preventDefault();
            e.stopPropagation();
        }

        ['dragenter', 'dragover'].forEach(eventName => {
            container.addEventListener(eventName, () => container.classList.add('drag-over'), false);
        });

        ['dragleave', 'drop'].forEach(eventName => {
            container.addEventListener(eventName, () => container.classList.remove('drag-over'), false);
        });

        container.addEventListener('drop', (e) => {
            const dt = e.dataTransfer;
            const files = dt.files;
            input.files = files;
            window.handleFileSelect(input);
        }, false);
    });

    /* ===========================================================
       UPCOMING (BEKLENENLER) YÖNETİMİ
       =========================================================== */
    const upcomingForm = document.getElementById('upcomingForm');
    const upcomingSearchInput = document.getElementById('upcomingSearch');
    const upcomingSearchResults = document.getElementById('upcomingSearchResults');
    const upcomingRefIdInput = document.getElementById('upcomingRefId');
    const upcomingRefTypeInput = document.getElementById('upcomingRefType');
    const upcomingRefDisplay = document.getElementById('upcomingRefDisplay');

    if (upcomingForm) {
        fetchUpcoming();

        // Search logic for upcoming reference
        upcomingSearchInput.addEventListener('input', function () {
            const query = this.value.trim();
            if (query.length < 2) {
                upcomingSearchResults.style.display = 'none';
                return;
            }
            fetch(`/api/search?q=${encodeURIComponent(query)}`)
                .then(res => res.json())
                .then(data => {
                    upcomingSearchResults.innerHTML = '';
                    if (data.length === 0) {
                        upcomingSearchResults.innerHTML = '<div class="search-result-item">Sonuç bulunamadı</div>';
                    } else {
                        data.slice(0, 10).forEach(item => {
                            const div = document.createElement('div');
                            div.className = 'search-result-item';
                            div.innerHTML = `<span>${item.Name || item.name}</span> <small>${item.Type || item.type}</small>`;
                            div.onclick = () => {
                                upcomingRefIdInput.value = item.ID || item.id;
                                upcomingRefTypeInput.value = item.Type || item.type;
                                upcomingRefDisplay.querySelector('strong').innerText = item.Name || item.name;
                                upcomingRefDisplay.style.display = 'flex';
                                upcomingSearchResults.style.display = 'none';
                                upcomingSearchInput.value = '';
                                // Also pre-fill the name field
                                document.getElementById('upcomingName').value = item.Name || item.name;
                                document.getElementById('upcomingType').value = (item.Type === 'Movie' ? 'Movie' : 'SoapOpera');
                                if (document.getElementById('upcomingSummary') && (item.Summary || item.summary)) {
                                    document.getElementById('upcomingSummary').value = item.Summary || item.summary;
                                }
                                if (document.getElementById('upcomingCategories')) {
                                    document.getElementById('upcomingCategories').value = item.Category || item.category || '';
                                }
                                
                                const isBlItem = item.isBl || item.SeriesType === 'BL' || item.MovieType === 'BL' || (item.category && item.category.includes('BL'));
                                const isGlItem = item.SeriesType === 'GL' || item.MovieType === 'GL' || (item.category && item.category.includes('GL'));
                                const genreEl = document.getElementById('upcomingGenre');
                                if (genreEl) {
                                    if (isBlItem) genreEl.value = 'BL';
                                    else if (isGlItem) genreEl.value = 'GL';
                                    else genreEl.value = 'Normal';
                                }
                                updatePosterPreview('upcoming', `/media/image/${item.ID || item.id}`);
                            };
                            upcomingSearchResults.appendChild(div);
                        });
                    }
                    upcomingSearchResults.style.display = 'block';
                });
        });

        document.querySelector('.btn-clear-upcoming').onclick = () => {
            upcomingRefIdInput.value = '';
            upcomingRefTypeInput.value = '';
            upcomingRefDisplay.style.display = 'none';
            if (document.getElementById('upcomingSummary')) document.getElementById('upcomingSummary').value = '';
            if (document.getElementById('upcomingCategories')) document.getElementById('upcomingCategories').value = '';
            if (document.getElementById('upcomingCastData')) document.getElementById('upcomingCastData').value = '';
            if (document.getElementById('upcomingReleaseYear')) document.getElementById('upcomingReleaseYear').value = '';
            if (document.getElementById('upcomingCountry')) document.getElementById('upcomingCountry').value = '';
            if (document.getElementById('upcomingLanguage')) document.getElementById('upcomingLanguage').value = '';
            if (document.getElementById('upcomingDuration')) document.getElementById('upcomingDuration').value = '';
            if (document.getElementById('upcomingSlug')) document.getElementById('upcomingSlug').value = '';
        };

        // File selection UI handler for upcoming
        const upcomingImageInput = document.getElementById('upcomingImage');
        const upcomingImageUrlInput = document.getElementById('upcomingImageUrl');
        const upcomingImageName = document.querySelector('#upcomingImageContainer .file-name');
        // upcomingForm is already declared globally, no need to redeclare here unless scope is intended to be local.
        // const upcomingForm = document.getElementById('upcomingForm');

        if (upcomingImageUrlInput) {
            upcomingImageUrlInput.addEventListener('input', function () {
                updatePosterPreview('upcoming', this.value);
                if (this.value) {
                    lastFetchedPosterUrl = this.value;
                    currentFetchType = 'Upcoming';
                }
            });
        }
        if (upcomingImageInput) {
            upcomingImageInput.addEventListener('change', function () {
                if (this.files && this.files.length > 0) {
                    const file = this.files[0];
                    upcomingImageName.innerText = file.name;
                    document.getElementById('upcomingImageContainer').classList.add('has-file');

                    const reader = new FileReader();
                    reader.onload = function (e) {
                        updatePosterPreview('upcoming', e.target.result);
                    };
                    reader.readAsDataURL(file);
                } else {
                    upcomingImageName.innerText = "Dosya seçilmedi";
                    document.getElementById('upcomingImageContainer').classList.remove('has-file');
                    updatePosterPreview('upcoming', null);
                }
            });
        }

        upcomingForm.addEventListener('submit', function (e) {
            e.preventDefault();
            const formData = new FormData();
            formData.append('name', document.getElementById('upcomingName').value);
            formData.append('type', document.getElementById('upcomingType').value);
            formData.append('category', 'Upcoming');
            formData.append('status', '');
            formData.append('datetime', document.getElementById('upcomingDatetime').value);
            const genreInput = document.getElementById('upcomingGenre');
            formData.append('genre', genreInput ? genreInput.value : 'Normal');

            const refId = upcomingRefIdInput.value;
            if (refId) formData.append('referenceId', refId);

            const summaryVal = document.getElementById('upcomingSummary') ? document.getElementById('upcomingSummary').value.trim() : '';
            if (summaryVal) formData.append('summary', summaryVal);
            const catsVal = document.getElementById('upcomingCategories') ? document.getElementById('upcomingCategories').value.trim() : '';
            if (catsVal) formData.append('categories', catsVal);
            const castVal = document.getElementById('upcomingCastData') ? document.getElementById('upcomingCastData').value.trim() : '';
            if (castVal) formData.append('castData', castVal);
            const yrVal = document.getElementById('upcomingReleaseYear') ? document.getElementById('upcomingReleaseYear').value.trim() : '';
            if (yrVal) formData.append('releaseYear', yrVal);
            const cntryVal = document.getElementById('upcomingCountry') ? document.getElementById('upcomingCountry').value.trim() : '';
            if (cntryVal) formData.append('country', cntryVal);
            const lngVal = document.getElementById('upcomingLanguage') ? document.getElementById('upcomingLanguage').value.trim() : '';
            if (lngVal) formData.append('language', lngVal);
            const durVal = document.getElementById('upcomingDuration') ? document.getElementById('upcomingDuration').value.trim() : '';
            if (durVal) formData.append('duration', durVal);
            const slgVal = document.getElementById('upcomingSlug') ? document.getElementById('upcomingSlug').value.trim() : '';
            if (slgVal) formData.append('slug', slgVal);

            const imageFile = upcomingImageInput.files[0];
            const manualImageUrl = document.getElementById('upcomingImageUrl').value.trim();

            if (imageFile) {
                formData.append('image', imageFile);
            } else if (manualImageUrl) {
                formData.append('imageUrl', manualImageUrl);
            } else if (lastFetchedPosterUrl && currentFetchType === 'Upcoming') {
                formData.append('imageUrl', lastFetchedPosterUrl);
            }

            fetch('/admin/add-upcoming', {
                method: 'POST',
                body: formData
            }).then(res => {
                if (res.ok) {
                    upcomingForm.reset();
                    if (document.getElementById('upcomingGenre')) document.getElementById('upcomingGenre').value = 'Normal';

                    upcomingRefDisplay.style.display = 'none';
                    upcomingRefIdInput.value = '';
                    if (document.getElementById('upcomingImageUrl')) document.getElementById('upcomingImageUrl').value = '';
                    if (document.getElementById('upcomingSummary')) document.getElementById('upcomingSummary').value = '';
                    if (document.getElementById('upcomingCategories')) document.getElementById('upcomingCategories').value = '';
                    if (document.getElementById('upcomingCastData')) document.getElementById('upcomingCastData').value = '';
                    if (document.getElementById('upcomingReleaseYear')) document.getElementById('upcomingReleaseYear').value = '';
                    if (document.getElementById('upcomingCountry')) document.getElementById('upcomingCountry').value = '';
                    if (document.getElementById('upcomingLanguage')) document.getElementById('upcomingLanguage').value = '';
                    if (document.getElementById('upcomingDuration')) document.getElementById('upcomingDuration').value = '';
                    if (document.getElementById('upcomingSlug')) document.getElementById('upcomingSlug').value = '';
                    upcomingImageName.innerText = "Resim seçin veya sürükleyin";
                    document.getElementById('upcomingImageContainer').classList.remove('has-file');
                    updatePosterPreview('upcoming', null);
                    lastFetchedPosterUrl = "";
                    fetchUpcoming();
                } else {
                    res.text().then(msg => alert("Hata: " + msg));
                }
            });
        });
    }

    function fetchUpcoming() {
        const filterEl = document.querySelector('input[name="upcomingTablePlatform"]:checked');
        const platform = filterEl ? filterEl.value : 'all';
        const url = (platform && platform !== 'all') ? `/admin/upcoming?platform=${encodeURIComponent(platform)}` : '/admin/upcoming';

        fetch(url)
            .then(res => res.json())
            .then(data => {
                const tbody = document.querySelector('#upcomingTable tbody');
                if (!tbody) return;
                tbody.innerHTML = '';
                if (!data || data.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="5" style="text-align: center; padding: 25px; color: rgba(255,255,255,0.4);">Kayıt bulunamadı.</td></tr>';
                    return;
                }
                data.forEach(item => {
                    const tr = document.createElement('tr');
                    let platformBadge = '';
                    const isBl = item.isBl === true || item.isBl === 1 || item.Genre === 'BL' || item.Genre === 'GL';
                    if (item.Genre === 'GL') {
                        platformBadge = '<span class="badge" style="background: #9c27b0; color: #fff; padding: 4px 8px; border-radius: 4px; font-weight: 700;">GL (BLD)</span>';
                    } else if (item.Genre === 'BL' || isBl) {
                        platformBadge = '<span class="badge" style="background: #e91e63; color: #fff; padding: 4px 8px; border-radius: 4px; font-weight: 700;">BL (BLD)</span>';
                    } else {
                        platformBadge = '<span class="badge" style="background: #2196f3; color: #fff; padding: 4px 8px; border-radius: 4px; font-weight: 700;">WhoDatIdols</span>';
                    }

                    tr.innerHTML = `
                        <td style="font-weight: 600;">
                            <div style="display: flex; align-items: center; gap: 12px;">
                                <img src="/media/image/${item.upcomingId}" style="width: 34px; height: 50px; object-fit: cover; border-radius: 4px; background: rgba(255,255,255,0.05);" onerror="this.src=\'/images/placeholder.webp\'">
                                <span>${item.name}</span>
                            </div>
                        </td>
                        <td>${item.type === 'Movie' ? 'Film' : 'Dizi'}</td>
                        <td>${platformBadge}</td>
                        <td>${new Date(item.datetime).toLocaleString('tr-TR')}</td>
                        <td>
                            <div style="display: flex; gap: 6px; align-items: center;">
                                <button type="button" class="btn btn-sm btn-success up-publish-btn"><i class="fas fa-upload"></i> YAYINLA</button>
                                <button type="button" class="btn btn-sm btn-danger up-delete-btn"><i class="fas fa-trash"></i> SİL</button>
                            </div>
                        </td>
                    `;
                    tr.querySelector('.up-publish-btn')?.addEventListener('click', () => publishUpcoming(item));
                    tr.querySelector('.up-delete-btn')?.addEventListener('click', () => deleteUpcoming(item.upcomingId));
                    tbody.appendChild(tr);
                });
            });
    }

    document.querySelectorAll('input[name="upcomingTablePlatform"]').forEach(radio => {
        radio.addEventListener('change', () => fetchUpcoming());
    });

    window.addSourceField = function (type, name = '', url = '') {
        const container = document.getElementById(`${type}SourcesList`);
        if (!container) return;

        const row = document.createElement('div');
        row.className = 'source-row premium-source-row';
        row.innerHTML = `
            <div class="source-inputs">
                <div class="input-with-icon">
                    <i class="fas fa-tag"></i>
                    <input type="text" class="source-name" placeholder="Kaynak Adı (örn: Vidmoly)" value="${name}">
                </div>
                <div class="input-with-icon">
                    <i class="fas fa-link"></i>
                    <input type="text" class="source-url" placeholder="Iframe URL veya Link" value="${url}" oninput="updateVideoRequirement('${type}')">
                </div>
            </div>
            <button type="button" class="btn-remove-source" onclick="removeSourceField(this, '${type}')" title="Kaynağı Kaldır">
                <i class="fas fa-times"></i>
            </button>
        `;

        const urlInput = row.querySelector('.source-url');
        const nameInput = row.querySelector('.source-name');

        function handleSourceUrlInput(inputEl) {
            let val = inputEl.value.trim();
            if (val.toLowerCase().includes('<iframe') && val.toLowerCase().includes('src=')) {
                inputEl.value = extractUrlFromIframeOrLink(val);
            }
            updateVideoRequirement(type);
            autoFillSourceName(inputEl, nameInput);
        }

        urlInput.addEventListener('paste', function (e) {
            const pastedText = (e.clipboardData || window.clipboardData)?.getData('text') || '';
            if (pastedText.toLowerCase().includes('<iframe') && pastedText.toLowerCase().includes('src=')) {
                e.preventDefault();
                const extractedUrl = extractUrlFromIframeOrLink(pastedText);
                this.value = extractedUrl;
                updateVideoRequirement(type);
                autoFillSourceName(this, nameInput);
            } else {
                setTimeout(() => {
                    handleSourceUrlInput(this);
                }, 30);
            }
        });

        urlInput.addEventListener('input', function () {
            handleSourceUrlInput(this);
        });

        if (url) {
            handleSourceUrlInput(urlInput);
        }

        container.appendChild(row);
        updateVideoRequirement(type);
    };

    window.removeSourceField = function (btn, type) {
        btn.parentElement.remove();
        updateVideoRequirement(type);
    };

    window.updateVideoRequirement = function (type) {
        const fileInput = type === 'movie' ? document.getElementById('movieFile') : document.getElementById('seriesFile');
        if (fileInput) {
            fileInput.removeAttribute('required');
        }
    }

    async function saveExternalSources(contentId, type) {
        try {
            // First delete existing sources
            await fetch(`/admin/delete-sources-for-content?contentId=${contentId}`, { method: 'DELETE' });

            const listDiv = document.getElementById(`${type}SourcesList`);
            if (!listDiv) return;

            const rows = listDiv.querySelectorAll('.source-row');
            let order = 0;
            for (const row of rows) {
                const name = row.querySelector('.source-name').value.trim();
                const url = row.querySelector('.source-url').value.trim();

                if (name && url) {
                    const res = await fetch('/admin/add-source', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({
                            contentId: contentId,
                            sourceName: name,
                            sourceUrl: url,
                            sortOrder: order++
                        })
                    });
                    if (!res.ok) {
                        const msg = await res.text();
                        alert(`Kaynak (${name}) kaydedilemedi: ${msg}`);
                    }
                }
            }
        } catch (e) {
            console.error("Source save error:", e);
            alert("Kaynaklar kaydedilirken bir hata oluştu. Lütfen konsolu kontrol edin.");
        }
    }

    window.publishUpcoming = function (item) {
        if (!item) return;

        const isMovie = item.type === 'Movie' || item.type === 'Film';
        if (isMovie) {
            document.querySelectorAll('.admin-section').forEach(s => s.style.display = 'none');
            const movieSection = document.getElementById('movie-section');
            if (movieSection) movieSection.style.display = 'block';
            document.querySelectorAll('.admin-nav-item').forEach(b => b.classList.remove('active'));
            const navBtn = document.querySelector('.admin-nav-item[data-target="movie-section"]');
            if (navBtn) navBtn.classList.add('active');

            resetMovieForm();

            const upIdInput = document.getElementById('movieUpcomingPublishId');
            if (upIdInput) upIdInput.value = item.upcomingId;
            const upTitle = document.getElementById('movieUpcomingPublishTitle');
            if (upTitle) upTitle.innerText = item.name || '';
            const upBanner = document.getElementById('movieUpcomingPublishBanner');
            if (upBanner) upBanner.style.display = 'flex';

            const nameEl = document.getElementById('movieName');
            if (nameEl) nameEl.value = item.name || '';
            const catEl = document.getElementById('movieCategory');
            if (catEl && (item.category || item.categories)) catEl.value = item.category || item.categories;
            const summaryEl = document.getElementById('movieSummary');
            if (summaryEl && item.summary) summaryEl.value = item.summary;
            const yearEl = document.getElementById('movieYear');
            if (yearEl && item.releaseYear) yearEl.value = item.releaseYear;
            const langEl = document.getElementById('movieLanguage');
            if (langEl && item.language) langEl.value = item.language;
            const countryEl = document.getElementById('movieCountry');
            if (countryEl && item.country) countryEl.value = item.country.toLowerCase();

            const typeEl = document.getElementById('movieType');
            if (typeEl) {
                if (item.Genre === 'GL') typeEl.value = 'GL';
                else if (item.Genre === 'BL' || item.isBl === 1 || item.isBl === true) typeEl.value = 'BL';
                else typeEl.value = 'Film';
            }

            if (typeof updatePosterPreview === 'function') {
                updatePosterPreview('movie', '/media/image/' + item.upcomingId);
            }

            const submitBtn = document.getElementById('movieSubmitBtn');
            if (submitBtn) {
                submitBtn.innerHTML = '<i class="fas fa-upload"></i> FİLMİ YAYINLA VE LİSTEDEN KALDIR';
            }

            window.scrollTo({ top: 0, behavior: 'smooth' });
        } else {
            document.querySelectorAll('.admin-section').forEach(s => s.style.display = 'none');
            const seriesSection = document.getElementById('series-section');
            if (seriesSection) seriesSection.style.display = 'block';
            document.querySelectorAll('.admin-nav-item').forEach(b => b.classList.remove('active'));
            const navBtn = document.querySelector('.admin-nav-item[data-target="series-section"]');
            if (navBtn) navBtn.classList.add('active');

            resetSeriesForm();

            const upIdInput = document.getElementById('seriesUpcomingPublishId');
            if (upIdInput) upIdInput.value = item.upcomingId;
            const upTitle = document.getElementById('seriesUpcomingPublishTitle');
            if (upTitle) upTitle.innerText = item.name || '';
            const upBanner = document.getElementById('seriesUpcomingPublishBanner');
            if (upBanner) upBanner.style.display = 'flex';

            const nameEl = document.getElementById('seriesName');
            if (nameEl) nameEl.value = item.name || '';
            const catEl = document.getElementById('seriesCategory');
            if (catEl && (item.category || item.categories)) catEl.value = item.category || item.categories;
            const summaryEl = document.getElementById('seriesSummary');
            if (summaryEl && item.summary) summaryEl.value = item.summary;
            const yearEl = document.getElementById('seriesYear');
            if (yearEl && item.releaseYear) yearEl.value = item.releaseYear;
            const langEl = document.getElementById('seriesLanguage');
            if (langEl && item.language) langEl.value = item.language;
            const countryEl = document.getElementById('seriesCountry');
            if (countryEl && item.country) countryEl.value = item.country.toLowerCase();

            const typeEl = document.getElementById('seriesType');
            if (typeEl) {
                if (item.Genre === 'GL') typeEl.value = 'GL';
                else if (item.Genre === 'BL' || item.isBl === 1 || item.isBl === true) typeEl.value = 'BL';
                else typeEl.value = 'Dizi';
            }

            if (typeof updatePosterPreview === 'function') {
                updatePosterPreview('series', '/media/image/' + item.upcomingId);
            }

            const submitBtn = document.getElementById('seriesSubmitBtn');
            if (submitBtn) {
                submitBtn.innerHTML = '<i class="fas fa-upload"></i> DİZİYİ YAYINLA VE LİSTEDEN KALDIR';
            }

            window.scrollTo({ top: 0, behavior: 'smooth' });
        }
    };

    window.cancelMovieUpcomingPublish = function () {
        const upIdInput = document.getElementById('movieUpcomingPublishId');
        if (upIdInput) upIdInput.value = '';
        const upBanner = document.getElementById('movieUpcomingPublishBanner');
        if (upBanner) upBanner.style.display = 'none';
        const submitBtn = document.getElementById('movieSubmitBtn');
        if (submitBtn) submitBtn.innerHTML = '<i class="fas fa-save"></i> FİLMİ KAYDET';
        resetMovieForm();
    };

    window.cancelSeriesUpcomingPublish = function () {
        const upIdInput = document.getElementById('seriesUpcomingPublishId');
        if (upIdInput) upIdInput.value = '';
        const upBanner = document.getElementById('seriesUpcomingPublishBanner');
        if (upBanner) upBanner.style.display = 'none';
        const submitBtn = document.getElementById('seriesSubmitBtn');
        if (submitBtn) submitBtn.innerHTML = '<i class="fas fa-save"></i> BÖLÜMÜ / DİZİYİ KAYDET';
        resetSeriesForm();
    };

    window.deleteUpcoming = function (id) {
        if (!confirm("Bunu silmek istediğinize emin misiniz?")) return;
        fetch(`/admin/delete-upcoming?id=${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) fetchUpcoming();
                else res.text().then(msg => alert("Hata: " + msg));
            });
    };

    /* ===========================================================
       VIEW MANAGEMENT (İZLENME YÖNETİMİ)
       =========================================================== */
    const viewStatsSearchInput = document.getElementById('viewStatsSearch');
    if (viewStatsSearchInput) {
        viewStatsSearchInput.addEventListener('input', updateViewStatsVisibility);
    }

    let currentWeeklyBestPlatform = 'whodatidols';
    let currentClickStatsSort = 'newest';
    let cachedClickStatsData = null;

    function initWeeklyBestPlatformSwitch() {
        const radios = document.querySelectorAll('input[name="weeklyBestPlatform"]');
        radios.forEach(radio => {
            radio.addEventListener('change', (e) => {
                currentWeeklyBestPlatform = e.target.value;
                fetchViewStats(currentWeeklyBestPlatform);
            });
        });

        const sortRadios = document.querySelectorAll('input[name="clickStatsSort"]');
        sortRadios.forEach(radio => {
            radio.addEventListener('change', (e) => {
                currentClickStatsSort = e.target.value;
                if (cachedClickStatsData) {
                    renderClickStatsLists(cachedClickStatsData);
                }
            });
        });
    }

    function escapeHtmlPanel(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function renderClickStatsLists(data) {
        const upcomingList = document.getElementById('upcomingClicksList');
        const newSeriesList = document.getElementById('newSeriesClicksList');
        const newMoviesList = document.getElementById('newMoviesClicksList');

        const sortByMode = (arr, isUpcoming) => {
            const copy = Array.isArray(arr) ? [...arr] : [];
            if (currentClickStatsSort === 'clicks') {
                copy.sort((a, b) => ((b.clickCount || 0) - (a.clickCount || 0)) || ((b.weeklyClickCount || 0) - (a.weeklyClickCount || 0)));
            } else if (!isUpcoming) {
                copy.sort((a, b) => {
                    const da = a.uploadDate ? new Date(a.uploadDate).getTime() : 0;
                    const db = b.uploadDate ? new Date(b.uploadDate).getTime() : 0;
                    return db - da;
                });
            }
            return copy;
        };

        if (upcomingList) {
            upcomingList.innerHTML = '';
            const items = sortByMode(data.upcoming, true);
            if (items.length === 0) {
                upcomingList.innerHTML = '<div class="loading-state" style="color: rgba(255,255,255,0.4);">Yüklenecek içerik yok</div>';
            } else {
                items.forEach((item, index) => {
                    const rank = index + 1;
                    const slugText = item.Slug ? `/${item.Slug}` : '';
                    const el = document.createElement('div');
                    el.className = 'weekly-best-item';
                    el.innerHTML = `
                        <div class="weekly-best-rank rank-${rank <= 3 ? rank : 'other'}">${rank}</div>
                        <img src="/media/image/${item.ID}" alt="${escapeHtmlPanel(item.Name || 'Poster')}" class="weekly-best-poster" onerror="this.onerror=null; this.src='/images/placeholder.webp'">
                        <div class="weekly-best-details">
                            <span class="weekly-best-name" title="${escapeHtmlPanel(item.Name)}">${escapeHtmlPanel(item.Name)}</span>
                            <div class="click-stat-submeta">
                                ${slugText ? `<span class="click-stat-slug" title="${escapeHtmlPanel(slugText)}">${escapeHtmlPanel(slugText)}</span>` : ''}
                                <span>Haftalık: ${item.weeklyClickCount || 0}</span>
                            </div>
                        </div>
                        <div class="click-stat-views-col">
                            <span class="weekly-best-views-badge"><i class="fas fa-arrow-pointer" style="font-size:0.75rem; margin-right:3px;"></i> ${item.clickCount || 0} tıklanma</span>
                            <span class="click-stat-subcount">Bugün: ${item.todayClickCount || 0}</span>
                        </div>
                    `;
                    upcomingList.appendChild(el);
                });
            }
        }

        if (newSeriesList) {
            newSeriesList.innerHTML = '';
            const items = sortByMode(data.newSeries, false);
            if (items.length === 0) {
                newSeriesList.innerHTML = '<div class="loading-state" style="color: rgba(255,255,255,0.4);">Yeni dizi verisi yok</div>';
            } else {
                items.forEach((item, index) => {
                    const rank = index + 1;
                    const sType = item.SeriesType || 'Dizi';
                    const secClicks = item.sectionClickCount || 0;
                    const el = document.createElement('div');
                    el.className = 'weekly-best-item';
                    el.innerHTML = `
                        <div class="weekly-best-rank rank-${rank <= 3 ? rank : 'other'}">${rank}</div>
                        <img src="/media/image/${item.ID}" alt="${escapeHtmlPanel(item.Name || 'Poster')}" class="weekly-best-poster" onerror="this.onerror=null; this.src='/images/placeholder.webp'">
                        <div class="weekly-best-details">
                            <span class="weekly-best-name" title="${escapeHtmlPanel(item.Name)}">${escapeHtmlPanel(item.Name)}</span>
                            <div class="click-stat-submeta">
                                <span>${escapeHtmlPanel(sType)}</span>
                                <span>• Haftalık: ${item.weeklyClickCount || 0}</span>
                                ${secClicks > 0 ? `<span>• Kart: ${secClicks}</span>` : ''}
                            </div>
                        </div>
                        <div class="click-stat-views-col">
                            <span class="weekly-best-views-badge"><i class="fas fa-arrow-pointer" style="font-size:0.75rem; margin-right:3px;"></i> ${item.clickCount || 0} tıklanma</span>
                            <span class="click-stat-subcount">Bölüm izlenme: ${item.viewCount || 0}</span>
                        </div>
                    `;
                    newSeriesList.appendChild(el);
                });
            }
        }

        if (newMoviesList) {
            newMoviesList.innerHTML = '';
            const items = sortByMode(data.newMovies, false);
            if (items.length === 0) {
                newMoviesList.innerHTML = '<div class="loading-state" style="color: rgba(255,255,255,0.4);">Yeni film verisi yok</div>';
            } else {
                items.forEach((item, index) => {
                    const rank = index + 1;
                    const secClicks = item.sectionClickCount || 0;
                    const el = document.createElement('div');
                    el.className = 'weekly-best-item';
                    el.innerHTML = `
                        <div class="weekly-best-rank rank-${rank <= 3 ? rank : 'other'}">${rank}</div>
                        <img src="/media/image/${item.ID}" alt="${escapeHtmlPanel(item.Name || 'Poster')}" class="weekly-best-poster" onerror="this.onerror=null; this.src='/images/placeholder.webp'">
                        <div class="weekly-best-details">
                            <span class="weekly-best-name" title="${escapeHtmlPanel(item.Name)}">${escapeHtmlPanel(item.Name)}</span>
                            <div class="click-stat-submeta">
                                <span>Film</span>
                                <span>• Haftalık: ${item.weeklyClickCount || 0}</span>
                                ${secClicks > 0 ? `<span>• Kart: ${secClicks}</span>` : ''}
                            </div>
                        </div>
                        <div class="click-stat-views-col">
                            <span class="weekly-best-views-badge"><i class="fas fa-arrow-pointer" style="font-size:0.75rem; margin-right:3px;"></i> ${item.clickCount || 0} tıklanma</span>
                            <span class="click-stat-subcount">İzlenme: ${item.viewCount || 0}</span>
                        </div>
                    `;
                    newMoviesList.appendChild(el);
                });
            }
        }
    }

    function fetchViewStats(platform) {
        if (platform) {
            currentWeeklyBestPlatform = platform;
        }
        const activePlatform = currentWeeklyBestPlatform || 'whodatidols';

        // Fetch weekly best stats for the side-by-side tables
        fetch(`/admin/weekly-best-stats?platform=${encodeURIComponent(activePlatform)}`)
            .then(res => res.json())
            .then(data => {
                const moviesList = document.getElementById('weeklyBestMoviesList');
                const seriesList = document.getElementById('weeklyBestSeriesList');
                
                if (moviesList) {
                    moviesList.innerHTML = '';
                    if (!data.movies || data.movies.length === 0) {
                        moviesList.innerHTML = '<div class="loading-state" style="color: rgba(255,255,255,0.4);">İzlenme verisi yok</div>';
                    } else {
                        data.movies.forEach((item, index) => {
                            const rank = index + 1;
                            const el = document.createElement('div');
                            el.className = 'weekly-best-item';
                            el.innerHTML = `
                                <div class="weekly-best-rank rank-${rank <= 3 ? rank : 'other'}">${rank}</div>
                                <img src="/media/image/${item.ID}" alt="${escapeHtmlPanel(item.name || 'Poster')}" class="weekly-best-poster" onerror="this.onerror=null; this.src='/images/placeholder.webp'">
                                <div class="weekly-best-details">
                                    <span class="weekly-best-name" title="${escapeHtmlPanel(item.name)}">${escapeHtmlPanel(item.name)}</span>
                                </div>
                                <div class="weekly-best-views">
                                    <span class="weekly-best-views-badge"><i class="fas fa-play" style="font-size:0.75rem; margin-right:3px;"></i> ${item.weeklyViewCount || 0} izlenme</span>
                                </div>
                            `;
                            moviesList.appendChild(el);
                        });
                    }
                }
                
                if (seriesList) {
                    seriesList.innerHTML = '';
                    if (!data.series || data.series.length === 0) {
                        seriesList.innerHTML = '<div class="loading-state" style="color: rgba(255,255,255,0.4);">İzlenme verisi yok</div>';
                    } else {
                        data.series.forEach((item, index) => {
                            const rank = index + 1;
                            const el = document.createElement('div');
                            el.className = 'weekly-best-item';
                            el.innerHTML = `
                                <div class="weekly-best-rank rank-${rank <= 3 ? rank : 'other'}">${rank}</div>
                                <img src="/media/image/${item.ID}" alt="${escapeHtmlPanel(item.name || 'Poster')}" class="weekly-best-poster" onerror="this.onerror=null; this.src='/images/placeholder.webp'">
                                <div class="weekly-best-details">
                                    <span class="weekly-best-name" title="${escapeHtmlPanel(item.name)}">${escapeHtmlPanel(item.name)}</span>
                                </div>
                                <div class="weekly-best-views">
                                    <span class="weekly-best-views-badge"><i class="fas fa-play" style="font-size:0.75rem; margin-right:3px;"></i> ${item.weeklyViewCount || 0} izlenme</span>
                                </div>
                            `;
                            seriesList.appendChild(el);
                        });
                    }
                }
            })
            .catch(err => console.error("Weekly best stats error:", err));

        // Fetch click stats (Upcoming, New Series, New Movies)
        fetch(`/admin/click-stats?platform=${encodeURIComponent(activePlatform)}`)
            .then(res => res.json())
            .then(data => {
                cachedClickStatsData = data;
                renderClickStatsLists(data);
            })
            .catch(err => console.error("Click stats error:", err));

        // Fetch main view & click stats
        fetch(`/admin/view-stats?platform=${encodeURIComponent(activePlatform)}`)
            .then(res => res.json())
            .then(stats => {
                const tbody = document.querySelector('#viewStatsTable tbody');
                if (!tbody) return;
                tbody.innerHTML = '';
                stats.forEach(item => {
                    const tr = document.createElement('tr');
                    const isMovie = item.Type === 'Movie';
                    const isUpcoming = item.Type === 'Upcoming';
                    const dataType = isUpcoming ? 'upcoming' : (isMovie ? 'movies' : 'series');
                    const typeLabel = isUpcoming ? 'Yüklenecek' : (isMovie ? 'Film' : 'Dizi');
                    const totalCounterVal = isUpcoming ? (item.clickCount || 0) : (item.viewCount || 0);
                    tr.setAttribute('data-type', dataType);
                    tr.innerHTML = `
                        <td style="font-weight: 600;">${escapeHtmlPanel(item.Name)}</td>
                        <td><span class="item-type">${typeLabel}</span></td>
                        <td style="text-align: center;">
                            <span class="badge" style="background: rgba(var(--primary-rgb), 0.15); color: var(--primary); font-weight: 700; padding: 6px 12px; border-radius: 6px;">
                                ${item.weeklyClickCount || 0} / ${item.clickCount || 0}
                            </span>
                        </td>
                        <td style="text-align: center;">
                            ${isUpcoming
                                ? '<span style="color: rgba(255,255,255,0.4);">—</span>'
                                : `<span class="badge" style="background: rgba(var(--primary-rgb), 0.15); color: var(--primary); font-weight: 700; padding: 6px 12px; border-radius: 6px;">${item.weeklyViewCount || 0}</span>`
                            }
                        </td>
                        <td>
                            <div class="premium-counter" title="${isUpcoming ? 'Toplam Tıklanma' : 'Toplam İzlenme'}">
                                <button class="spin-btn minus" onclick="stepViewCount('${item.ID}', -1)"><i class="fas fa-minus"></i></button>
                                <input type="number" class="view-input" value="${totalCounterVal}" id="view_input_${item.ID}">
                                <button class="spin-btn plus" onclick="stepViewCount('${item.ID}', 1)"><i class="fas fa-plus"></i></button>
                            </div>
                        </td>
                        <td>
                            <button class="btn btn-sm btn-primary" onclick="updateViewCount('${item.ID}', '${item.Type}')">
                                <i class="fas fa-save"></i> GÜNCELLE
                            </button>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });

                // Apply initial filter/search if any
                updateViewStatsVisibility();
            })
            .catch(err => console.error("View stats error:", err));
    }

    initWeeklyBestPlatformSwitch();

    // Filter Logic for View Management
    const vsFilterRadios = document.querySelectorAll('input[name="viewStatsFilter"]');
    if (vsFilterRadios.length > 0) {
        vsFilterRadios.forEach(radio => {
            radio.addEventListener('change', updateViewStatsVisibility);
        });
    }

    function updateViewStatsVisibility() {
        const selectedType = document.querySelector('input[name="viewStatsFilter"]:checked').value;
        const query = (document.getElementById('viewStatsSearch')?.value || '').toLowerCase().trim();
        const rows = document.querySelectorAll('#viewStatsTable tbody tr');

        rows.forEach(row => {
            const typeMatch = (selectedType === 'all' || row.getAttribute('data-type') === selectedType);
            const nameMatch = row.cells[0].innerText.toLowerCase().includes(query);

            if (typeMatch && nameMatch) {
                row.style.display = '';
            } else {
                row.style.display = 'none';
            }
        });
    }

    window.stepViewCount = function (id, step) {
        const input = document.getElementById(`view_input_${id}`);
        if (!input) return;
        let val = parseInt(input.value) || 0;
        val += step;
        if (val < 0) val = 0;
        input.value = val;
    };

    window.updateViewCount = function (id, type) {
        const input = document.getElementById(`view_input_${id}`);
        if (!input) return;
        const newCount = input.value;

        const formData = new URLSearchParams();
        formData.append('id', id);
        formData.append('type', type);
        formData.append('count', newCount);

        fetch('/admin/update-view-count', {
            method: 'POST',
            body: formData
        }).then(res => {
            if (res.ok) {
                alert(type === 'Upcoming' ? "Tıklanma sayısı başarıyla güncellendi." : "İzlenme sayısı başarıyla güncellendi.");
                fetchViewStats(currentWeeklyBestPlatform);
            } else {
                res.text().then(msg => alert("Hata: " + msg));
            }
        });
    }

    /* ===========================================================
       KULLANICI YÖNETİMİ (USER MANAGEMENT)
       =========================================================== */
    const userSearchInput = document.getElementById('userSearch');
    if (userSearchInput) {
        userSearchInput.addEventListener('input', function () {
            const query = this.value.toLowerCase().trim();
            const rows = document.querySelectorAll('#userTable tbody tr');
            rows.forEach(row => {
                if (row.cells.length < 3) return;
                const nickname = row.cells[1].innerText.toLowerCase();
                const email = row.cells[2].innerText.toLowerCase();
                row.style.display = (nickname.includes(query) || email.includes(query)) ? '' : 'none';
            });
            const deletedRows = document.querySelectorAll('#deletedUserTable tbody tr');
            deletedRows.forEach(row => {
                if (row.cells.length < 2) return;
                const nickname = row.cells[0].innerText.toLowerCase();
                const email = row.cells[1].innerText.toLowerCase();
                row.style.display = (nickname.includes(query) || email.includes(query)) ? '' : 'none';
            });
        });
    }

    const banModal = document.getElementById('banModal');
    let currentBanUserId = null;

    window.openBanModal = function (userId, nickname) {
        currentBanUserId = userId;
        document.getElementById('banUserPlaceholder').innerHTML = `<strong>${escapeHtml(nickname)}</strong> kullanıcısını yasaklamak üzeresiniz.`;
        document.getElementById('banReason').value = '';
        banModal.classList.add('active');
        if (typeof window.loadBanModalLinkedAccounts === 'function') {
            window.loadBanModalLinkedAccounts(userId);
        }
    };

    document.querySelectorAll('.close-ban-modal').forEach(btn => {
        btn.onclick = () => { banModal.classList.remove('active'); };
    });

    document.getElementById('confirmBanBtn').onclick = () => {
        const reason = document.getElementById('banReason').value.trim();
        if (!reason) return alert("Lütfen bir yasaklama nedeni giriniz!");
        const linked = (typeof window.getBanModalLinkedSelection === 'function')
            ? window.getBanModalLinkedSelection()
            : { selectedUserIds: [], banSharedIps: false, sharedIps: [] };
        if (linked.selectedUserIds.length > 0 || linked.banSharedIps) {
            fetch('/admin/account-links/ban-linked', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    primaryUserId: currentBanUserId,
                    userIds: linked.selectedUserIds,
                    reason,
                    banSharedIps: linked.banSharedIps,
                    sharedIps: linked.sharedIps
                })
            }).then(async res => {
                const data = await res.json().catch(() => ({}));
                if (res.ok && data.success) {
                    let msg = `Yasaklanan hesaplar: ${(data.bannedAccounts || []).join(', ') || '-'}`;
                    if (data.bannedIps && data.bannedIps.length) {
                        msg += `\nYasaklanan IP'ler: ${data.bannedIps.join(', ')}`;
                    }
                    if (data.skipped && data.skipped.length) {
                        msg += `\nKorunan hesaplar: ${data.skipped.map(s => `${s.nickname} (${s.reason})`).join(', ')}`;
                    }
                    alert(msg);
                    if (banModal) banModal.classList.remove('active');
                    fetchUsers();
                } else {
                    alert("Hata: " + (data.message || res.statusText));
                }
            }).catch(err => alert("Hata: " + err.message));
            return;
        }
        toggleUserBan(currentBanUserId, true, reason);
    };

    function fetchUsers() {
        const roles = window.currentAdmin ? window.currentAdmin.roles : [];
        const isSuperAdmin = roles.includes('ROLE_SUPER_ADMIN') || roles.includes('ROLE_KURUCU') || roles.includes('ROLE_GELISTIRICI');

        if (!isSuperAdmin) return;

        fetch('/admin/users')
            .then(res => res.json())
            .then(users => {
                const totalUsers = users.length;
                const totalUsersEl = document.getElementById('statTotalUsers');
                if (totalUsersEl) totalUsersEl.innerText = totalUsers;

                const badgeEl = document.getElementById('userCountBadge');
                if (badgeEl) badgeEl.innerText = totalUsers;

                const tbody = document.querySelector('#userTable tbody');
                if (!tbody) return;
                tbody.innerHTML = '';
                users.forEach(user => {
                    const tr = document.createElement('tr');
                    tr.setAttribute('data-user-id', user.id);
                    tr.setAttribute('data-nickname', user.nickname || '');
                    const isBanned = user.isBanned;
                    const statusBadge = isBanned ?
                        '<span class="badge" style="background:#dc3545; color:#fff; padding:4px 8px; border-radius:4px; font-weight: 700;">Yasaklı</span>' :
                        '<span class="badge" style="background:var(--primary-color); color:#fff; padding:4px 8px; border-radius:4px; font-weight: 700;">Aktif</span>';

                    const nicknameDisplay = escapeHtml(user.nickname || '-');
                    const emailDisplay = escapeHtml(user.email || '-');
                    const nameDisplay = escapeHtml(user.name || '');
                    const surnameDisplay = escapeHtml(user.surname || '');
                    const fullNameDisplay = (nameDisplay || surnameDisplay) ? `${nameDisplay} ${surnameDisplay}`.trim() : '-';
                    const banReasonDisplay = escapeHtml(user.banReason || '-');

                    const initialLetter = (user.nickname || 'X').charAt(0).toUpperCase();
                    const avatarUrl = `/media/profile/${user.id}?t=${new Date().getTime()}`;

                    tr.innerHTML = `
                        <td>
                            <div onclick="openProfilePhotoPreview(this, '${avatarUrl}')" data-has-photo="true" style="width: 35px; height: 35px; border-radius: 50%; background-color: var(--primary-color); color: white; display: flex; align-items: center; justify-content: center; font-weight: bold; position: relative; overflow: hidden; font-size: 14px; cursor: pointer; transition: transform 0.2s;" onmouseover="if(this.dataset.hasPhoto==='true') this.style.transform='scale(1.1)'" onmouseout="this.style.transform='scale(1)'">
                                <span style="pointer-events: none;">${initialLetter}</span>
                                <img src="${avatarUrl}" alt="Avatar" onerror="this.style.display='none'; this.parentElement.dataset.hasPhoto='false'; this.parentElement.style.cursor='default'; this.parentElement.style.transform='none';" style="position: absolute; top:0; left:0; width:100%; height:100%; object-fit: cover; z-index: 1; pointer-events: none;">
                            </div>
                        </td>
                        <td style="font-weight: 600;">${nicknameDisplay}</td>
                        <td title="${emailDisplay}">${(emailDisplay.length > 25) ? emailDisplay.substring(0, 25) + '...' : emailDisplay}</td>
                        <td>${fullNameDisplay}</td>
                        <td>
                            <div style="display: flex; align-items: center; gap: 10px;">
                                <div class="premium-role-select">
                                    <div class="role-badge-display" onclick="toggleRoleDropdown(this)" data-role="${user.role || 'USER'}">
                                        <span>${user.role || 'USER'}</span>
                                        <i class="fas fa-chevron-down"></i>
                                    </div>
                                    <div class="role-dropdown-menu">
                                        <div class="role-option ${user.role === 'USER' || !user.role ? 'active' : ''}" data-role="USER" onclick="updateUserRoleUnified('${user.id}', 'USER', this)">User</div>
                                        <div class="role-option ${user.role === 'CEVIRMEN' ? 'active' : ''}" data-role="CEVIRMEN" onclick="updateUserRoleUnified('${user.id}', 'CEVIRMEN', this)">Çevirmen</div>
                                        <div class="role-option ${user.role === 'ADMIN' ? 'active' : ''}" data-role="ADMIN" onclick="updateUserRoleUnified('${user.id}', 'ADMIN', this)">Admin</div>
                                        <div class="role-option ${user.role === 'KURUCU' ? 'active' : ''}" data-role="KURUCU" onclick="updateUserRoleUnified('${user.id}', 'KURUCU', this)">Kurucu</div>
                                        <div class="role-option ${user.role === 'GELISTIRICI' ? 'active' : ''}" data-role="GELISTIRICI" onclick="updateUserRoleUnified('${user.id}', 'GELISTIRICI', this)">Gelistirici</div>
                                    </div>
                                </div>
                                ${user.isVerified ? '<span title="Doğrulanmış Hesap" style="color: var(--primary-color); font-size: 1.2rem; cursor: help;"><i class="fas fa-check-circle"></i></span>' : ''}
                            </div>
                        </td>
                        <td>${statusBadge}</td>
                        <td style="max-width: 200px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${banReasonDisplay}">${banReasonDisplay}</td>
                        <td>
                            <div class="action-btn-group">
                                <button class="action-btn-premium" style="background: rgba(255, 215, 64, 0.14); color: #ffd740; border: 1px solid rgba(255, 215, 64, 0.35);" onclick="openUserBadgesInAdmin('${user.id}')" title="Rozetleri Yönet"><i class="fas fa-trophy"></i></button>
                                ${isBanned ?
                            `<button class="action-btn-premium btn-unban" onclick="toggleUserBan('${user.id}', false, '')" title="Yasağı Kaldır"><i class="fas fa-undo"></i></button>` :
                            `<button class="action-btn-premium btn-ban" onclick="openBanModal('${user.id}', '${nicknameDisplay.replace(/'/g, "\\'")}')" title="Yasakla"><i class="fas fa-ban"></i></button>`
                        }
                                <button class="action-btn-premium btn-delete" onclick="deleteUser('${user.id}', '${nicknameDisplay.replace(/'/g, "\\'")}')" title="Kullanıcıyı Sil"><i class="fas fa-trash"></i></button>
                            </div>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });
                if (typeof window.enrichUserTableWithLinks === 'function') {
                    window.enrichUserTableWithLinks();
                }
            })
            .catch(err => console.error("User fetch error:", err));

        fetchDeletedUsers();
    }

    function formatPanelDate(value) {
        if (!value) return '-';
        try {
            return new Date(value).toLocaleString('tr-TR', {
                day: '2-digit', month: '2-digit', year: 'numeric',
                hour: '2-digit', minute: '2-digit'
            });
        } catch (e) {
            return String(value);
        }
    }

    function fetchDeletedUsers() {
        const roles = window.currentAdmin ? window.currentAdmin.roles : [];
        const isSuperAdmin = roles.includes('ROLE_SUPER_ADMIN') || roles.includes('ROLE_KURUCU') || roles.includes('ROLE_GELISTIRICI');
        if (!isSuperAdmin) return;

        fetch('/admin/deleted-users')
            .then(res => res.json())
            .then(items => {
                const list = Array.isArray(items) ? items : [];
                const badgeEl = document.getElementById('deletedUserCountBadge');
                if (badgeEl) badgeEl.innerText = list.filter(x => x.status !== 'RESTORED').length;

                const tbody = document.querySelector('#deletedUserTable tbody');
                if (!tbody) return;
                tbody.innerHTML = '';

                if (list.length === 0) {
                    const tr = document.createElement('tr');
                    tr.innerHTML = '<td colspan="9" style="text-align:center; padding: 24px; color: #aaa;">Silinen hesap kaydı bulunmuyor.</td>';
                    tbody.appendChild(tr);
                    return;
                }

                list.forEach(item => {
                    const tr = document.createElement('tr');
                    const nicknameDisplay = escapeHtml(item.nickname || '-');
                    const emailDisplay = escapeHtml(item.email || '-');
                    const fullNameDisplay = escapeHtml(`${item.name || ''} ${item.surname || ''}`.trim() || '-');
                    const reasonDisplay = escapeHtml(item.deletedReason || '-');
                    const actorLabel = item.deletedBy === 'ADMIN' ? 'Yönetici' : 'Kullanıcı';

                    let statusBadge = '<span class="badge" style="background:#7f1d1d; color:#fff; padding:4px 8px; border-radius:4px; font-weight:700;">Silindi</span>';
                    if (item.status === 'PENDING_DELETION' && item.recoverable) {
                        statusBadge = '<span class="badge" style="background:#d97706; color:#fff; padding:4px 8px; border-radius:4px; font-weight:700;">Kurtarılabilir (3 Gün)</span>';
                    } else if (item.status === 'RESTORED') {
                        statusBadge = '<span class="badge" style="background:var(--primary-color); color:#fff; padding:4px 8px; border-radius:4px; font-weight:700;">Kurtarıldı</span>';
                    }

                    const canRestore = item.status === 'PENDING_DELETION' || item.status === 'DELETED';
                    const actionHtml = canRestore
                        ? `<button class="action-btn-premium btn-unban" onclick="restoreDeletedUser('${item.userId}', '${nicknameDisplay.replace(/'/g, "\\'")}')" title="Hesabı Geri Yükle"><i class="fas fa-rotate-left"></i></button>`
                        : '<span style="color:#888; font-size:0.8rem;">Aktif</span>';

                    tr.innerHTML = `
                        <td style="font-weight: 600;">${nicknameDisplay}</td>
                        <td title="${emailDisplay}">${emailDisplay.length > 25 ? emailDisplay.substring(0, 25) + '...' : emailDisplay}</td>
                        <td>${fullNameDisplay}</td>
                        <td>${actorLabel}</td>
                        <td>${formatPanelDate(item.deletedAt)}</td>
                        <td>${formatPanelDate(item.recoveryDeadline)}</td>
                        <td style="max-width: 180px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${reasonDisplay}">${reasonDisplay}</td>
                        <td>${statusBadge}</td>
                        <td>${actionHtml}</td>
                    `;
                    tbody.appendChild(tr);
                });
            })
            .catch(err => console.error("Deleted users fetch error:", err));
    }

    window.restoreDeletedUser = function (userId, nickname) {
        if (!confirm(`"${nickname}" hesabını silinen hesaplardan geri yüklemek istediğinize emin misiniz?`)) {
            return;
        }
        const formData = new URLSearchParams();
        formData.append('userId', userId);
        fetch('/admin/restore-user', {
            method: 'POST',
            body: formData
        }).then(async res => {
            const data = await res.json().catch(() => ({}));
            if (res.ok && data.success) {
                alert(data.message || "Hesap geri yüklendi.");
                fetchUsers();
            } else {
                alert("Hata: " + (data.message || res.statusText));
            }
        });
    };

    const tabActiveUsersBtn = document.getElementById('tabActiveUsers');
    const tabDeletedUsersBtn = document.getElementById('tabDeletedUsers');
    const activeUserTableContainer = document.getElementById('activeUserTableContainer');
    const deletedUserTableContainer = document.getElementById('deletedUserTableContainer');
    if (tabActiveUsersBtn && tabDeletedUsersBtn && activeUserTableContainer && deletedUserTableContainer) {
        tabActiveUsersBtn.addEventListener('click', () => {
            activeUserTableContainer.style.display = '';
            deletedUserTableContainer.style.display = 'none';
            tabActiveUsersBtn.classList.add('btn-primary');
            tabDeletedUsersBtn.classList.remove('btn-primary');
        });
        tabDeletedUsersBtn.addEventListener('click', () => {
            activeUserTableContainer.style.display = 'none';
            deletedUserTableContainer.style.display = '';
            tabDeletedUsersBtn.classList.add('btn-primary');
            tabActiveUsersBtn.classList.remove('btn-primary');
            fetchDeletedUsers();
        });
    }

    window.updateUserRoleUnified = function (userId, role, _optionElement) {
        if (!confirm(`Kullanıcı rolünü "${role}" olarak güncellemek istediğinize emin misiniz?`)) {
            return;
        }

        const formData = new URLSearchParams();
        formData.append('userId', userId);
        formData.append('role', role);

        fetch('/admin/update-role', {
            method: 'POST',
            body: formData
        }).then(res => {
            if (res.ok) {
                alert("Rol başarıyla güncellendi.");
                fetchUsers();
            } else {
                res.text().then(msg => alert("Hata: " + msg));
            }
        });
    };

    // Compact Role Selector Logic
    window.toggleRoleDropdown = function (element) {
        const parent = element.parentElement;
        const isActive = parent.classList.contains('active');

        // Close all other dropdowns
        document.querySelectorAll('.premium-role-select').forEach(el => el.classList.remove('active'));
        if (typeof window.closeAdminStatusDropdown === 'function') {
            window.closeAdminStatusDropdown();
        }

        if (!isActive) {
            parent.classList.add('active');
        }
    };

    // Global listener to close dropdowns when clicking outside or scrolling
    document.addEventListener('click', function (e) {
        if (!e.target.closest('#adminStatusFloatingDropdown') && !e.target.closest('.premium-status-select')) {
            if (typeof window.closeAdminStatusDropdown === 'function') {
                window.closeAdminStatusDropdown();
            }
        }
        if (!e.target.closest('.premium-role-select')) {
            document.querySelectorAll('.premium-role-select').forEach(el => el.classList.remove('active'));
        }
    });

    window.addEventListener('scroll', function () {
        if (typeof window.closeAdminStatusDropdown === 'function') {
            window.closeAdminStatusDropdown();
        }
        document.querySelectorAll('.premium-role-select.active').forEach(el => el.classList.remove('active'));
    }, true);

    window.toggleUserBan = function (userId, ban, reason) {
        const formData = new URLSearchParams();
        formData.append('userId', userId);
        formData.append('ban', ban);
        formData.append('reason', reason);

        fetch('/admin/ban-user', {
            method: 'POST',
            body: formData
        }).then(res => {
            if (res.ok) {
                alert(ban ? "Kullanıcı yasaklandı." : "Kullanıcının yasağı kaldırıldı.");
                if (banModal) banModal.classList.remove('active');
                fetchUsers();
            } else {
                res.text().then(msg => alert("Hata: " + msg));
            }
        });
    };

    window.deleteUser = function (userId, nickname) {
        if (!confirm(`"${nickname}" isimli kullanıcıyı silinen hesaplar arşivine taşımak istediğinize emin misiniz? Hesap veritabanından kalıcı olarak silinmeyecektir.`)) {
            return;
        }

        fetch(`/admin/delete-user?userId=${userId}`, {
            method: 'DELETE'
        }).then(res => {
            if (res.ok) {
                alert("Kullanıcı silinen hesaplar arşivine taşındı.");
                fetchUsers();
            } else {
                res.text().then(msg => alert("Hata: " + msg));
            }
        });
    };

    /* ===========================================================
       YORUM YÖNETİMİ (COMMENT MODERATION)
       =========================================================== */
    const commentsTableBody = document.querySelector('#commentsTable tbody');
    const refreshCommentsBtn = document.getElementById('refreshCommentsBtn');
    const runAiModerationBtn = document.getElementById('runAiModerationBtn');
    const commentReasonFilterContainer = document.getElementById('commentReasonFilters');
    let currentCommentTab = 'pending';
    let currentCommentReasonFilter = 'ALL';
    let cachedPendingComments = [];

    const commentFilterRadios = document.querySelectorAll('input[name="commentModerationFilter"]');
    if (commentFilterRadios) {
        commentFilterRadios.forEach(radio => {
            radio.addEventListener('change', function () {
                currentCommentTab = this.value;
                if (commentReasonFilterContainer) {
                    commentReasonFilterContainer.style.display = currentCommentTab === 'pending' ? 'flex' : 'none';
                }
                if (currentCommentTab === 'pending') {
                    fetchPendingComments();
                } else {
                    fetchApprovedComments();
                }
            });
        });
    }

    if (commentReasonFilterContainer) {
        commentReasonFilterContainer.querySelectorAll('.cm-filter-pill').forEach(pill => {
            pill.addEventListener('click', () => {
                commentReasonFilterContainer.querySelectorAll('.cm-filter-pill').forEach(p => p.classList.remove('active'));
                pill.classList.add('active');
                currentCommentReasonFilter = pill.dataset.reason || 'ALL';
                renderPendingCommentsList();
            });
        });
    }

    if (runAiModerationBtn) {
        runAiModerationBtn.addEventListener('click', async () => {
            const origHtml = runAiModerationBtn.innerHTML;
            runAiModerationBtn.disabled = true;
            runAiModerationBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Taranıyor...';
            try {
                const res = await fetch('/admin/comment-moderation/run-batch', { method: 'POST' });
                const data = await res.json();
                if (!res.ok || !data.success) {
                    alert(data.message || 'AI taraması başlatılamadı.');
                }
                fetchPendingComments();
            } catch (err) {
                alert('AI taraması sırasında hata: ' + err.message);
            } finally {
                runAiModerationBtn.disabled = false;
                runAiModerationBtn.innerHTML = origHtml;
            }
        });
    }

    if (refreshCommentsBtn) {
        refreshCommentsBtn.addEventListener('click', () => {
            if (currentCommentTab === 'pending') fetchPendingComments();
            else fetchApprovedComments();
        });
    }

    // Navigasyon değiştiğinde Comments sekmesine tıklanırsa verileri çek
    document.querySelectorAll('.nav-link').forEach(link => {
        link.addEventListener('click', function () {
            if (this.getAttribute('data-section') === 'comments-section') {
                currentCommentTab = 'pending';
                if (commentReasonFilterContainer) commentReasonFilterContainer.style.display = 'flex';
                fetchPendingComments();
                const pendingRadio = document.getElementById('commentFilterPending');
                if (pendingRadio) pendingRadio.checked = true;
            }
        });
    });

    function formatModerationBadge(comment, mode) {
        const reason = (comment.moderationReason || '').toUpperCase();
        const conf = typeof comment.moderationConfidence === 'number'
            ? ` %${Math.round(comment.moderationConfidence * 100)}`
            : '';
        const noteHtml = comment.aiNote
            ? `<span class="cm-ai-note">${escapeHtml(comment.aiNote)}</span>`
            : '';

        const metaMap = {
            'ADMIN_INQUIRY': { cls: 'cm-reason-admin', icon: 'fa-headset', label: 'Admin Sorusu' },
            'PROFANITY_OR_TOXIC': { cls: 'cm-reason-toxic', icon: 'fa-shield-virus', label: 'Küfür / Hakaret' },
            'SPAM_OR_AD': { cls: 'cm-reason-spam', icon: 'fa-ban', label: 'Spam / Reklam' },
            'UNMARKED_SPOILER': { cls: 'cm-reason-spoiler', icon: 'fa-eye-slash', label: 'İşaretsiz Spoiler' },
            'LOW_CONFIDENCE': { cls: 'cm-reason-warn', icon: 'fa-balance-scale', label: 'Düşük Güven' },
            'FAIL_SAFE': { cls: 'cm-reason-warn', icon: 'fa-exclamation-triangle', label: 'Fail-Safe' },
            'ANALYZING': { cls: 'cm-reason-analyzing', icon: 'fa-robot', label: 'AI İnceliyor' },
            'TRUSTED_STAFF': { cls: 'cm-reason-ok', icon: 'fa-user-shield', label: 'Yetkili Hesap' },
            'NORMAL': { cls: 'cm-reason-ok', icon: 'fa-robot', label: 'AI Otomatik Onay' }
        };

        const info = metaMap[reason] || (mode === 'pending'
            ? { cls: 'cm-reason-warn', icon: 'fa-clock', label: 'Onay Bekliyor' }
            : { cls: 'cm-reason-ok', icon: 'fa-check-circle', label: 'Onaylı' });

        return `
            <div class="cm-mod-wrap">
                <span class="cm-reason-badge ${info.cls}">
                    <i class="fas ${info.icon}"></i> ${info.label}${conf}
                </span>
                ${noteHtml}
            </div>
        `;
    }

    function showCommentNotice(message, isError = false) {
        const box = document.getElementById('commentModerationNotice');
        if (!box) return;
        box.className = 'cm-notice' + (isError ? ' error' : '');
        box.innerHTML = `<i class="fas ${isError ? 'fa-exclamation-circle' : 'fa-check-circle'}"></i><span>${escapeHtml(message)}</span>`;
        box.style.display = 'flex';
        clearTimeout(box._hideTimer);
        box._hideTimer = setTimeout(() => {
            box.style.display = 'none';
        }, 5500);
    }

    function buildCommentRow(comment, mode) {
        const tr = document.createElement('tr');
        tr.dataset.commentId = comment.id;
        tr.dataset.nickname = comment.nickname || 'Kullanıcı';
        tr.dataset.mode = mode;
        const dateStr = new Date(comment.date).toLocaleString('tr-TR');
        const isOrphan = Boolean(comment.orphan);
        let contentLink = '-';
        if (isOrphan) {
            const snap = comment.contentTitleSnapshot ? escapeHtml(comment.contentTitleSnapshot) : 'Silinmiş İçerik';
            const shortId = escapeHtml(String(comment.contentId || '').slice(0, 8));
            contentLink = `<div style="display:flex;flex-direction:column;gap:4px;">
                <span class="badge" style="background:rgba(245,158,11,0.18);color:#fcd34d;border:1px solid rgba(245,158,11,0.45);width:fit-content;font-size:0.72rem;padding:2px 7px;border-radius:6px;">
                    <i class="fas fa-unlink"></i> ${snap}
                </span>
                <span style="font-size:0.72rem;color:rgba(255,255,255,0.45);font-family:monospace;">ID: ${shortId}…</span>
                <div style="display:flex;gap:4px;flex-wrap:wrap;margin-top:2px;">
                    <button type="button" class="btn btn-sm btn-secondary cm-reassign-btn" style="padding:2px 7px;font-size:0.72rem;" title="Bu ID'deki tüm yorumları başka içeriğe bağla"><i class="fas fa-link"></i> Bağla</button>
                    <button type="button" class="btn btn-sm btn-danger cm-orphan-del-btn" style="padding:2px 7px;font-size:0.72rem;" title="Bu silinmiş içeriğe ait tüm yetim yorumları sil"><i class="fas fa-trash"></i> Grubu Sil</button>
                </div>
            </div>`;
        } else {
            const contentName = escapeHtml(comment.contentName || comment.contentId || 'İçerik');
            const targetLink = comment.contentSlug || comment.contentId;
            contentLink = `<div style="display:flex;flex-direction:column;gap:4px;">
                ${targetLink ? `<a href="/${escapeHtml(targetLink)}" target="_blank" style="color: var(--primary); font-weight: 500;">${contentName}</a>` : '-'}
                <button type="button" class="btn btn-sm btn-secondary cm-reassign-btn" style="padding:2px 7px;font-size:0.7rem;width:fit-content;" title="Bu yorumu başka film veya dizi bölümüne taşı"><i class="fas fa-link"></i> Taşı / Bölüm Seç</button>
            </div>`;
        }
        const safeNickname = escapeHtml(comment.nickname || 'Kullanıcı');
        const safeText = escapeHtml(comment.comment || '');

        const actionBtns = mode === 'pending'
            ? `<div class="cm-actions">
                   <button class="btn btn-sm btn-success" onclick="approveComment('${comment.id}')" title="Onayla"><i class="fas fa-check"></i></button>
                   <button class="btn btn-sm btn-primary" onclick="toggleCommentReplyBox('${comment.id}')" title="Onayla ve Yanıtla"><i class="fas fa-reply"></i> Yanıtla</button>
                   <button class="btn btn-sm btn-danger" onclick="rejectComment('${comment.id}')" title="Reddet/Sil"><i class="fas fa-times"></i></button>
               </div>`
            : `<div class="cm-actions">
                   <button class="btn btn-sm btn-primary" onclick="toggleCommentReplyBox('${comment.id}')" title="Yanıtla"><i class="fas fa-reply"></i> Yanıtla</button>
                   <button class="btn btn-sm btn-danger" onclick="rejectComment('${comment.id}')" title="Sil"><i class="fas fa-trash-alt"></i> Sil</button>
               </div>`;

        const statusBadge = formatModerationBadge(comment, mode);

        tr.innerHTML = `
            <td>
                <div style="display: flex; align-items: center; gap: 10px;">
                    <span style="font-weight: 600;">${safeNickname}</span>
                </div>
            </td>
            <td>
                <div style="max-width: 300px; white-space: pre-wrap;">${safeText}</div>
                ${comment.spoiler ? '<span class="badge badge-warning" style="font-size: 0.7em;">SPOILER</span>' : ''}
            </td>
            <td>${contentLink}</td>
            <td>${dateStr}</td>
            <td>${statusBadge}</td>
            <td>${actionBtns}</td>
        `;
        if (comment.contentId) {
            tr.querySelector('.cm-reassign-btn')?.addEventListener('click', () => window.reassignOrphanGroup(comment.contentId, comment.id, isOrphan));
            if (isOrphan) {
                tr.querySelector('.cm-orphan-del-btn')?.addEventListener('click', () => window.deleteOrphanGroup(comment.contentId));
            }
        }
        return tr;
    }

    let onlyOrphanComments = false;
    let cachedApprovedComments = [];

    let activeReassignFromId = null;
    let activeReassignCommentId = null;
    let reassignSearchTimer = null;

    function closeReassignModal() {
        const modal = document.getElementById('reassignCommentModal');
        if (modal) modal.style.display = 'none';
        activeReassignFromId = null;
        activeReassignCommentId = null;
    }

    function executeReassign(toContentId, label) {
        if (!activeReassignFromId && !activeReassignCommentId) return;
        const scope = document.querySelector('input[name="reassignScope"]:checked')?.value || 'group';
        const isSingle = scope === 'single' && activeReassignCommentId;
        const confirmText = isSingle
            ? `Bu yorum "${label}" içeriğine taşınsın mı?`
            : `Bu içerikteki TÜM yorumlar "${label}" içeriğine taşınsın mı?`;
        if (!confirm(confirmText)) return;

        const qs = isSingle
            ? `commentId=${encodeURIComponent(activeReassignCommentId)}&toContentId=${encodeURIComponent(toContentId)}`
            : `fromContentId=${encodeURIComponent(activeReassignFromId)}&toContentId=${encodeURIComponent(toContentId)}`;
        fetch(`/admin/comment-moderation/reassign?${qs}`, { method: 'POST' })
            .then(async res => {
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || 'Taşıma başarısız');
                showCommentNotice(`${data.moved || 0} yorum "${label}" içeriğine bağlandı.`);
                closeReassignModal();
                if (currentCommentTab === 'pending') fetchPendingComments();
                else fetchApprovedComments();
            })
            .catch(err => showCommentNotice(err.message || 'Taşıma hatası', true));
    }

    function loadSeriesEpisodesForReassign(seriesItem, listEl) {
        listEl.innerHTML = `<div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:8px;">
                <button type="button" class="btn btn-sm btn-secondary" id="reassignBackBtn"><i class="fas fa-arrow-left"></i> Geri</button>
                <span style="font-weight:600;color:#fff;">${escapeHtml(seriesItem.title || '')} — Bölüm Seç</span>
            </div>
            <div style="text-align:center;padding:18px;color:rgba(255,255,255,0.6);"><i class="fas fa-spinner fa-spin"></i> Bölümler yükleniyor...</div>`;
        listEl.querySelector('#reassignBackBtn')?.addEventListener('click', loadReassignTargets);

        fetch(`/admin/episodes-by-series?seriesId=${encodeURIComponent(seriesItem.id)}`)
            .then(res => res.json())
            .then(episodes => {
                const wrap = document.createElement('div');
                wrap.style.cssText = 'display:flex;flex-direction:column;gap:8px;';
                if (!Array.isArray(episodes) || episodes.length === 0) {
                    wrap.innerHTML = '<div style="text-align:center;padding:14px;color:rgba(255,255,255,0.55);">Bu dizide henüz bölüm bulunmuyor.</div>';
                } else {
                    episodes.sort((a, b) => ((a.seasonNumber || a.season || 1) - (b.seasonNumber || b.season || 1)) || ((a.episodeNumber || a.episode || 1) - (b.episodeNumber || b.episode || 1)));
                    episodes.forEach(ep => {
                        const sNum = ep.seasonNumber || ep.season || 1;
                        const eNum = ep.episodeNumber || ep.episode || 1;
                        const epLabel = `${seriesItem.title} • S${sNum}E${eNum}`;
                        const epRow = document.createElement('div');
                        epRow.style.cssText = 'display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 12px;border-radius:10px;background:rgba(34,197,94,0.08);border:1px solid rgba(34,197,94,0.28);';
                        epRow.innerHTML = `
                            <div style="color:#fff;font-weight:600;">${escapeHtml(`${sNum}. Sezon ${eNum}. Bölüm`)}</div>
                            <button type="button" class="btn btn-sm btn-primary"><i class="fas fa-link"></i> Bu Bölüme Bağla</button>
                        `;
                        epRow.querySelector('button')?.addEventListener('click', () => executeReassign(ep.id, epLabel));
                        wrap.appendChild(epRow);
                    });
                }
                const header = listEl.firstElementChild;
                listEl.innerHTML = '';
                if (header) listEl.appendChild(header);
                listEl.appendChild(wrap);
            })
            .catch(() => {
                listEl.innerHTML += '<div style="text-align:center;padding:14px;color:#fca5a5;">Bölümler yüklenemedi.</div>';
            });
    }

    function loadReassignTargets() {
        const listEl = document.getElementById('reassignResultsList');
        const q = (document.getElementById('reassignSearchInput')?.value || '').trim();
        const type = document.getElementById('reassignTypeFilter')?.value || 'all';
        if (!listEl) return;
        listEl.innerHTML = '<div style="text-align:center;padding:18px;color:rgba(255,255,255,0.6);"><i class="fas fa-spinner fa-spin"></i> Aranıyor...</div>';
        fetch(`/admin/comment-moderation/search-targets?q=${encodeURIComponent(q)}&type=${encodeURIComponent(type)}`)
            .then(res => res.json())
            .then(items => {
                if (!Array.isArray(items) || items.length === 0) {
                    listEl.innerHTML = '<div style="text-align:center;padding:18px;color:rgba(255,255,255,0.5);">Eşleşen içerik bulunamadı.</div>';
                    return;
                }
                const typeLabels = { series: 'DİZİ', movie: 'FİLM', episode: 'BÖLÜM' };
                const typeColors = {
                    series: 'rgba(59,130,246,0.22);color:#93c5fd;border-color:rgba(59,130,246,0.45)',
                    movie: 'rgba(236,72,153,0.22);color:#f9a8d4;border-color:rgba(236,72,153,0.45)',
                    episode: 'rgba(34,197,94,0.2);color:#86efac;border-color:rgba(34,197,94,0.4)'
                };
                listEl.innerHTML = '';
                items.forEach(item => {
                    const row = document.createElement('div');
                    row.style.cssText = 'display:flex;align-items:center;justify-content:space-between;gap:10px;padding:10px 12px;border-radius:10px;background:rgba(255,255,255,0.04);border:1px solid rgba(255,255,255,0.08);';
                    const tKey = String(item.type || 'series').toLowerCase();
                    const tBadge = typeLabels[tKey] || tKey.toUpperCase();
                    const tStyle = typeColors[tKey] || typeColors.series;
                    const isSeries = tKey === 'series';
                    const epCount = Number(item.episodeCount || 0);
                    const sub = isSeries
                        ? `${epCount} bölüm` + (item.subtitle ? ` • ${item.subtitle}` : '')
                        : (item.subtitle && item.subtitle !== 'Bölüm' ? item.subtitle : '');
                    row.innerHTML = `
                        <div style="min-width:0;flex:1;">
                            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
                                <span style="font-size:0.68rem;font-weight:700;padding:2px 6px;border-radius:5px;border:1px solid;background:${tStyle};">${tBadge}</span>
                                <span style="font-weight:600;color:#fff;word-break:break-word;">${escapeHtml(item.title || '')}</span>
                            </div>
                            ${sub ? `<div style="font-size:0.76rem;color:rgba(255,255,255,0.5);margin-top:2px;">${escapeHtml(sub)}</div>` : ''}
                        </div>
                        <button type="button" class="btn btn-sm ${isSeries ? 'btn-secondary' : 'btn-primary'}" style="flex-shrink:0;">
                            <i class="fas ${isSeries ? 'fa-list-ol' : 'fa-link'}"></i> ${isSeries ? 'Bölüm Seç' : 'Bağla'}
                        </button>
                    `;
                    row.querySelector('button')?.addEventListener('click', () => {
                        if (isSeries) {
                            loadSeriesEpisodesForReassign(item, listEl);
                        } else {
                            executeReassign(item.id, item.title);
                        }
                    });
                    listEl.appendChild(row);
                });
            })
            .catch(() => {
                listEl.innerHTML = '<div style="text-align:center;padding:18px;color:#fca5a5;">Arama sırasında hata oluştu.</div>';
            });
    }

    document.getElementById('closeReassignModalBtn')?.addEventListener('click', closeReassignModal);
    document.getElementById('reassignCommentModal')?.addEventListener('click', (e) => {
        if (e.target.id === 'reassignCommentModal') closeReassignModal();
    });
    document.getElementById('reassignSearchInput')?.addEventListener('input', () => {
        clearTimeout(reassignSearchTimer);
        reassignSearchTimer = setTimeout(loadReassignTargets, 250);
    });
    document.getElementById('reassignTypeFilter')?.addEventListener('change', loadReassignTargets);

    window.reassignOrphanGroup = function (fromContentId, commentId = null, isOrphan = true) {
        activeReassignFromId = fromContentId;
        activeReassignCommentId = commentId;
        const modal = document.getElementById('reassignCommentModal');
        const meta = document.getElementById('reassignModalMeta');
        const input = document.getElementById('reassignSearchInput');
        if (!modal) return;
        const countAll = [...cachedPendingComments, ...cachedApprovedComments]
            .filter(c => c.contentId === fromContentId).length;
        const groupRadio = document.querySelector('input[name="reassignScope"][value="group"]');
        const singleRadio = document.querySelector('input[name="reassignScope"][value="single"]');
        if (isOrphan || !commentId) {
            if (groupRadio) groupRadio.checked = true;
        } else if (singleRadio) {
            singleRadio.checked = false;
            if (groupRadio) groupRadio.checked = true;
        }
        if (meta) {
            meta.innerHTML = `Kaynak ID: <code>${escapeHtml(fromContentId)}</code>${countAll ? ` &bull; Bu listede <strong>${countAll}</strong> yorum var` : ''}`;
        }
        if (input) input.value = '';
        modal.style.display = 'flex';
        setTimeout(() => input?.focus(), 60);
        loadReassignTargets();
    };

    window.deleteOrphanGroup = function (contentId) {
        if (!confirm(`Bu silinmiş içerik ID'sine (${contentId}) bağlı TÜM yetim yorumlar kalıcı olarak silinecek. Emin misiniz?`)) return;
        fetch(`/admin/comment-moderation/orphan-group?contentId=${encodeURIComponent(contentId)}`, { method: 'DELETE' })
            .then(async res => {
                const data = await res.json().catch(() => ({}));
                if (!res.ok) throw new Error(data.message || 'Silme başarısız');
                showCommentNotice(`${data.deleted || 0} yetim yorum silindi.`);
                if (currentCommentTab === 'pending') fetchPendingComments();
                else fetchApprovedComments();
            })
            .catch(err => showCommentNotice(err.message || 'Silme hatası', true));
    };

    window.toggleCommentReplyBox = function (commentId) {
        if (!commentsTableBody) return;
        const existing = commentsTableBody.querySelector(`.cm-reply-row[data-reply-for="${commentId}"]`);
        commentsTableBody.querySelectorAll('.cm-reply-row').forEach(el => el.remove());
        if (existing) return;

        const targetRow = commentsTableBody.querySelector(`tr[data-comment-id="${commentId}"]`);
        if (!targetRow) return;

        const nickname = targetRow.dataset.nickname || 'Kullanıcı';
        const mode = targetRow.dataset.mode || 'pending';
        const isPending = mode === 'pending';

        const replyRow = document.createElement('tr');
        replyRow.className = 'cm-reply-row';
        replyRow.dataset.replyFor = commentId;
        replyRow.innerHTML = `
            <td colspan="6">
                <div class="cm-reply-box">
                    <div class="cm-reply-header">
                        <span class="cm-reply-target">
                            <i class="fas fa-reply"></i>
                            @${escapeHtml(nickname)} yorumuna yanıt
                        </span>
                        <span class="cm-reply-hint">
                            ${isPending
                                ? 'Gönderildiğinde kullanıcının yorumu da otomatik onaylanır'
                                : 'Yanıt doğrudan yayınlanır ve kullanıcıya bildirim gider'}
                        </span>
                    </div>
                    <textarea class="cm-reply-textarea" rows="3" maxlength="2000" placeholder="Yanıtınızı yazın... (Ctrl+Enter ile gönder)"></textarea>
                    <div class="cm-reply-error" style="display: none;"></div>
                    <div class="cm-reply-footer">
                        <label class="cm-reply-spoiler">
                            <input type="checkbox" class="cm-reply-spoiler-cb"> Spoiler içeriyor
                        </label>
                        <div class="cm-reply-btns">
                            <button type="button" class="btn btn-sm btn-secondary cm-reply-cancel">İptal</button>
                            <button type="button" class="btn btn-sm btn-primary cm-reply-submit">
                                <i class="fas fa-paper-plane"></i> ${isPending ? 'Onayla ve Yanıtla' : 'Yanıtı Gönder'}
                            </button>
                        </div>
                    </div>
                </div>
            </td>
        `;

        targetRow.insertAdjacentElement('afterend', replyRow);

        const textarea = replyRow.querySelector('.cm-reply-textarea');
        const spoilerCb = replyRow.querySelector('.cm-reply-spoiler-cb');
        const errEl = replyRow.querySelector('.cm-reply-error');
        const cancelBtn = replyRow.querySelector('.cm-reply-cancel');
        const submitBtn = replyRow.querySelector('.cm-reply-submit');

        cancelBtn.addEventListener('click', () => replyRow.remove());

        const sendReply = async () => {
            const text = (textarea.value || '').trim();
            if (!text) {
                errEl.textContent = 'Lütfen bir yanıt metni yazın.';
                errEl.style.display = 'block';
                textarea.focus();
                return;
            }
            errEl.style.display = 'none';
            const origHtml = submitBtn.innerHTML;
            submitBtn.disabled = true;
            cancelBtn.disabled = true;
            submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Gönderiliyor...';

            try {
                const res = await fetch('/admin/comment-moderation/reply', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        parentId: commentId,
                        text: text,
                        spoiler: Boolean(spoilerCb && spoilerCb.checked),
                        approveParent: isPending
                    })
                });
                const data = await res.json().catch(() => ({}));
                if (!res.ok || !data.success) {
                    errEl.textContent = data.message || 'Yanıt gönderilemedi.';
                    errEl.style.display = 'block';
                    submitBtn.disabled = false;
                    cancelBtn.disabled = false;
                    submitBtn.innerHTML = origHtml;
                    return;
                }

                replyRow.remove();
                const who = data.replierNickname ? `@${data.replierNickname}` : 'Yetkili';
                showCommentNotice(
                    isPending
                        ? `@${nickname} yorumu onaylandı ve ${who} olarak yanıtlandı (bildirim gönderildi).`
                        : `@${nickname} yorumu ${who} olarak yanıtlandı (bildirim gönderildi).`
                );
                if (currentCommentTab === 'pending') fetchPendingComments();
                else fetchApprovedComments();
            } catch (err) {
                errEl.textContent = 'Bağlantı hatası: ' + err.message;
                errEl.style.display = 'block';
                submitBtn.disabled = false;
                cancelBtn.disabled = false;
                submitBtn.innerHTML = origHtml;
            }
        };

        submitBtn.addEventListener('click', sendReply);
        textarea.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key === 'Enter') {
                e.preventDefault();
                sendReply();
            }
        });
        textarea.focus();
    };

    function renderPendingCommentsList() {
        if (!commentsTableBody) return;
        commentsTableBody.innerHTML = '';
        const allowed = currentCommentReasonFilter === 'ALL'
            ? null
            : currentCommentReasonFilter.split(',');
        const filtered = (allowed
            ? cachedPendingComments.filter(c => allowed.includes((c.moderationReason || '').toUpperCase()))
            : cachedPendingComments).filter(c => !onlyOrphanComments || Boolean(c.orphan));

        if (filtered.length === 0) {
            commentsTableBody.innerHTML = '<tr><td colspan="6" class="text-center">Bu filtreye uygun bekleyen yorum yok.</td></tr>';
            return;
        }
        filtered.forEach(comment => commentsTableBody.appendChild(buildCommentRow(comment, 'pending')));
    }

    function renderApprovedCommentsList() {
        if (!commentsTableBody) return;
        commentsTableBody.innerHTML = '';
        const list = cachedApprovedComments.filter(c => !onlyOrphanComments || Boolean(c.orphan));
        if (list.length === 0) {
            commentsTableBody.innerHTML = `<tr><td colspan="6" class="text-center">${onlyOrphanComments ? 'Yetim onaylanmış yorum bulunamadı.' : 'Henüz onaylanmış yorum yok.'}</td></tr>`;
            return;
        }
        list.forEach(comment => commentsTableBody.appendChild(buildCommentRow(comment, 'approved')));
    }

    function fetchPendingComments() {
        if (!commentsTableBody) return;
        commentsTableBody.innerHTML = '<tr><td colspan="6" class="text-center">Yükleniyor...</td></tr>';

        fetch('/admin/comment-moderation/pending')
            .then(res => res.json())
            .then(comments => {
                cachedPendingComments = Array.isArray(comments) ? comments : [];
                renderPendingCommentsList();
            })
            .catch(err => {
                console.error("Comments fetch error:", err);
                commentsTableBody.innerHTML = '<tr><td colspan="6" class="text-center text-danger">Yorumlar yüklenirken hata oluştu.</td></tr>';
            });
    }

    function fetchApprovedComments() {
        if (!commentsTableBody) return;
        commentsTableBody.innerHTML = '<tr><td colspan="6" class="text-center">Yükleniyor...</td></tr>';

        fetch('/admin/comment-moderation/approved')
            .then(res => res.json())
            .then(comments => {
                cachedApprovedComments = Array.isArray(comments) ? comments : [];
                renderApprovedCommentsList();
            })
            .catch(err => {
                console.error("Approved comments fetch error:", err);
                commentsTableBody.innerHTML = '<tr><td colspan="6" class="text-center text-danger">Yorumlar yüklenirken hata oluştu.</td></tr>';
            });
    }

    document.getElementById('toggleOrphanCommentsBtn')?.addEventListener('click', (e) => {
        onlyOrphanComments = !onlyOrphanComments;
        const btn = e.currentTarget;
        btn.classList.toggle('btn-warning', onlyOrphanComments);
        btn.classList.toggle('btn-secondary', !onlyOrphanComments);
        btn.innerHTML = onlyOrphanComments
            ? '<i class="fas fa-unlink"></i> Tümünü Göster'
            : '<i class="fas fa-unlink"></i> Yetim Yorumlar';
        if (currentCommentTab === 'pending') renderPendingCommentsList();
        else renderApprovedCommentsList();
    });

    window.approveComment = function (id) {
        if (!confirm("Bu yorumu onaylamak istiyor musunuz?")) return;

        fetch(`/admin/comment-moderation/approve?commentId=${id}`, { method: 'POST' })
            .then(res => {
                if (res.ok) {
                    fetchPendingComments();
                } else {
                    res.text().then(msg => alert("Hata: " + msg));
                }
            })
            .catch(err => alert("Hata: " + err));
    };

    window.rejectComment = function (id) {
        if (!confirm("Bu yorumu silmek istediğinize emin misiniz?")) return;

        fetch(`/admin/comment-moderation/reject?commentId=${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) {
                    if (currentCommentTab === 'pending') fetchPendingComments();
                    else fetchApprovedComments();
                } else {
                    res.text().then(msg => alert("Hata: " + msg));
                }
            })
            .catch(err => alert("Hata: " + err));
    };

    /* ===========================================================
       DUYURU YÖNETİMİ
       =========================================================== */
    const announcementForm = document.getElementById('announcementForm');

    if (announcementForm) {
        // Load initial settings
        function loadAnnouncementSettings() {
            fetch('/api/settings/announcement')
                .then(res => res.json())
                .then(data => {
                    document.getElementById('announcementText').value = data.text || '';
                    const isActive = data.active === true;
                    document.getElementById('announcementActive').checked = isActive;
                    updateAnnouncementStatusText(isActive);
                })
                .catch(err => console.error("Duyuru ayarları yüklenemedi:", err));
        }

        // Toggle text update
        document.getElementById('announcementActive').addEventListener('change', function () {
            updateAnnouncementStatusText(this.checked);
        });

        function updateAnnouncementStatusText(isActive) {
            const statusSpan = document.getElementById('announcementStatusText');
            if (statusSpan) {
                statusSpan.textContent = isActive ? 'Aktif' : 'Pasif';
                statusSpan.style.color = isActive ? 'var(--primary)' : 'var(--text-dim)';
            }
        }

        // Handle Form Submit
        announcementForm.addEventListener('submit', function (e) {
            e.preventDefault();

            const text = document.getElementById('announcementText').value;
            const active = document.getElementById('announcementActive').checked;
            const btn = this.querySelector('button[type="submit"]');
            const originalText = btn.innerHTML;

            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> GÜNCELLENİYOR...';
            btn.disabled = true;

            fetch('/admin/settings/announcement', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json'
                },
                body: JSON.stringify({ text, active })
            })
                .then(res => res.json())
                .then(() => {
                    alert("Duyuru ayarları başarıyla güncellendi!");
                })
                .catch(err => {
                    alert("Hata oluştu: " + err);
                })
                .finally(() => {
                    btn.innerHTML = originalText;
                    btn.disabled = false;
                });
        });

        // Load on init
        loadAnnouncementSettings();
    }

    // ===========================================================
    // DIRECT EDIT FROM URL PARAMETERS (Shift+Click support)
    // ===========================================================
    const urlParams = new URLSearchParams(window.location.search);
    const movieEditId = urlParams.get('editMovie');
    const seriesEditId = urlParams.get('editSeries');
    const episodeEditId = urlParams.get('editEpisode');

    if (movieEditId) {
        let attempts = 0;
        const checkMovies = setInterval(() => {
            if (window.currentMovies && window.currentMovies.length > 0) {
                const movie = window.currentMovies.find(m => m.id === movieEditId);
                if (movie) {
                    clearInterval(checkMovies);
                    window.editMovie(movie);
                }
            }
            if (attempts++ > 20) clearInterval(checkMovies);
        }, 500);
    }

    if (seriesEditId) {
        let attempts = 0;
        const checkSeries = setInterval(() => {
            if (window.currentSeries && window.currentSeries.length > 0) {
                const series = window.currentSeries.find(s => s.id === seriesEditId);
                if (series) {
                    clearInterval(checkSeries);
                    window.editSeriesMetadata(series);
                }
            }
            if (attempts++ > 20) clearInterval(checkSeries);
        }, 500);
    }

    if (episodeEditId) {
        fetch(`/api/video/details?id=${episodeEditId}`)
            .then(res => res.json())
            .then(data => {
                if (data.type === 'episode' || data.type === 'SoapOpera') {
                    const epObj = {
                        id: episodeEditId,
                        seriesId: data.seriesId || '',
                        season: data.season,
                        episode: data.episode,
                        name: data.title
                    };
                    window.editEpisode(epObj, null, data.seriesId || '', data.seriesName || data.title || '');
                }
            })
            .catch(err => console.error("Direct episode edit error:", err));
    }

    // --- UPDATE NOTES LOGIC ---
    const updateNoteForm = document.getElementById('updateNoteForm');
    if (updateNoteForm) {
        updateNoteForm.addEventListener('submit', handleUpdateNoteSubmit);
    }

    function fetchUpdateNotes() {
        fetch('/api/updates/all')
            .then(res => res.json())
            .then(notes => {
                const tbody = document.querySelector('#updateNotesTable tbody');
                if (!tbody) return;
                tbody.innerHTML = '';

                if (notes.length === 0) {
                    tbody.innerHTML = `
                        <tr><td colspan="5" style="text-align: center; padding: 30px; color: rgba(255,255,255,0.4);">
                            Henüz güncelleme notu yok.
                        </td></tr>
                    `;
                    return;
                }

                notes.forEach(note => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td style="font-weight: 600; color: #fff;">${note.title}</td>
                        <td style="max-width: 260px; font-size: 13px; color: rgba(255,255,255,0.65); line-height: 1.5; word-break: break-all; word-wrap: break-word; white-space: pre-wrap;">${note.message || ''}</td>
                        <td style="font-size: 12px; color: rgba(255,255,255,0.4);">${new Date(note.createdAt).toLocaleString('tr-TR')}</td>
                        <td>
                            <span style="
                                display: inline-flex;
                                align-items: center;
                                gap: 6px;
                                padding: 5px 12px;
                                border-radius: 20px;
                                font-size: 12px;
                                font-weight: 600;
                                background: ${note.active ? 'rgba(var(--primary-rgb), 0.12)' : 'rgba(255,255,255,0.05)'};
                                color: ${note.active ? 'var(--primary-color)' : 'rgba(255,255,255,0.4)'};
                                ${note.active ? 'border: 1px solid rgba(var(--primary-rgb), 0.3);' : 'border: 1px solid rgba(255,255,255,0.1);'}
                            ">
                                <i class="fas ${note.active ? 'fa-circle-check' : 'fa-circle-xmark'}" style="font-size: 10px;"></i>
                                ${note.active ? 'Aktif' : 'Pasif'}
                            </span>
                        </td>
                        <td>
                            <div style="display: flex; gap: 8px; align-items: center;">
                                <button onclick="window.toggleUpdateNote('${note.id}', ${!note.active})" style="
                                    display: inline-flex;
                                    align-items: center;
                                    gap: 7px;
                                    padding: 7px 14px;
                                    border-radius: 10px;
                                    ${note.active ? 'border: 1px solid rgba(255, 180, 0, 0.3);' : 'border: 1px solid rgba(var(--primary-rgb), 0.3);'}
                                    background: ${note.active ? 'rgba(255, 180, 0, 0.08)' : 'rgba(var(--primary-rgb), 0.08)'};
                                    color: ${note.active ? '#f5a623' : 'var(--primary-color)'};
                                    cursor: pointer;
                                    font-size: 12px;
                                    font-weight: 600;
                                    font-family: inherit;
                                    transition: all 0.2s ease;
                                " onmouseover="this.style.transform='translateY(-1px)'; this.style.boxShadow='0 4px 12px ${note.active ? 'rgba(255,180,0,0.2)' : 'rgba(var(--primary-rgb), 0.2)'}'"
                                   onmouseout="this.style.transform='translateY(0)'; this.style.boxShadow='none'">
                                    <i class="fas ${note.active ? 'fa-eye-slash' : 'fa-eye'}" style="font-size: 11px;"></i>
                                    ${note.active ? 'Pasif Yap' : 'Aktif Yap'}
                                </button>
                                <button onclick="window.deleteUpdateNote('${note.id}')" style="
                                    display: inline-flex;
                                    align-items: center;
                                    gap: 7px;
                                    padding: 7px 14px;
                                    border-radius: 10px;
                                    border: 1px solid rgba(233, 30, 99, 0.3);
                                    background: rgba(233, 30, 99, 0.08);
                                    color: #e91e63;
                                    cursor: pointer;
                                    font-size: 12px;
                                    font-weight: 600;
                                    font-family: inherit;
                                    transition: all 0.2s ease;
                                " onmouseover="this.style.transform='translateY(-1px)'; this.style.boxShadow='0 4px 12px rgba(233,30,99,0.2)'"
                                   onmouseout="this.style.transform='translateY(0)'; this.style.boxShadow='none'">
                                    <i class="fas fa-trash-alt" style="font-size: 11px;"></i>
                                    Sil
                                </button>
                            </div>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });
            })
            .catch(err => console.error("Update notes fetch error:", err));
    }

    function handleUpdateNoteSubmit(e) {
        e.preventDefault();
        const title = document.getElementById('updateNoteTitle').value;
        const message = document.getElementById('updateNoteMessage').value;
        const btn = e.target.querySelector('button[type="submit"]');

        btn.disabled = true;
        btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> EKLEYİOR...';

        fetch('/api/updates/admin/add', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ title, message })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    document.getElementById('updateNoteTitle').value = '';
                    document.getElementById('updateNoteMessage').value = '';
                    fetchUpdateNotes();
                    btn.innerHTML = '<i class="fas fa-check"></i> BAŞARILI';
                    setTimeout(() => {
                        btn.innerHTML = '<i class="fas fa-plus"></i> GÜNCELLEME EKLE';
                        btn.disabled = false;
                    }, 2000);
                } else {
                    alert(data.message || "Hata oluştu.");
                    btn.disabled = false;
                    btn.innerHTML = '<i class="fas fa-plus"></i> GÜNCELLEME EKLE';
                }
            })
            .catch(err => {
                console.error("Add update note error:", err);
                btn.disabled = false;
                btn.innerHTML = '<i class="fas fa-plus"></i> GÜNCELLEME EKLE';
            });
    }

    window.toggleUpdateNote = function (id, active) {
        fetch('/api/updates/admin/toggle', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ id, active })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) fetchUpdateNotes();
            })
            .catch(err => console.error("Toggle update note error:", err));
    };

    window.deleteUpdateNote = function (id) {
        if (!confirm('Bu güncelleme notunu silmek istediğinize emin misiniz?')) return;

        fetch('/api/updates/admin/delete', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ id })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) fetchUpdateNotes();
                else alert(data.message || 'Silme işlemi başarısız.');
            })
            .catch(err => console.error("Delete update note error:", err));
    };

    /* ===========================================================
       GERİ BİLDİRİMLER (FEEDBACK)
       =========================================================== */

    let allFeedbacks = [];

    function fetchFeedbacks() {
        const tbody = document.getElementById('feedbackTableBody');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:rgba(255,255,255,0.4);">Yükleniyor...</td></tr>';

        fetch('/admin/feedbacks')
            .then(res => res.json())
            .then(feedbacks => {
                allFeedbacks = feedbacks;
                const countEl = document.getElementById('feedbackCount');
                if (countEl) countEl.textContent = `Toplam: ${feedbacks.length} geri bildirim`;
                renderFeedbacks(feedbacks);
            })
            .catch(err => {
                console.error('Feedback fetch error:', err);
                tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; color:#e74c3c;">Yüklenirken hata oluştu.</td></tr>';
            });
    }

    function renderFeedbacks(feedbacks) {
        const tbody = document.getElementById('feedbackTableBody');
        if (!tbody) return;
        tbody.innerHTML = '';

        if (feedbacks.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; padding:30px; color:rgba(255,255,255,0.35);">Henüz geri bildirim yok.</td></tr>';
            return;
        }

        feedbacks.forEach(fb => {
            const tr = document.createElement('tr');
            const date = fb.CreatedAt ? new Date(fb.CreatedAt).toLocaleString('tr-TR') : '-';
            const fullMessage = (fb.Message || '');

            tr.innerHTML = `
                <td>
                    <div style="font-weight:600; color:#fff;">${fb.nickname || '-'}</div>
                    <div style="font-size:0.78rem; color:rgba(255,255,255,0.4); margin-top:2px;">${fb.email || ''}</div>
                </td>
                <td style="font-weight:500; color:rgba(255,255,255,0.85);">${fb.Subject || '-'}</td>
                <td style="font-size:0.88rem; color:rgba(255,255,255,0.65); max-width:320px; line-height:1.5; white-space:pre-wrap; word-break: break-all; word-wrap: break-word;">${fullMessage}</td>
                <td style="font-size:0.82rem; color:rgba(255,255,255,0.4); white-space:nowrap;">${date}</td>
                <td>
                    <button class="btn btn-sm btn-danger" onclick="window.deleteFeedback('${fb.ID}')" title="Sil"
                        style="padding:6px 12px; border-radius:8px; font-size:12px;">
                        <i class="fas fa-trash-alt"></i>
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });
    }

    window.deleteFeedback = function (id) {
        if (!confirm('Bu geri bildirimi silmek istediğinize emin misiniz?')) return;
        fetch(`/admin/delete-feedback?id=${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) fetchFeedbacks();
                else res.text().then(msg => alert('Hata: ' + msg));
            })
            .catch(err => alert('Hata: ' + err));
    };

    // Live search on feedback table
    const feedbackSearchInput = document.getElementById('feedbackSearch');
    if (feedbackSearchInput) {
        feedbackSearchInput.addEventListener('input', function () {
            const q = this.value.toLowerCase().trim();
            if (!q) {
                renderFeedbacks(allFeedbacks);
                return;
            }
            const filtered = allFeedbacks.filter(fb =>
                (fb.nickname || '').toLowerCase().includes(q) ||
                (fb.Subject || '').toLowerCase().includes(q) ||
                (fb.Message || '').toLowerCase().includes(q)
            );
            renderFeedbacks(filtered);
        });
    }

    const refreshFeedbackBtn = document.getElementById('refreshFeedbackBtn');
    if (refreshFeedbackBtn) {
        refreshFeedbackBtn.addEventListener('click', fetchFeedbacks);
    }

    // Load feedbacks when nav link is clicked
    document.querySelectorAll('.nav-link').forEach(link => {
        if (link.getAttribute('data-section') === 'feedback-section') {
            link.addEventListener('click', fetchFeedbacks);
        }
    });

    // Also load on init if already on that section from URL hash
    if (window.location.hash === '#feedback-section') {
        fetchFeedbacks();
    }

    
    /* ===========================================================
       İÇERİK İSTEKLERİ (CONTENT REQUESTS)
       =========================================================== */
    let allContentRequests = [];

    window.fetchAdminContentRequests = function () {
        const tbody = document.getElementById('contentRequestsTableBody');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color:rgba(255,255,255,0.4); padding:30px;">Yükleniyor...</td></tr>';

        const typeFilter = document.querySelector('input[name="crTypeFilter"]:checked')?.value || 'all';
        const statusFilter = document.querySelector('input[name="crStatusFilter"]:checked')?.value || 'all';
        const searchVal = document.getElementById('contentRequestsSearch')?.value?.trim() || '';

        const url = `/admin/content-requests?type=${encodeURIComponent(typeFilter)}&status=${encodeURIComponent(statusFilter)}&search=${encodeURIComponent(searchVal)}&size=100`;

        fetch(url)
            .then(res => res.json())
            .then(data => {
                allContentRequests = data.items || [];
                const countEl = document.getElementById('contentRequestsCount');
                if (countEl) countEl.textContent = `Toplam: ${data.total || allContentRequests.length} istek`;
                renderAdminContentRequests(allContentRequests);
            })
            .catch(err => {
                console.error('Content requests fetch error:', err);
                tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color:#e74c3c; padding:30px;">İstekler yüklenirken hata oluştu.</td></tr>';
            });
    };

    function renderAdminContentRequests(items) {
        const tbody = document.getElementById('contentRequestsTableBody');
        if (!tbody) return;
        tbody.innerHTML = '';

        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; padding:35px; color:rgba(255,255,255,0.35);">Kayıtlı içerik isteği bulunamadı.</td></tr>';
            return;
        }

        items.forEach(req => {
            const tr = document.createElement('tr');
            const date = req.createdAt ? new Date(req.createdAt).toLocaleString('tr-TR') : '-';
            const isMovie = req.contentType === 'movie';
            const typeLabel = isMovie ? 'Film' : 'Dizi';
            const typeColor = isMovie ? '#ffc107' : '#82b1ff';
            const typeBg = isMovie ? 'rgba(255, 171, 0, 0.15)' : 'rgba(41, 121, 255, 0.15)';

            const poster = req.posterUrl ? `<img src="${req.posterUrl}" style="width:36px; height:50px; object-fit:cover; border-radius:6px; background:#1c1e27;" alt="Poster" onerror="this.style.display='none';">` : `<div style="width:36px; height:50px; background:#222; border-radius:6px; display:flex; align-items:center; justify-content:center; color:#555; font-size:12px;"><i class="fas fa-image"></i></div>`;

            const escapedTitle = (req.title || '').replace(/'/g, "\\'");
            const noteText = req.description ? (req.description.length > 80 ? req.description.substring(0, 80) + '...' : req.description) : '-';

            const status = (req.status || 'PENDING').toUpperCase();
            let statusLabel = 'Beklemede';
            if (status === 'IN_REVIEW') statusLabel = 'İnceleniyor';
            else if (status === 'COMPLETED' || status === 'APPROVED') statusLabel = 'Eklendi';

            tr.innerHTML = `
                <td>${poster}</td>
                <td>
                    <div style="font-weight:600; color:#fff; font-size:0.95rem;">${req.title || '-'}</div>
                    <div style="font-size:0.75rem; color:rgba(255,255,255,0.45); margin-top:2px;">
                        ${req.releaseYear ? req.releaseYear + ' • ' : ''}${req.tmdbId ? 'TMDB #' + req.tmdbId : (req.tvmazeId ? 'TVmaze #' + req.tvmazeId : 'Manuel')}
                    </div>
                </td>
                <td>
                    <span style="background:${typeBg}; color:${typeColor}; padding:3px 8px; border-radius:6px; font-size:0.75rem; font-weight:700; text-transform:uppercase;">
                        ${typeLabel}
                    </span>
                </td>
                <td>
                    <span style="font-weight:600; color:rgba(255,255,255,0.85); font-size:0.85rem;">@${req.userNickname || '-'}</span>
                </td>
                <td>
                    <span style="background:rgba(var(--primary-rgb), 0.15); color:var(--primary); padding:3px 10px; border-radius:12px; font-weight:700; font-size:0.85rem; border:1px solid rgba(var(--primary-rgb), 0.3);">
                        +${req.voteCount || 0}
                    </span>
                </td>
                <td style="font-size:0.82rem; color:rgba(255,255,255,0.65); max-width:240px; word-break:break-word;" title="${req.description || ''}">
                    ${noteText}
                </td>
                <td>
                    <div class="premium-status-select">
                        <div class="status-badge-display" onclick="window.toggleAdminStatusDropdown(this, '${req.id}', '${status}', event)" data-status="${status}">
                            <span>${statusLabel}</span>
                            <i class="fas fa-chevron-down"></i>
                        </div>
                    </div>
                </td>
                <td style="font-size:0.8rem; color:rgba(255,255,255,0.4); white-space:nowrap;">${date}</td>
                <td style="text-align: right; white-space: nowrap;">
                    <button class="btn btn-sm btn-danger" onclick="window.deleteAdminContentRequest('${req.id}', '${escapedTitle}')" title="İsteği Sil"
                        style="padding:6px 12px; border-radius:8px; font-size:12px;">
                        <i class="fas fa-trash-alt"></i> Sil
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });
    }

    function getOrCreateStatusFloatingDropdown() {
        let dropdown = document.getElementById('adminStatusFloatingDropdown');
        if (!dropdown) {
            dropdown = document.createElement('div');
            dropdown.id = 'adminStatusFloatingDropdown';
            dropdown.className = 'status-dropdown-menu';
            document.body.appendChild(dropdown);
        }
        return dropdown;
    }

    window.toggleAdminStatusDropdown = function (badgeElement, reqId, currentStatus, event) {
        if (event) {
            event.stopPropagation();
            event.preventDefault();
        }

        const dropdown = getOrCreateStatusFloatingDropdown();
        const parent = badgeElement.parentElement;
        const isCurrentOpen = dropdown.style.display === 'flex' && dropdown.dataset.targetId === reqId;

        // Close any open status and role dropdowns
        window.closeAdminStatusDropdown();
        document.querySelectorAll('.premium-role-select').forEach(el => el.classList.remove('active'));

        if (!isCurrentOpen) {
            parent.classList.add('active');
            dropdown.dataset.targetId = reqId;

            dropdown.innerHTML = `
                <div class="status-option ${currentStatus === 'PENDING' ? 'active' : ''}" data-status="PENDING" onclick="window.selectAdminStatus('${reqId}', 'PENDING')">Beklemede</div>
                <div class="status-option ${currentStatus === 'IN_REVIEW' ? 'active' : ''}" data-status="IN_REVIEW" onclick="window.selectAdminStatus('${reqId}', 'IN_REVIEW')">İnceleniyor</div>
                <div class="status-option ${currentStatus === 'COMPLETED' || currentStatus === 'APPROVED' ? 'active' : ''}" data-status="COMPLETED" onclick="window.selectAdminStatus('${reqId}', 'COMPLETED')">Eklendi</div>
            `;

            dropdown.style.display = 'flex';

            const rect = badgeElement.getBoundingClientRect();
            dropdown.style.left = rect.left + 'px';
            dropdown.style.width = Math.max(rect.width, 130) + 'px';

            const dropdownHeight = dropdown.offsetHeight || 135;
            if (rect.bottom + dropdownHeight + 10 > window.innerHeight && rect.top > dropdownHeight) {
                dropdown.style.top = (rect.top - dropdownHeight - 6) + 'px';
            } else {
                dropdown.style.top = (rect.bottom + 6) + 'px';
            }
        }
    };

    window.closeAdminStatusDropdown = function () {
        const dropdown = document.getElementById('adminStatusFloatingDropdown');
        if (dropdown) {
            dropdown.style.display = 'none';
            dropdown.dataset.targetId = '';
        }
        document.querySelectorAll('.premium-status-select.active').forEach(el => el.classList.remove('active'));
    };

    window.selectAdminStatus = function (reqId, newStatus) {
        window.closeAdminStatusDropdown();
        window.updateAdminContentRequestStatus(reqId, newStatus);
    };

    window.deleteAdminContentRequest = function (id, title) {
        if (!confirm(`"${title}" adlı içerik isteğini silmek istediğinize emin misiniz?`)) return;
        fetch(`/admin/content-requests/${id}`, { method: 'DELETE' })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    window.fetchAdminContentRequests();
                } else {
                    alert('Hata: ' + (data.message || 'Silinemedi'));
                }
            })
            .catch(err => alert('Hata: ' + err));
    };

    window.updateAdminContentRequestStatus = function (id, status) {
        window.closeAdminStatusDropdown();
        fetch(`/admin/content-requests/${id}/status?status=${encodeURIComponent(status)}`, { method: 'POST' })
            .then(res => res.json())
            .then(data => {
                if (!data.success) {
                    alert('Durum güncellenemedi: ' + (data.message || ''));
                }
                window.fetchAdminContentRequests();
            })
            .catch(err => {
                console.error('Status update error:', err);
                alert('Durum güncellenirken hata oluştu.');
                window.fetchAdminContentRequests();
            });
    };

    // Live search & filters for Content Requests
    const contentRequestsSearchInput = document.getElementById('contentRequestsSearch');
    let crSearchTimeout = null;
    if (contentRequestsSearchInput) {
        contentRequestsSearchInput.addEventListener('input', function () {
            clearTimeout(crSearchTimeout);
            crSearchTimeout = setTimeout(() => {
                window.fetchAdminContentRequests();
            }, 300);
        });
    }

    document.querySelectorAll('input[name="crTypeFilter"]').forEach(radio => {
        radio.addEventListener('change', () => window.fetchAdminContentRequests());
    });

    document.querySelectorAll('input[name="crStatusFilter"]').forEach(radio => {
        radio.addEventListener('change', () => window.fetchAdminContentRequests());
    });

    const refreshContentRequestsBtn = document.getElementById('refreshContentRequestsBtn');
    if (refreshContentRequestsBtn) {
        refreshContentRequestsBtn.addEventListener('click', () => window.fetchAdminContentRequests());
    }

    document.querySelectorAll('.nav-link').forEach(link => {
        if (link.getAttribute('data-section') === 'content-requests-section') {
            link.addEventListener('click', () => {
                window.fetchAdminContentRequests();
                if (typeof window.updateAllDynamicSliders === 'function') {
                    setTimeout(window.updateAllDynamicSliders, 50);
                }
            });
        }
    });

    if (window.location.hash === '#content-requests-section') {
        window.fetchAdminContentRequests();
        if (typeof window.updateAllDynamicSliders === 'function') {
            setTimeout(window.updateAllDynamicSliders, 100);
        }
    }


/* ===========================================================
       GÜVENLİK İHLAL KAYITLARI (SECURITY VIOLATIONS)
       =========================================================== */
    let selectedViolationIds = new Set();

    window.fetchSecurityViolations = function () {
        const tbody = document.getElementById('securityViolationsTableBody');
        if (!tbody) return;

        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;">Yükleniyor...</td></tr>';
        selectedViolationIds.clear();
        updateViolationSelectionUI();

        fetch('/admin/security/violations')
            .then(res => res.json())
            .then(violations => {
                tbody.innerHTML = '';
                if (!violations || violations.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:#666;">Henüz ihlal kaydı bulunamadı.</td></tr>';
                    return;
                }

                violations.forEach(v => {
                    const date = new Date(v.timestamp).toLocaleString('tr-TR');
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><input type="checkbox" class="violation-checkbox" value="${v.id}" ${selectedViolationIds.has(v.id.toString()) ? 'checked' : ''} onclick="event.stopPropagation(); toggleViolationSelection('${v.id}', this.checked)"></td>
                        <td>${date}</td>
                        <td style="color:var(--danger); font-family:monospace;">${v.ipAddress}</td>
                        <td><a href="${v.pageUrl}" target="_blank" style="color:var(--primary); font-size:12px; max-width:150px; display:inline-block; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${v.pageUrl}</a></td>
                        <td style="font-size:11px; color:#888; max-width:200px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${v.userAgent}">${v.userAgent}</td>
                        <td>
                            <div class="btn-group">
                                <button class="btn btn-sm btn-danger" onclick="deleteSecurityViolation(${v.id})">
                                    <i class="fas fa-trash"></i> SİL
                                </button>
                                <button class="btn btn-sm btn-secondary" onclick="banIp('${v.ipAddress}')">
                                    <i class="fas fa-ban"></i> YASAKLA
                                </button>
                            </div>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });
            })
            .catch(err => {
                console.error("Güvenlik kayıtları hatası:", err);
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:var(--danger);">Kayıtlar yüklenemedi.</td></tr>';
            });
    };

    window.toggleViolationSelection = function (id, isChecked) {
        if (isChecked) {
            selectedViolationIds.add(id);
        } else {
            selectedViolationIds.delete(id);
        }
        updateViolationSelectionUI();
    };

    function updateViolationSelectionUI() {
        const count = selectedViolationIds.size;
        const btnDelete = document.getElementById('btnDeleteSelectedViolations');
        const countSpan = document.getElementById('countSelectedViolations');
        const selectAll = document.getElementById('selectAllViolations');

        if (countSpan) countSpan.innerText = count;
        if (btnDelete) btnDelete.style.display = count > 0 ? 'inline-flex' : 'none';

        if (selectAll) {
            const checkboxes = document.querySelectorAll('.violation-checkbox');
            selectAll.checked = checkboxes.length > 0 && Array.from(checkboxes).every(cb => cb.checked);
        }
    }

    const selectAllViolations = document.getElementById('selectAllViolations');
    if (selectAllViolations) {
        selectAllViolations.onclick = function () {
            const checkboxes = document.querySelectorAll('.violation-checkbox');
            checkboxes.forEach(cb => {
                cb.checked = this.checked;
                if (this.checked) {
                    selectedViolationIds.add(cb.value);
                } else {
                    selectedViolationIds.delete(cb.value);
                }
            });
            updateViolationSelectionUI();
        };
    }

    const btnBulkDeleteViolations = document.getElementById('btnDeleteSelectedViolations');
    if (btnBulkDeleteViolations) {
        btnBulkDeleteViolations.onclick = function () {
            const count = selectedViolationIds.size;
            if (!confirm(`${count} adet güvenlik kaydını silmek istediğinize emin misiniz?`)) return;

            const ids = Array.from(selectedViolationIds).map(id => parseInt(id));

            fetch('/admin/security/violations/bulk-delete', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(ids)
            }).then(res => {
                if (res.ok) {
                    selectedViolationIds.clear();
                    fetchSecurityViolations();
                } else {
                    res.text().then(msg => alert("Hata: " + msg));
                }
            }).catch(err => alert("Hata: " + err));
        };
    }

    window.deleteSecurityViolation = function (id) {
        if (!confirm("Bu kaydı silmek istediğinize emin misiniz?")) return;

        fetch(`/admin/security/violations/${id}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) {
                    fetchSecurityViolations();
                } else {
                    res.text().then(msg => alert("Hata: " + msg));
                }
            })
            .catch(err => alert("Hata: " + err));
    };

    window.banIp = function (ip) {
        if (!confirm(`${ip} adresini yasaklamak istediğinize emin misiniz?`)) return;

        const reason = prompt("Yasaklama nedeni (Opsiyonel):", "Security Violation");

        const params = new URLSearchParams();
        params.append('ip', ip);
        if (reason) params.append('reason', reason);

        fetch(`/admin/security/ban?${params.toString()}`, { method: 'POST' })
            .then(res => {
                if (res.ok) {
                    alert("IP adresi yasaklandı.");
                    fetchSecurityViolations();
                } else {
                    alert("İşlem başarısız.");
                }
            })
            .catch(err => alert("Hata: " + err));
    };

    window.fetchBannedIps = function () {
        const tbody = document.getElementById('bannedIpsTableBody');
        if (!tbody) return;

        tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;">Yükleniyor...</td></tr>';

        fetch('/admin/security/banned-ips')
            .then(res => res.json())
            .then(ips => {
                tbody.innerHTML = '';
                if (!ips || ips.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="4" style="text-align:center; color:#666;">Yasaklı IP bulunamadı.</td></tr>';
                    return;
                }

                ips.forEach(item => {
                    const date = new Date(item.timestamp).toLocaleString('tr-TR');
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td>${date}</td>
                        <td style="font-family:monospace;">${item.ipAddress}</td>
                        <td>${item.reason || '-'}</td>
                        <td style="font-style:italic; color:var(--primary); font-size:12px;">${item.appealMessage || '-'}</td>
                        <td>
                            <button class="btn btn-sm btn-success" onclick="unbanIp('${item.ipAddress}')">
                                <i class="fas fa-check"></i> YASAĞI KALDIR
                            </button>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });
            })
            .catch(err => {
                console.error("Yasaklı IP'ler hatası:", err);
                tbody.innerHTML = '<tr><td colspan="4" style="text-align:center; color:var(--danger);">Yüklenemedi.</td></tr>';
            });
    };

    window.unbanIp = function (ip) {
        if (!confirm(`${ip} adresinin yasağını kaldırmak üzeresiniz. Onaylıyor musunuz?`)) return;

        fetch(`/admin/security/banned-ips/${ip}`, { method: 'DELETE' })
            .then(res => {
                if (res.ok) {
                    fetchBannedIps();
                } else {
                    alert("İşlem başarısız.");
                }
            })
            .catch(err => alert("Hata: " + err));
    };

    /* ===========================================================
       MESSAGES MONITORING (ACTIVE & DELETED ARCHIVE)
       =========================================================== */
    let allAdminConversations = [];
    let allDeletedAdminConversations = [];
    let currentMonitoringTab = 'active';

    const tabActiveMonitoringBtn = document.getElementById('tabActiveMonitoringChats');
    const tabDeletedMonitoringBtn = document.getElementById('tabDeletedMonitoringChats');

    if (tabActiveMonitoringBtn && tabDeletedMonitoringBtn) {
        tabActiveMonitoringBtn.addEventListener('click', () => {
            currentMonitoringTab = 'active';
            tabActiveMonitoringBtn.classList.add('btn-primary');
            tabActiveMonitoringBtn.classList.remove('btn-secondary');
            tabDeletedMonitoringBtn.classList.remove('btn-primary');
            const header = document.getElementById('monitoringChatHeader');
            const msgs = document.getElementById('monitoringMessages');
            if (header) header.innerText = 'Sohbet seçilmedi';
            if (msgs) msgs.innerHTML = '<div style="text-align:center; margin-top:100px; color:#666;"><i class="fas fa-comments" style="font-size:3rem; margin-bottom:15px;"></i><p>İzlemek istediğiniz bir sohbeti seçin</p></div>';
            renderAdminConversations(allAdminConversations);
        });
        tabDeletedMonitoringBtn.addEventListener('click', () => {
            currentMonitoringTab = 'deleted';
            tabDeletedMonitoringBtn.classList.add('btn-primary');
            tabActiveMonitoringBtn.classList.remove('btn-primary');
            tabActiveMonitoringBtn.classList.add('btn-secondary');
            const header = document.getElementById('monitoringChatHeader');
            const msgs = document.getElementById('monitoringMessages');
            if (header) header.innerText = 'Arşiv sohbet seçilmedi';
            if (msgs) msgs.innerHTML = '<div style="text-align:center; margin-top:100px; color:#666;"><i class="fas fa-box-archive" style="font-size:3rem; margin-bottom:15px;"></i><p>Silinen / arşivlenen sohbeti seçin</p></div>';
            fetchDeletedAdminConversations();
        });
    }

    function fetchAdminConversations() {
        fetch('/admin/messages/conversations')
            .then(res => res.json())
            .then(data => {
                allAdminConversations = Array.isArray(data) ? data : [];
                if (currentMonitoringTab === 'active') {
                    renderAdminConversations(allAdminConversations);
                }
            })
            .catch(err => console.error("Admin conversions error:", err));

        // Keep deleted badge count fresh
        fetchDeletedAdminConversations(true);
    }

    function fetchDeletedAdminConversations(badgeOnly = false) {
        fetch('/admin/messages/deleted-conversations')
            .then(res => res.json())
            .then(data => {
                allDeletedAdminConversations = Array.isArray(data) ? data : [];
                const badgeEl = document.getElementById('deletedMonitoringCountBadge');
                if (badgeEl) badgeEl.innerText = String(allDeletedAdminConversations.length);
                if (!badgeOnly && currentMonitoringTab === 'deleted') {
                    renderDeletedAdminConversations(allDeletedAdminConversations);
                }
            })
            .catch(err => console.error("Deleted conversations error:", err));
    }

    function renderAdminConversations(conversations) {
        const listContainer = document.getElementById('monitoringList');
        if (!listContainer) return;

        listContainer.innerHTML = '';

        if (!conversations || conversations.length === 0) {
            listContainer.innerHTML = '<div style="padding:20px; text-align:center; color:#666;">Henüz konuşma yok.</div>';
            return;
        }

        conversations.forEach(conv => {
            const item = document.createElement('div');
            item.className = 'monitoring-item';

            const timestamp = new Date(conv.timestamp).toLocaleString('tr-TR', {
                hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit'
            });
            const sBan = conv.senderBanned ? ' <span style="color:#ff6b81;font-size:0.65rem;">[BAN]</span>' : '';
            const rBan = conv.receiverBanned ? ' <span style="color:#ff6b81;font-size:0.65rem;">[BAN]</span>' : '';

            item.innerHTML = `
                <div style="display:flex; justify-content:space-between; margin-bottom:5px; gap:6px;">
                    <span style="font-weight:600; font-size:0.85rem; color:#eee;">${escapeHtml(conv.senderNickname)}${sBan} & ${escapeHtml(conv.receiverNickname)}${rBan}</span>
                    <span style="font-size:0.65rem; color:#666; white-space:nowrap;">${timestamp}</span>
                </div>
                <div style="font-size:0.75rem; color:#888; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">
                    ${escapeHtml(conv.content)}
                </div>
            `;

            item.onclick = () => {
                document.querySelectorAll('.monitoring-item').forEach(i => i.classList.remove('active'));
                item.classList.add('active');
                loadAdminChatHistory(conv.senderId, conv.receiverId, conv.senderNickname, conv.receiverNickname);
            };

            listContainer.appendChild(item);
        });
    }

    function renderDeletedAdminConversations(conversations) {
        const listContainer = document.getElementById('monitoringList');
        if (!listContainer) return;

        listContainer.innerHTML = '';

        if (!conversations || conversations.length === 0) {
            listContainer.innerHTML = '<div style="padding:20px; text-align:center; color:#666;">Silinen / arşivlenen sohbet bulunmuyor.</div>';
            return;
        }

        conversations.forEach(conv => {
            const item = document.createElement('div');
            item.className = 'monitoring-item';

            const delDate = conv.deletedAt ? new Date(conv.deletedAt).toLocaleString('tr-TR', {
                hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit'
            }) : '-';
            const u1Ban = conv.user1Banned ? ' <span style="color:#ff6b81;font-size:0.65rem;">[BAN]</span>' : '';
            const u2Ban = conv.user2Banned ? ' <span style="color:#ff6b81;font-size:0.65rem;">[BAN]</span>' : '';
            const scopeBadge = conv.deleteScope === 'ADMIN_PURGE'
                ? '<span style="background:rgba(220,53,69,0.22);color:#fca5a5;padding:1px 6px;border-radius:4px;font-size:0.62rem;font-weight:700;">Yönetici Temizledi</span>'
                : `<span style="background:rgba(245,158,11,0.2);color:#fcd34d;padding:1px 6px;border-radius:4px;font-size:0.62rem;font-weight:700;">Silen: ${escapeHtml(conv.deletedByLabel || '-')}</span>`;

            item.innerHTML = `
                <div style="display:flex; justify-content:space-between; margin-bottom:4px; gap:6px;">
                    <span style="font-weight:600; font-size:0.84rem; color:#eee;">${escapeHtml(conv.user1Nickname)}${u1Ban} & ${escapeHtml(conv.user2Nickname)}${u2Ban}</span>
                    <span style="font-size:0.64rem; color:#888; white-space:nowrap;">${delDate}</span>
                </div>
                <div style="display:flex; align-items:center; gap:6px; margin-bottom:4px; flex-wrap:wrap;">
                    ${scopeBadge}
                    <span style="font-size:0.64rem; color:#94a3b8;">${escapeHtml(conv.msgCount)} mesaj</span>
                </div>
                <div style="font-size:0.74rem; color:#888; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">
                    ${escapeHtml(conv.lastContent || '')}
                </div>
            `;

            item.onclick = () => {
                document.querySelectorAll('.monitoring-item').forEach(i => i.classList.remove('active'));
                item.classList.add('active');
                loadDeletedAdminChatHistory(conv);
            };

            listContainer.appendChild(item);
        });
    }

    function loadAdminChatHistory(u1, u2, nick1, nick2) {
        const messagesContainer = document.getElementById('monitoringMessages');
        const header = document.getElementById('monitoringChatHeader');

        if (header) header.innerText = `${nick1} & ${nick2} Sohbet Geçmişi`;
        if (messagesContainer) messagesContainer.innerHTML = '<div style="text-align:center; margin-top:50px;"><i class="fas fa-spinner fa-spin"></i> Yükleniyor...</div>';

        fetch(`/admin/messages/history/${u1}/${u2}`)
            .then(res => res.json())
            .then(messages => {
                if (!messagesContainer) return;
                if (Array.isArray(messages)) {
                    messages.sort((a, b) => {
                        if (a.msgOrder && b.msgOrder) return a.msgOrder - b.msgOrder;
                        return new Date(a.timestamp) - new Date(b.timestamp);
                    });
                }
                messagesContainer.innerHTML = '';
                messages.forEach(msg => {
                    const bubble = document.createElement('div');
                    const isSender1 = msg.senderId === u1;
                    bubble.className = `monitoring-bubble ${isSender1 ? 'sent' : 'received'}`;

                    const time = new Date(msg.timestamp).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });

                    bubble.innerHTML = `
                        <div style="font-weight:600; font-size:0.7rem; margin-bottom:2px; color:${isSender1 ? '#ff9800' : 'rgba(0,0,0,0.7)'}">
                            ${escapeHtml(msg.senderNickname)}
                        </div>
                        <div>${escapeHtml(msg.content)}</div>
                        <div class="monitoring-info">${time} ${msg.isRead ? '• Görüldü' : ''}</div>
                    `;
                    messagesContainer.appendChild(bubble);
                });
                messagesContainer.scrollTop = messagesContainer.scrollHeight;
            })
            .catch(err => {
                console.error("Chat history load error:", err);
                if (messagesContainer) messagesContainer.innerHTML = '<div style="color:red; text-align:center;">Hata oluştu!</div>';
            });
    }

    function loadDeletedAdminChatHistory(conv) {
        const messagesContainer = document.getElementById('monitoringMessages');
        const header = document.getElementById('monitoringChatHeader');

        if (header) {
            const label = conv.deleteScope === 'ADMIN_PURGE' ? 'Yönetici Temizledi' : `Silen: ${conv.deletedByLabel || '-'}`;
            header.innerText = `[ARŞİV] ${conv.user1Nickname} & ${conv.user2Nickname} (${label})`;
        }
        if (messagesContainer) messagesContainer.innerHTML = '<div style="text-align:center; margin-top:50px;"><i class="fas fa-spinner fa-spin"></i> Arşiv yükleniyor...</div>';

        const params = new URLSearchParams({
            deletedBy: conv.deletedByLabel || '',
            scope: conv.deleteScope || ''
        });
        fetch(`/admin/messages/deleted-history/${conv.user1Id}/${conv.user2Id}?${params.toString()}`)
            .then(res => res.json())
            .then(messages => {
                if (!messagesContainer) return;
                messagesContainer.innerHTML = '';
                if (!Array.isArray(messages) || messages.length === 0) {
                    messagesContainer.innerHTML = '<div style="text-align:center; margin-top:50px; color:#888;">Arşiv mesajı bulunamadı.</div>';
                    return;
                }
                messages.forEach(msg => {
                    const bubble = document.createElement('div');
                    const isSender1 = msg.senderId === conv.user1Id;
                    bubble.className = `monitoring-bubble ${isSender1 ? 'sent' : 'received'}`;
                    const time = msg.timestamp ? new Date(msg.timestamp).toLocaleString('tr-TR', {
                        day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit'
                    }) : '';
                    bubble.innerHTML = `
                        <div style="font-weight:600; font-size:0.7rem; margin-bottom:2px; color:${isSender1 ? '#ff9800' : 'rgba(0,0,0,0.7)'}">
                            ${escapeHtml(msg.senderNickname)}
                        </div>
                        <div>${escapeHtml(msg.content)}</div>
                        <div class="monitoring-info">${time}</div>
                    `;
                    messagesContainer.appendChild(bubble);
                });
                messagesContainer.scrollTop = messagesContainer.scrollHeight;
            })
            .catch(err => {
                console.error("Deleted chat history load error:", err);
                if (messagesContainer) messagesContainer.innerHTML = '<div style="color:red; text-align:center;">Arşiv yüklenirken hata oluştu!</div>';
            });
    }

    // Monitoring search
    const monitoringSearchInput = document.getElementById('monitoringSearch');
    if (monitoringSearchInput) {
        monitoringSearchInput.addEventListener('input', function () {
            const query = this.value.toLowerCase();
            if (currentMonitoringTab === 'deleted') {
                const filtered = allDeletedAdminConversations.filter(c =>
                    (c.user1Nickname || '').toLowerCase().includes(query) ||
                    (c.user2Nickname || '').toLowerCase().includes(query) ||
                    (c.deletedByLabel || '').toLowerCase().includes(query) ||
                    (c.lastContent || '').toLowerCase().includes(query)
                );
                renderDeletedAdminConversations(filtered);
            } else {
                const filtered = allAdminConversations.filter(c =>
                    (c.senderNickname || '').toLowerCase().includes(query) ||
                    (c.receiverNickname || '').toLowerCase().includes(query) ||
                    (c.content || '').toLowerCase().includes(query)
                );
                renderAdminConversations(filtered);
            }
        });
    }
    /* ===========================================================
       USER REPORTS
       =========================================================== */
    window.fetchUserReports = function () {
        const tbody = document.getElementById('userReportsTableBody');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;">Yükleniyor...</td></tr>';

        fetch('/admin/reports')
            .then(res => res.json())
            .then(reports => {
                tbody.innerHTML = '';
                if (reports.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:#666;">Aktif rapor bulunmuyor.</td></tr>';
                    return;
                }
                reports.forEach(report => {
                    const tr = document.createElement('tr');
                    const date = new Date(report.CreatedAt).toLocaleString('tr-TR');

                    tr.innerHTML = `
                        <td>${date}</td>
                        <td>${report.ReporterNickname}</td>
                        <td style="font-weight:600; color:var(--primary);">${report.ReportedNickname}</td>
                        <td><span class="status-badge warning">${report.Reason}</span></td>
                        <td>
                            <div style="font-size:0.75rem; color:#aaa; max-width:250px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${report.ContentContext || ''}">
                                ${report.ContentContext || '-'}
                            </div>
                        </td>
                        <td>
                            <button class="btn btn-sm btn-success" onclick="resolveReport('${report.ID}')">
                                <i class="fas fa-check"></i> ÇÖZÜLDÜ
                            </button>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });
            })
            .catch(err => {
                console.error("Reports fetch error:", err);
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:red;">Hata oluştu!</td></tr>';
            });
    };

    window.resolveReport = function (id) {
        if (!confirm("Bu raporu çözüldü olarak işaretlemek istiyor musunuz?")) return;
        fetch(`/admin/reports/${id}/resolve`, { method: 'POST' })
            .then(res => {
                if (res.ok) fetchUserReports();
                else alert("Hata oluştu.");
            })
            .catch(err => alert("Hata: " + err));
    };

    /* ===========================================================
       SİSTEM AYARLARI (ÖNBELLEK TEMİZLEME)
       =========================================================== */
    const btnClearCacheBatch = document.getElementById('btnClearCacheBatch');
    if (btnClearCacheBatch) {
        btnClearCacheBatch.addEventListener('click', function () {
            if (!confirm("Tüm site önbelleğini temizlemek istediğinize emin misiniz? Bu işlem anlık olarak sunucu yükünü artırabilir.")) return;

            const originalText = this.innerHTML;
            this.innerHTML = '<i class="fas fa-spinner fa-spin"></i> TEMİZLENİYOR...';
            this.disabled = true;

            fetch('/admin/clear-cache', { method: 'POST' })
                .then(res => res.json())
                .then(data => {
                    alert(data.message || "Önbellek başarıyla temizlendi.");
                })
                .catch(err => {
                    console.error("Cache clear error:", err);
                    alert("Önbellek temizlenirken bir hata oluştu.");
                })
                .finally(() => {
                    this.innerHTML = originalText;
                    this.disabled = false;
                });
        });
    }

    /* ===========================================================
       GİZLİLİK YÖNETİMİ
       =========================================================== */
    window.toggleMovieHidden = function (id, isCurrentlyHidden, btnEl) {
        if (!confirm(isCurrentlyHidden ? "Filmi görünür yapmak istediğinize emin misiniz?" : "Filmi GİZLEMEK istediğinize emin misiniz?")) return;
        fetch(`/admin/toggle-movie-hidden?id=${id}&isHidden=${!isCurrentlyHidden}`, { method: 'POST' })
            .then(res => {
                if (!res.ok) throw new Error("Sunucu hatası! Veri kaydedilemedi.");
                return res.text();
            })
            .then(msg => {
                if (btnEl) {
                    const newHiddenState = !isCurrentlyHidden;
                    btnEl.className = `btn btn-sm toggle-btn ${newHiddenState ? 'btn-success' : 'btn-secondary'}`;
                    btnEl.innerHTML = `<i class="fas ${newHiddenState ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${newHiddenState ? 'GÖSTER' : 'GİZLE'}</span>`;
                    btnEl.setAttribute('onclick', `toggleMovieHidden("${id}", ${newHiddenState}, this)`);
                    if (window.applyArchiveFilters) window.applyArchiveFilters();
                } else if (window.fetchMovies) {
                    fetchMovies();
                }
            })
            .catch(err => alert("Hata oluştu: " + err));
    };

    window.toggleSeriesHidden = function (id, isCurrentlyHidden, btnEl) {
        if (!confirm(isCurrentlyHidden ? "Diziyi görünür yapmak istediğinize emin misiniz?" : "Diziyi GİZLEMEK istediğinize emin misiniz? (Dizi gizlendiğinde tüm bölümleri de gizlenmiş olur)")) return;
        fetch(`/admin/toggle-series-hidden?id=${id}&isHidden=${!isCurrentlyHidden}`, { method: 'POST' })
            .then(res => {
                if (!res.ok) throw new Error("Sunucu hatası! Veri kaydedilemedi.");
                return res.text();
            })
            .then(msg => {
                if (btnEl) {
                    const newHiddenState = !isCurrentlyHidden;
                    btnEl.className = `btn btn-sm toggle-btn ${newHiddenState ? 'btn-success' : 'btn-secondary'}`;
                    btnEl.innerHTML = `<i class="fas ${newHiddenState ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${newHiddenState ? 'GÖSTER' : 'GİZLE'}</span>`;
                    btnEl.setAttribute('onclick', `toggleSeriesHidden("${id}", ${newHiddenState}, this)`);
                    if (window.applyArchiveFilters) window.applyArchiveFilters();
                } else if (window.fetchSeries) {
                    fetchSeries();
                }
            })
            .catch(err => alert("Hata oluştu: " + err));
    };

    window.toggleEpisodeHidden = function (id, isCurrentlyHidden, seriesIdStr, btnEl) {
        if (!confirm(isCurrentlyHidden ? "Bölümü görünür yapmak istediğinize emin misiniz?" : "Bölümü GİZLEMEK istediğinize emin misiniz?")) return;
        fetch(`/admin/toggle-episode-hidden?id=${id}&isHidden=${!isCurrentlyHidden}`, { method: 'POST' })
            .then(res => {
                if (!res.ok) throw new Error("Sunucu hatası! Veri kaydedilemedi.");
                return res.text();
            })
            .then(msg => {
                if (btnEl) {
                    const newHiddenState = !isCurrentlyHidden;
                    btnEl.className = `btn btn-sm toggle-btn ${newHiddenState ? 'btn-success' : 'btn-secondary'}`;
                    btnEl.innerHTML = `<i class="fas ${newHiddenState ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${newHiddenState ? 'GÖSTER' : 'GİZLE'}</span>`;
                    btnEl.setAttribute('onclick', `window.toggleEpisodeHidden("${id}", ${newHiddenState}, "${seriesIdStr}", this)`);
                    // Note: Episodes are not dynamically listed in archive search natively, but applying the general filter won't hurt.
                    if (window.applyArchiveFilters) window.applyArchiveFilters();
                }
            })
            .catch(err => alert("Hata oluştu: " + err));
    };

    window.toggleCommercialHidden = function (id, isCurrentlyHidden, btnEl) {
        if (!confirm(isCurrentlyHidden ? "Reklamı görünür yapmak istediğinize emin misiniz?" : "Reklamı GİZLEMEK istediğinize emin misiniz?")) return;
        fetch(`/admin/toggle-commercial-hidden?id=${id}&isHidden=${!isCurrentlyHidden}`, { method: 'POST' })
            .then(res => {
                if (!res.ok) throw new Error("Sunucu hatası! Veri kaydedilemedi.");
                return res.text();
            })
            .then(msg => {
                if (btnEl) {
                    const newHiddenState = !isCurrentlyHidden;
                    btnEl.className = `btn btn-sm toggle-btn ${newHiddenState ? 'btn-success' : 'btn-secondary'}`;
                    btnEl.innerHTML = `<i class="fas ${newHiddenState ? 'fa-eye' : 'fa-eye-slash'}"></i> <span>${newHiddenState ? 'GÖSTER' : 'GİZLE'}</span>`;
                    btnEl.setAttribute('onclick', `toggleCommercialHidden("${id}", ${newHiddenState}, this)`);
                }
            })
            .catch(err => alert("Hata oluştu: " + err));
    };
    window.toggleAdHidden = window.toggleCommercialHidden;

    /* ===========================================================
       BAKIM MODU YÖNETİMİ (Who Dat Idols & BLD Bağımsız)
       =========================================================== */
    function fetchMaintenanceStatus() {
        const wdiToggle = document.getElementById('wdiMaintenanceActiveToggle') || document.getElementById('maintenanceActiveToggle');
        const wdiStatusText = document.getElementById('wdiMaintenanceStatusText') || document.getElementById('maintenanceStatusText');
        const bldiziToggle = document.getElementById('bldiziMaintenanceActiveToggle');
        const bldiziStatusText = document.getElementById('bldiziMaintenanceStatusText');

        if (!wdiToggle && !bldiziToggle) return;

        fetch('/admin/settings/maintenance')
            .then(res => res.json())
            .then(data => {
                const wdiActive = (data.wdi !== undefined) ? data.wdi === true : data.maintenanceMode === true;
                if (wdiToggle && wdiStatusText) {
                    wdiToggle.checked = wdiActive;
                    wdiStatusText.innerText = wdiActive ? "AKTİF" : "PASİF";
                    wdiStatusText.className = "status-badge " + (wdiActive ? "status-active" : "status-inactive");
                }
                if (bldiziToggle && bldiziStatusText) {
                    const bldiziActive = data.bldizi === true;
                    bldiziToggle.checked = bldiziActive;
                    bldiziStatusText.innerText = bldiziActive ? "AKTİF" : "PASİF";
                    bldiziStatusText.className = "status-badge " + (bldiziActive ? "status-active" : "status-inactive");
                }
            })
            .catch(err => {
                console.error("Bakım modu durumu alınamadı:", err);
                if (wdiStatusText) {
                    wdiStatusText.innerText = "HATA";
                    wdiStatusText.className = "status-badge status-checking";
                }
                if (bldiziStatusText) {
                    bldiziStatusText.innerText = "HATA";
                    bldiziStatusText.className = "status-badge status-checking";
                }
            });
    }

    window.toggleWdiMaintenanceMode = function () {
        const toggle = document.getElementById('wdiMaintenanceActiveToggle') || document.getElementById('maintenanceActiveToggle');
        const statusText = document.getElementById('wdiMaintenanceStatusText') || document.getElementById('maintenanceStatusText');
        if (!toggle || !statusText) return;

        const isActive = toggle.checked;
        const confirmMsg = isActive
            ? "Who Dat Idols (whodatidols.com) sitesini BAKIM MODUNA almak üzeresiniz. Onaylıyor musunuz?"
            : "Who Dat Idols (whodatidols.com) bakım modunu kapatmak üzeresiniz. Onaylıyor musunuz?";

        if (!confirm(confirmMsg)) {
            toggle.checked = !isActive;
            return;
        }

        statusText.innerText = "Bekleniyor...";
        statusText.className = "status-badge status-checking";

        const formData = new URLSearchParams();
        formData.append('site', 'wdi');
        formData.append('active', isActive);

        fetch('/admin/settings/maintenance', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: formData.toString()
        })
            .then(res => res.text())
            .then(msg => {
                alert(msg);
                fetchMaintenanceStatus();
            })
            .catch(err => {
                alert("Bakım modu güncellenirken hata oluştu.");
                toggle.checked = !isActive;
                fetchMaintenanceStatus();
            });
    };

    window.toggleBlDiziMaintenanceMode = function () {
        const toggle = document.getElementById('bldiziMaintenanceActiveToggle');
        const statusText = document.getElementById('bldiziMaintenanceStatusText');
        if (!toggle || !statusText) return;

        const isActive = toggle.checked;
        const confirmMsg = isActive
            ? "BLD (bldizi.com) sitesini BAKIM MODUNA almak üzeresiniz. Onaylıyor musunuz?"
            : "BLD (bldizi.com) bakım modunu kapatmak üzeresiniz. Onaylıyor musunuz?";

        if (!confirm(confirmMsg)) {
            toggle.checked = !isActive;
            return;
        }

        statusText.innerText = "Bekleniyor...";
        statusText.className = "status-badge status-checking";

        const formData = new URLSearchParams();
        formData.append('site', 'bldizi');
        formData.append('active', isActive);

        fetch('/admin/settings/maintenance', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: formData.toString()
        })
            .then(res => res.text())
            .then(msg => {
                alert(msg);
                fetchMaintenanceStatus();
            })
            .catch(err => {
                alert("BLD bakım modu güncellenirken hata oluştu.");
                toggle.checked = !isActive;
                fetchMaintenanceStatus();
            });
    };

    window.toggleMaintenanceMode = window.toggleWdiMaintenanceMode;

    /* ===========================================================
       KAYIT YÖNETİMİ
       =========================================================== */
    function fetchRegistrationStatus() {
        const toggle = document.getElementById('registrationActiveToggle');
        const statusText = document.getElementById('registrationStatusText');
        if (!toggle || !statusText) return;

        fetch('/admin/settings/registration')
            .then(res => res.json())
            .then(data => {
                toggle.checked = data.registrationEnabled === true;
                statusText.innerText = data.registrationEnabled ? "AÇIK" : "KAPALI";
                statusText.className = "status-badge " + (data.registrationEnabled ? "status-active" : "status-inactive");
            })
            .catch(err => {
                console.error("Kayıt modu durumu alınamadı:", err);
                statusText.innerText = "HATA";
                statusText.className = "status-badge status-checking";
            });
    }

    window.toggleRegistrationStatus = function () {
        const toggle = document.getElementById('registrationActiveToggle');
        const statusText = document.getElementById('registrationStatusText');
        if (!toggle || !statusText) return;

        const isActive = toggle.checked;
        const confirmMsg = isActive
            ? "Yeni üye alımını AÇIYORSUNUZ. Kullanıcılar siteye tekrar kayıt olabilecek. Devam edilsin mi?"
            : "Yeni üye alımını KAPATIYORSUNUZ. Siteye artık hiç kimse MİSAFİR veya ÜYE olarak kayıt olamayacak. Devam edilsin mi?";

        if (!confirm(confirmMsg)) {
            toggle.checked = !isActive; // Revert visually
            return;
        }

        statusText.innerText = "Bekleniyor...";
        statusText.className = "status-badge status-checking";

        const formData = new URLSearchParams();
        formData.append('active', isActive);

        fetch('/admin/settings/registration', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
            },
            body: formData.toString()
        })
            .then(res => res.text())
            .then(msg => {
                alert(msg);
                fetchRegistrationStatus();
            })
            .catch(err => {
                alert("Kayıt ayarları güncellenirken hata oluştu.");
                fetchRegistrationStatus(); // Revert on error
            });
    };

    /* ===========================================================
       ANA VİDEO KAYNAĞI YÖNETİMİ
       =========================================================== */
    function fetchMainSourceStatus() {
        const toggle = document.getElementById('mainSourceActiveToggle');
        const statusText = document.getElementById('mainSourceStatusText');
        if (!toggle || !statusText) return;

        fetch('/admin/settings/main-source')
            .then(res => res.json())
            .then(data => {
                toggle.checked = data.mainSourceEnabled === true;
                statusText.innerText = data.mainSourceEnabled ? "ETKİN" : "DEVRE DIŞI";
                statusText.className = "status-badge " + (data.mainSourceEnabled ? "status-active" : "status-inactive");
            })
            .catch(err => {
                console.error("Ana kaynak durumu alınamadı:", err);
                statusText.innerText = "HATA";
                statusText.className = "status-badge status-checking";
            });
    }

    window.toggleMainSourceStatus = function () {
        const toggle = document.getElementById('mainSourceActiveToggle');
        const statusText = document.getElementById('mainSourceStatusText');
        if (!toggle || !statusText) return;

        const isActive = toggle.checked;
        const confirmMsg = isActive
            ? "Ana video kaynağını (HLS) AKTİF etmek üzeresiniz. Site trafiği artabilir. Onaylıyor musunuz?"
            : "Ana video kaynağını (HLS) DEVRE DIŞI bırakmak üzeresiniz. Ziyaretçiler sadece harici kaynakları görebilecek. Onaylıyor musunuz?";

        if (!confirm(confirmMsg)) {
            toggle.checked = !isActive; // Revert visually
            return;
        }

        statusText.innerText = "Bekleniyor...";
        statusText.className = "status-badge status-checking";

        const formData = new URLSearchParams();
        formData.append('active', isActive);

        fetch('/admin/settings/main-source', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded',
            },
            body: formData.toString()
        })
            .then(res => res.text())
            .then(msg => {
                alert(msg);
                fetchMainSourceStatus();
            })
            .catch(err => {
                alert("Ana kaynak ayarı güncellenirken hata oluştu.");
                fetchMainSourceStatus(); // Revert on error
            });
    };
    fetchCommercialProbability();

    /* ===========================================================
       STREAMLIVE YÖNETİMİ
       =========================================================== */
    const streamLiveForm = document.getElementById('streamLiveForm');
    const streamLiveSearchInput = document.getElementById('streamLiveSearch');
    const streamLiveSearchResults = document.getElementById('streamLiveSearchResults');
    const streamLiveContentId = document.getElementById('streamLiveContentId');
    const streamLiveContentType = document.getElementById('streamLiveContentType');
    const streamLiveSelectedBadge = document.getElementById('streamLiveSelectedBadge');
    const streamLiveSelectedText = document.getElementById('streamLiveSelectedText');
    const btnClearStreamLiveSelected = document.getElementById('btnClearStreamLiveSelected');
    const streamLiveTableBody = document.getElementById('streamLiveTableBody');
    const btnRefreshStreamLiveList = document.getElementById('btnRefreshStreamLiveList');

    let streamLiveSearchTimer = null;

    if (streamLiveSearchInput) {
        streamLiveSearchInput.addEventListener('input', function () {
            clearTimeout(streamLiveSearchTimer);
            const query = this.value.trim();
            if (query.length < 2) {
                if (streamLiveSearchResults) streamLiveSearchResults.style.display = 'none';
                return;
            }
            streamLiveSearchTimer = setTimeout(() => {
                fetch(`/admin/streamlive/search-contents?query=${encodeURIComponent(query)}&q=${encodeURIComponent(query)}`)
                    .then(r => r.json())
                    .then(items => {
                        if (!streamLiveSearchResults) return;
                        streamLiveSearchResults.innerHTML = '';
                        if (!items || items.length === 0) {
                            streamLiveSearchResults.innerHTML = '<div style="padding: 10px; color: #888;">Eşleşen içerik bulunamadı.</div>';
                            streamLiveSearchResults.style.display = 'block';
                            return;
                        }
                        items.forEach(item => {
                            const div = document.createElement('div');
                            div.className = 'search-result-item';
                            div.style.padding = '8px 12px';
                            div.style.cursor = 'pointer';
                            div.style.borderBottom = '1px solid rgba(255,255,255,0.05)';
                            const typeBadge = item.type === 'MOVIE' || item.type === 'Movie' ? 'Film' : 'Dizi Bölümü';
                            const duration = item.durationMinutes || item.duration || 0;
                            div.innerHTML = `<strong>${escapeHtml(item.name)}</strong> <span style="color: var(--primary-color, #1ed760); font-size: 11px;">[${typeBadge}]</span> <span style="color: #888; font-size: 11px;">(${duration} dk)</span>`;
                            div.addEventListener('click', () => {
                                streamLiveContentId.value = item.id;
                                streamLiveContentType.value = item.type === 'Episode' ? 'SERIES_EPISODE' : 'MOVIE';
                                streamLiveSelectedText.textContent = `${item.name} (${typeBadge} - ${duration} dk)`;
                                streamLiveSelectedBadge.style.display = 'inline-flex';
                                streamLiveSearchResults.style.display = 'none';
                                streamLiveSearchInput.value = '';

                                if (document.getElementById('streamLiveTitle') && !document.getElementById('streamLiveTitle').value) {
                                    document.getElementById('streamLiveTitle').value = item.name;
                                }
                                if (document.getElementById('streamLiveDuration') && duration) {
                                    document.getElementById('streamLiveDuration').value = duration;
                                }
                            });
                            streamLiveSearchResults.appendChild(div);
                        });
                        streamLiveSearchResults.style.display = 'block';
                    })
                    .catch(err => console.error('StreamLive search error:', err));
            }, 300);
        });

        document.addEventListener('click', function (e) {
            if (streamLiveSearchInput && streamLiveSearchResults && !streamLiveSearchInput.contains(e.target) && !streamLiveSearchResults.contains(e.target)) {
                streamLiveSearchResults.style.display = 'none';
            }
        });
    }

    if (btnClearStreamLiveSelected) {
        btnClearStreamLiveSelected.addEventListener('click', function () {
            streamLiveContentId.value = '';
            streamLiveContentType.value = '';
            streamLiveSelectedBadge.style.display = 'none';
            streamLiveSelectedText.textContent = '-';
        });
    }

    if (btnRefreshStreamLiveList) {
        btnRefreshStreamLiveList.addEventListener('click', () => {
            if (typeof window.fetchStreamLiveList === 'function') window.fetchStreamLiveList();
        });
    }

    const fetchStreamLiveBtn = document.getElementById('fetchStreamLiveBtn');
    if (fetchStreamLiveBtn) {
        fetchStreamLiveBtn.addEventListener('click', () => {
            const query = document.getElementById('streamLiveTitle').value.trim();
            if (!query) return alert("Lütfen aramak için bir içerik adı girin!");
            currentFetchType = 'StreamLive';
            const streamLiveType = document.getElementById('streamLiveContentType').value;
            const type = (streamLiveType === 'Movie' || streamLiveType === 'MOVIE') ? 'movie' : 'series';
            const sourceRadio = document.querySelector('input[name="streamLiveSource"]:checked');
            const source = sourceRadio ? sourceRadio.value : 'tvmaze';
            searchMetadata(query, type, source);
        });

        const streamLiveTitleInput = document.getElementById('streamLiveTitle');
        if (streamLiveTitleInput) {
            streamLiveTitleInput.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    fetchStreamLiveBtn.click();
                }
            });
        }
    }

    const streamLiveImageInput = document.getElementById('streamLiveImage');
    if (streamLiveImageInput) {
        streamLiveImageInput.addEventListener('change', function () {
            if (this.files && this.files[0]) {
                const reader = new FileReader();
                reader.onload = (e) => updatePosterPreview('streamLive', e.target.result);
                reader.readAsDataURL(this.files[0]);
            }
        });
    }

    const streamLiveImageUrlInput = document.getElementById('streamLiveImageUrl');
    if (streamLiveImageUrlInput) {
        streamLiveImageUrlInput.addEventListener('input', function () {
            const url = this.value.trim();
            if (url) {
                updatePosterPreview('streamLive', url);
            } else {
                updatePosterPreview('streamLive', null);
            }
        });
    }

    const streamLiveFileInput = document.getElementById('streamLiveFile');
    if (streamLiveFileInput) {
        streamLiveFileInput.addEventListener('change', function () {
            if (this.files && this.files[0]) {
                const file = this.files[0];
                try {
                    const tempVideo = document.createElement('video');
                    tempVideo.preload = 'metadata';
                    tempVideo.onloadedmetadata = function () {
                        window.URL.revokeObjectURL(tempVideo.src);
                        if (tempVideo.duration && !isNaN(tempVideo.duration) && tempVideo.duration > 0) {
                            const minutes = Math.ceil(tempVideo.duration / 60);
                            const durationInput = document.getElementById('streamLiveDuration');
                            if (durationInput) {
                                durationInput.value = minutes;
                            }
                        }
                    };
                    tempVideo.onerror = function () {
                        window.URL.revokeObjectURL(tempVideo.src);
                    };
                    tempVideo.src = URL.createObjectURL(file);
                } catch (err) {
                    console.warn("Could not calculate video duration client-side:", err);
                }
            }
        });
    }

    function formatDateTimeLocal(timestamp) {
        if (!timestamp) return '';
        const date = new Date(timestamp);
        const pad = (n) => String(n).padStart(2, '0');
        return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
    }

    function updateStartTimeMinConstraint() {
        const startInput = document.getElementById('streamLiveStartTime');
        if (!startInput) return;
        const now = new Date();
        const pad = (n) => String(n).padStart(2, '0');
        const minStr = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`;
        startInput.min = minStr;
    }

    const startInputEl = document.getElementById('streamLiveStartTime');
    if (startInputEl) {
        startInputEl.addEventListener('focus', updateStartTimeMinConstraint);
        startInputEl.addEventListener('click', updateStartTimeMinConstraint);
        updateStartTimeMinConstraint();
    }

    function resetStreamLiveForm() {
        if (streamLiveForm) streamLiveForm.reset();
        if (document.getElementById('streamLivePlatform')) document.getElementById('streamLivePlatform').value = 'WDI';
        const editIdInput = document.getElementById('streamLiveEditingId');
        if (editIdInput) editIdInput.value = '';
        const statusBanner = document.getElementById('streamLiveFormStatus');
        if (statusBanner) statusBanner.style.display = 'none';
        const submitBtn = document.getElementById('btnScheduleStreamLive');
        if (submitBtn) submitBtn.innerHTML = '<i class="fas fa-calendar-plus"></i> YAYINI PLANLA VE YÜKLE';
        const cancelBtn = document.getElementById('btnCancelStreamLiveEdit');
        if (cancelBtn) cancelBtn.style.display = 'none';
        updatePosterPreview('streamLive', null);
        if (btnClearStreamLiveSelected) btnClearStreamLiveSelected.click();
        const containers = streamLiveForm ? streamLiveForm.querySelectorAll('.premium-file-input') : [];
        containers.forEach(c => {
            c.classList.remove('has-file');
            const span = c.querySelector('.file-name');
            if (span) span.innerText = 'Dosya seçilmedi';
        });
        updateStartTimeMinConstraint();
    }
    window.resetStreamLiveForm = resetStreamLiveForm;

    const cancelEditBtn = document.getElementById('btnCancelStreamLiveEdit');
    if (cancelEditBtn) {
        cancelEditBtn.addEventListener('click', function () {
            resetStreamLiveForm();
        });
    }

    if (streamLiveForm) {
        streamLiveForm.addEventListener('submit', function (e) {
            e.preventDefault();

            const editingId = document.getElementById('streamLiveEditingId') ? document.getElementById('streamLiveEditingId').value : '';
            const isEditMode = !!editingId;

            const file = streamLiveFileInput && streamLiveFileInput.files ? streamLiveFileInput.files[0] : null;
            const contentId = streamLiveContentId.value;

            if (!isEditMode && !file && !contentId) {
                alert('Lütfen sunucuya yüklenecek bir video dosyası seçiniz VEYA arama kutusundan sunucudaki bir içeriği seçiniz.');
                return;
            }

            const startTimeVal = document.getElementById('streamLiveStartTime').value;
            if (!startTimeVal) {
                alert('Lütfen başlangıç tarihi ve saati seçiniz.');
                return;
            }

            const selectedTime = new Date(startTimeVal).getTime();
            if (selectedTime < Date.now() - 60000) {
                let isSameTime = false;
                if (isEditMode && window.currentStreamLiveList) {
                    const orig = window.currentStreamLiveList.find(x => x.id === editingId);
                    if (orig && orig.scheduledStartTime) {
                        isSameTime = Math.abs(orig.scheduledStartTime - selectedTime) < 60000;
                    }
                }
                if (!isSameTime) {
                    alert('Yayın Başlangıç Tarihi & Saati şu anki tarih ve saatten önce olamaz! Lütfen ileri bir tarih seçiniz.');
                    document.getElementById('streamLiveStartTime').focus();
                    return;
                }
            }

            const title = document.getElementById('streamLiveTitle').value.trim();
            if (!title) {
                alert('Lütfen yayın başlığı giriniz.');
                return;
            }

            const formData = new FormData();
            formData.append('title', title);
            formData.append('description', document.getElementById('streamLiveDescription').value.trim());
            formData.append('contentType', streamLiveContentType.value);
            formData.append('platform', document.getElementById('streamLivePlatform') ? document.getElementById('streamLivePlatform').value : 'WDI');
            formData.append('scheduledStartTime', startTimeVal);
            formData.append('durationMinutes', parseInt(document.getElementById('streamLiveDuration').value) || 120);

            if (contentId) {
                formData.append('contentId', contentId);
            }

            if (file) {
                formData.append('file', file);
            }

            const imgFile = streamLiveImageInput && streamLiveImageInput.files ? streamLiveImageInput.files[0] : null;
            if (imgFile) {
                formData.append('image', imgFile);
            }

            const imgUrl = streamLiveImageUrlInput ? streamLiveImageUrlInput.value.trim() : '';
            if (imgUrl) {
                formData.append('imageUrl', imgUrl);
            }

            const submitBtn = document.getElementById('btnScheduleStreamLive');
            const targetUrl = isEditMode ? `/admin/streamlive/update/${editingId}` : '/admin/streamlive/schedule';
            const actionText = isEditMode ? 'güncellendi' : 'planlandı';

            if (file) {
                uploadDataWithProgress(targetUrl, formData, 'streamLiveForm', 'progressWrapperStreamLive', 'progressBarStreamLive', 'percentStreamLive', async () => {
                    alert(`StreamLive yayını başarıyla ${actionText}!`);
                    resetStreamLiveForm();
                    if (typeof window.fetchStreamLiveList === 'function') window.fetchStreamLiveList();
                });
            } else {
                submitBtn.disabled = true;
                submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Kaydediliyor...';

                fetch(targetUrl, {
                    method: 'POST',
                    body: formData
                })
                .then(r => r.json())
                .then(data => {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = isEditMode ? '<i class="fas fa-save"></i> YAYINI GÜNCELLE' : '<i class="fas fa-calendar-plus"></i> YAYINI PLANLA VE YÜKLE';
                    if (data.success) {
                        alert(`StreamLive yayını başarıyla ${actionText}!`);
                        resetStreamLiveForm();
                        if (typeof window.fetchStreamLiveList === 'function') window.fetchStreamLiveList();
                    } else {
                        alert('Hata: ' + (data.message || 'İşlem gerçekleştirilemedi.'));
                    }
                })
                .catch(err => {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = isEditMode ? '<i class="fas fa-save"></i> YAYINI GÜNCELLE' : '<i class="fas fa-calendar-plus"></i> YAYINI PLANLA VE YÜKLE';
                    alert('İstek gönderilirken hata oluştu: ' + err);
                });
            }
        });
    }

    window.renderStreamLiveList = function () {
        const tbody = document.getElementById('streamLiveTableBody');
        if (!tbody) return;
        const list = window.currentStreamLiveList || [];
        const filterEl = document.getElementById('streamLivePlatformFilter');
        const filterVal = filterEl ? filterEl.value : 'ALL';

        const filtered = (filterVal === 'ALL')
            ? list
            : list.filter(x => (x.platform || 'WDI') === filterVal || x.platform === 'ALL');

        tbody.innerHTML = '';
        if (!filtered || filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #888;">Henüz planlanmış bir StreamLive yayını yok.</td></tr>';
            return;
        }

        filtered.forEach(item => {
            const tr = document.createElement('tr');
            const startTimeStr = item.scheduledStartTime ? new Date(item.scheduledStartTime).toLocaleString('tr-TR') : '-';
            const typeLabel = item.contentType === 'MOVIE' ? 'Film' : 'Dizi Bölümü';

            let platBadge = '<span style="font-size: 11px; padding: 2px 7px; border-radius: 4px; font-weight: 600; background: rgba(30,215,96,0.18); color: #1ed760; border: 1px solid rgba(30,215,96,0.35);">WDI</span>';
            if (item.platform === 'BLDIZI') {
                platBadge = '<span style="font-size: 11px; padding: 2px 7px; border-radius: 4px; font-weight: 600; background: rgba(255,64,129,0.18); color: #ff4081; border: 1px solid rgba(255,64,129,0.35);">BLD</span>';
            } else if (item.platform === 'ALL') {
                platBadge = '<span style="font-size: 11px; padding: 2px 7px; border-radius: 4px; font-weight: 600; background: rgba(41,121,255,0.18); color: #2979ff; border: 1px solid rgba(41,121,255,0.35);">Ortak</span>';
            }

            let statusBadge = '<span class="status-badge" style="background: rgba(255,255,255,0.1); color: #ccc;">Planlandı</span>';
            if (item.status === 'LIVE') {
                statusBadge = '<span class="status-badge" style="background: rgba(255,45,85,0.2); color: #ff2d55; border: 1px solid rgba(255,45,85,0.4);"><i class="fas fa-broadcast-tower"></i> Canlı</span>';
            } else if (item.status === 'ENDED') {
                statusBadge = '<span class="status-badge" style="background: rgba(0,230,118,0.15); color: #00e676;">Sona Erdi</span>';
            }

            const watchUrl = item.platform === 'BLDIZI' ? 'http://localhost:8082/streamlive' : '/streamlive';

            tr.innerHTML = `
                <td><strong>${escapeHtml(item.title || '')}</strong><br><small style="color: #888;">${item.contentName ? escapeHtml(item.contentName) : ''}</small></td>
                <td>${platBadge}</td>
                <td><span style="font-size: 11px; padding: 2px 6px; background: rgba(255,255,255,0.1); border-radius: 4px;">${typeLabel}</span></td>
                <td>${startTimeStr}</td>
                <td>${item.durationMinutes || 0} dk</td>
                <td>${statusBadge}</td>
                <td>
                    <a href="${watchUrl}" target="_blank" class="btn btn-sm" style="background: rgba(30,215,96,0.15); color: #1ed760; border: 1px solid rgba(30,215,96,0.3); text-decoration: none;">
                        <i class="fas fa-external-link-alt"></i> İzle
                    </a>
                </td>
                <td>
                    <div style="display: flex; gap: 6px; align-items: center;">
                        <button class="btn btn-sm" style="background: rgba(33,150,243,0.15); color: #2196f3; border: 1px solid rgba(33,150,243,0.3);" onclick="editStreamLiveItem('${item.id}')">
                            <i class="fas fa-edit"></i> Düzenle
                        </button>
                        <button class="btn btn-sm btn-danger" onclick="deleteStreamLiveItem('${item.id}')">
                            <i class="fas fa-trash"></i> Sil
                        </button>
                    </div>
                </td>
            `;
            tbody.appendChild(tr);
        });
    };

    window.fetchStreamLiveList = function () {
        fetch('/admin/streamlive/list')
            .then(r => r.json())
            .then(list => {
                window.currentStreamLiveList = list || [];
                window.renderStreamLiveList();
            })
            .catch(err => console.error('Fetch stream live list error:', err));
    };

    const platFilterEl = document.getElementById('streamLivePlatformFilter');
    if (platFilterEl) {
        platFilterEl.addEventListener('change', () => {
            if (typeof window.renderStreamLiveList === 'function') window.renderStreamLiveList();
        });
    }

    window.editStreamLiveItem = function (id) {
        const list = window.currentStreamLiveList || [];
        const item = list.find(x => x.id === id);
        if (item) {
            populateStreamLiveEdit(item);
        } else {
            fetch(`/admin/streamlive/${id}`)
                .then(r => r.json())
                .then(data => populateStreamLiveEdit(data))
                .catch(err => alert('Yayın bilgisi yüklenemedi: ' + err));
        }
    };

    function populateStreamLiveEdit(item) {
        if (!item) return;

        const editIdInput = document.getElementById('streamLiveEditingId');
        if (editIdInput) editIdInput.value = item.id;

        const titleInput = document.getElementById('streamLiveTitle');
        if (titleInput) titleInput.value = item.title || '';

        const typeSelect = document.getElementById('streamLiveContentType');
        if (typeSelect) typeSelect.value = item.contentType || 'Movie';

        const platformSelect = document.getElementById('streamLivePlatform');
        if (platformSelect && item.platform) platformSelect.value = item.platform;

        const durationInput = document.getElementById('streamLiveDuration');
        if (durationInput) durationInput.value = item.durationMinutes || 120;

        const startInput = document.getElementById('streamLiveStartTime');
        if (startInput && item.scheduledStartTime) {
            startInput.value = formatDateTimeLocal(item.scheduledStartTime);
        }

        const descInput = document.getElementById('streamLiveDescription');
        if (descInput) descInput.value = item.description || '';

        const imageUrlInput = document.getElementById('streamLiveImageUrl');
        if (imageUrlInput) imageUrlInput.value = item.posterUrl || '';

        if (item.posterUrl) {
            updatePosterPreview('streamLive', item.posterUrl);
        }

        if (item.contentId) {
            const contentIdInput = document.getElementById('streamLiveContentId');
            if (contentIdInput) contentIdInput.value = item.contentId;
            const badge = document.getElementById('streamLiveSelectedBadge');
            const text = document.getElementById('streamLiveSelectedText');
            if (badge && text) {
                text.textContent = item.contentName || item.title || 'Mevcut İçerik';
                badge.style.display = 'flex';
            }
        }

        const statusBanner = document.getElementById('streamLiveFormStatus');
        const modeText = document.getElementById('streamLiveFormModeText');
        if (statusBanner) statusBanner.style.display = 'flex';
        if (modeText) modeText.textContent = item.title || 'Yayın Düzenleme';

        const submitBtn = document.getElementById('btnScheduleStreamLive');
        if (submitBtn) {
            submitBtn.innerHTML = '<i class="fas fa-save"></i> YAYINI GÜNCELLE';
        }
        const cancelBtn = document.getElementById('btnCancelStreamLiveEdit');
        if (cancelBtn) cancelBtn.style.display = 'inline-block';

        const formCard = document.getElementById('streamLiveForm');
        if (formCard) formCard.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    window.deleteStreamLiveItem = function (id) {
        if (!confirm('Bu yayını silmek istediğinize emin misiniz? Varsa canlı sohbet mesajları da silinecektir.')) {
            return;
        }
        fetch(`/admin/streamlive/${id}`, { method: 'DELETE' })
            .then(r => r.json())
            .then(data => {
                if (data.success) {
                    if (typeof window.fetchStreamLiveList === 'function') window.fetchStreamLiveList();
                } else {
                    alert('Hata: ' + (data.message || 'Silinemedi.'));
                }
            })
            .catch(err => alert('Silme işleminde hata oluştu: ' + err));
    };
});

    // Cast Sync Handler with Real-time Progress, Percentage & Stop Control
    const btnSyncAllCast = document.getElementById('btnSyncAllCast');
    const btnStopSyncCast = document.getElementById('btnStopSyncCast');
    const castSyncProgressContainer = document.getElementById('castSyncProgressContainer');
    const castSyncStatusText = document.getElementById('castSyncStatusText');
    const castSyncPercentText = document.getElementById('castSyncPercentText');
    const castSyncProgressBar = document.getElementById('castSyncProgressBar');
    const castSyncDetailText = document.getElementById('castSyncDetailText');

    let syncPollTimer = null;

    function updateCastSyncUi(progress) {
        if (!castSyncProgressContainer) return;

        const isRunning = progress.status === 'running' || progress.status === 'stopping' || progress.isSyncing || progress.syncing;

        if (isRunning) {
            castSyncProgressContainer.style.display = 'block';
            if (btnSyncAllCast) {
                btnSyncAllCast.disabled = true;
                btnSyncAllCast.innerHTML = '<i class="fas fa-spinner fa-spin" style="margin-right: 8px;"></i> Senkronize Ediliyor...';
            }
            if (btnStopSyncCast) {
                btnStopSyncCast.style.display = 'inline-flex';
                if (progress.status === 'stopping') {
                    btnStopSyncCast.disabled = true;
                    btnStopSyncCast.innerHTML = '<i class="fas fa-spinner fa-spin" style="margin-right: 8px;"></i> Durduruluyor...';
                } else {
                    btnStopSyncCast.disabled = false;
                    btnStopSyncCast.innerHTML = '<i class="fas fa-stop-circle" style="margin-right: 8px;"></i> Senkronizasyonu Durdur';
                }
            }
            if (castSyncPercentText) castSyncPercentText.textContent = `%${progress.percent || 0}`;
            if (castSyncProgressBar) {
                castSyncProgressBar.style.width = `${progress.percent || 0}%`;
                castSyncProgressBar.style.background = 'linear-gradient(90deg, #3498db, #2ecc71)';
            }
            if (castSyncStatusText) {
                if (progress.phase === 'photos') {
                    castSyncStatusText.textContent = progress.currentItem ? `Fotoğraf İndiriliyor: ${progress.currentItem}` : 'Eksik Fotoğraflar İndiriliyor...';
                } else if (progress.phase === 'productions') {
                    castSyncStatusText.textContent = progress.currentItem ? `İşleniyor: ${progress.currentItem}` : 'Yapımlar Taranıyor...';
                } else {
                    castSyncStatusText.textContent = progress.currentItem || 'Senkronize Ediliyor...';
                }
                castSyncStatusText.style.color = '#3498db';
            }
            if (castSyncDetailText) {
                if (progress.phase === 'photos') {
                    if (progress.total > 0) {
                        castSyncDetailText.textContent = `${progress.current || 0} / ${progress.total} eksik oyuncu fotoğrafı indiriliyor...`;
                    } else {
                        castSyncDetailText.textContent = 'Mevcut arşiv taranıyor, eksik fotoğraflar tespit ediliyor...';
                    }
                } else if (progress.phase === 'productions') {
                    castSyncDetailText.textContent = `${progress.current || 0} / ${progress.total || 0} yapım incelendi (${progress.moviesSynced || 0} film, ${progress.seriesSynced || 0} dizi güncellendi)`;
                } else {
                    castSyncDetailText.textContent = 'Senkronizasyon hazırlanıyor, lütfen bekleyin...';
                }
            }
        } else if (progress.status === 'completed') {
            castSyncProgressContainer.style.display = 'block';
            if (btnStopSyncCast) btnStopSyncCast.style.display = 'none';
            if (castSyncPercentText) castSyncPercentText.textContent = '%100';
            if (castSyncProgressBar) {
                castSyncProgressBar.style.width = '100%';
                castSyncProgressBar.style.background = '#2ecc71';
            }
            if (castSyncStatusText) {
                castSyncStatusText.textContent = 'Senkronizasyon Başarıyla Tamamlandı!';
                castSyncStatusText.style.color = '#2ecc71';
            }
            if (castSyncDetailText) {
                castSyncDetailText.textContent = progress.message || `Toplam ${progress.total || 0} yapım tarandı.`;
            }
            if (btnSyncAllCast) {
                btnSyncAllCast.disabled = false;
                btnSyncAllCast.innerHTML = '<i class="fas fa-check" style="margin-right: 8px;"></i> Yeniden Senkronize Et';
            }
        } else if (progress.status === 'stopped') {
            castSyncProgressContainer.style.display = 'block';
            if (btnStopSyncCast) btnStopSyncCast.style.display = 'none';
            if (castSyncStatusText) {
                castSyncStatusText.textContent = 'Senkronizasyon Durduruldu.';
                castSyncStatusText.style.color = '#e67e22';
            }
            if (castSyncDetailText) {
                castSyncDetailText.textContent = progress.message || 'Kullanıcı tarafından durduruldu.';
            }
            if (btnSyncAllCast) {
                btnSyncAllCast.disabled = false;
                btnSyncAllCast.innerHTML = '<i class="fas fa-sync" style="margin-right: 8px;"></i> Yeniden Senkronize Et';
            }
        } else if (progress.status === 'error') {
            castSyncProgressContainer.style.display = 'block';
            if (btnStopSyncCast) btnStopSyncCast.style.display = 'none';
            if (castSyncStatusText) {
                castSyncStatusText.textContent = 'Hata: ' + (progress.message || 'Senkronizasyon başarısız.');
                castSyncStatusText.style.color = '#e74c3c';
            }
            if (btnSyncAllCast) {
                btnSyncAllCast.disabled = false;
                btnSyncAllCast.innerHTML = '<i class="fas fa-sync" style="margin-right: 8px;"></i> Tekrar Dene';
            }
        }
    }

    async function pollCastSyncProgress() {
        try {
            const res = await fetch('/admin/sync-all-cast/progress');
            if (!res.ok) return;
            const progress = await res.json();
            updateCastSyncUi(progress);

            const isRunning = progress.status === 'running' || progress.status === 'stopping' || progress.isSyncing || progress.syncing;
            if (isRunning) {
                syncPollTimer = setTimeout(pollCastSyncProgress, 1000);
            } else {
                if (syncPollTimer) clearTimeout(syncPollTimer);
            }
        } catch (e) {
            console.warn("Cast sync progress poll error:", e);
        }
    }

    if (btnSyncAllCast) {
        // Check if sync was already running when page loaded
        pollCastSyncProgress();

        btnSyncAllCast.addEventListener('click', async function () {
            if (!confirm("Veritabanındaki tüm film ve dizilerin oyuncu kadrosu TMDB ve TVMaze üzerinden taranıp güncellenecektir. Bu işlem arka planda yürütülecek ve ilerleme yüzdesi canlı gösterilecektir. Başlatmak istiyor musunuz?")) {
                return;
            }

            btnSyncAllCast.disabled = true;
            btnSyncAllCast.innerHTML = '<i class="fas fa-spinner fa-spin" style="margin-right: 8px;"></i> Başlatılıyor...';
            if (btnStopSyncCast) {
                btnStopSyncCast.style.display = 'inline-flex';
                btnStopSyncCast.disabled = false;
                btnStopSyncCast.innerHTML = '<i class="fas fa-stop-circle" style="margin-right: 8px;"></i> Senkronizasyonu Durdur';
            }
            if (castSyncProgressContainer) castSyncProgressContainer.style.display = 'block';
            if (castSyncProgressBar) {
                castSyncProgressBar.style.width = '0%';
                castSyncProgressBar.style.background = 'linear-gradient(90deg, #3498db, #2ecc71)';
            }
            if (castSyncPercentText) castSyncPercentText.textContent = '%0';
            if (castSyncStatusText) {
                castSyncStatusText.textContent = 'Senkronizasyon Başlatılıyor...';
                castSyncStatusText.style.color = '#3498db';
            }

            try {
                const res = await fetch('/admin/sync-all-cast', { method: 'POST' });
                if (!res.ok) throw new Error(await res.text());
                if (syncPollTimer) clearTimeout(syncPollTimer);
                pollCastSyncProgress();
            } catch (err) {
                console.error("Cast Sync Error:", err);
                alert("Senkronizasyon başlatılamadı: " + (err.message || err));
                btnSyncAllCast.disabled = false;
                btnSyncAllCast.innerHTML = '<i class="fas fa-sync" style="margin-right: 8px;"></i> Tüm Oyuncuları Senkronize Et';
                if (btnStopSyncCast) btnStopSyncCast.style.display = 'none';
            }
        });
    }

    if (btnStopSyncCast) {
        btnStopSyncCast.addEventListener('click', async function () {
            if (!confirm("Oyuncu senkronizasyonu durdurulsun mu? O ana kadar kaydedilen oyuncular ve indirilen fotoğraflar korunacaktır.")) {
                return;
            }
            btnStopSyncCast.disabled = true;
            btnStopSyncCast.innerHTML = '<i class="fas fa-spinner fa-spin" style="margin-right: 8px;"></i> Durduruluyor...';
            try {
                await fetch('/admin/sync-all-cast/stop', { method: 'POST' });
                if (syncPollTimer) clearTimeout(syncPollTimer);
                setTimeout(pollCastSyncProgress, 200);
            } catch (err) {
                console.error("Cast Stop Error:", err);
            }
        });
    }



// ==========================================
// CANLI PERFORMANS & METRIKLER (MONITORING)
// ==========================================
(function() {
    let perfInterval = null;
    let perfIntervalMs = 2000;
    let isPaused = false;
    let perfCpuChart = null;
    let perfJvmChart = null;
    let perfDbChart = null;
    let perfBwChart = null;
    const perfDataPoints = 60;

    function createGradient(ctx, topRgba, bottomRgba) {
        try {
            const gradient = ctx.createLinearGradient(0, 0, 0, 220);
            gradient.addColorStop(0, topRgba);
            gradient.addColorStop(1, bottomRgba || 'rgba(0,0,0,0)');
            return gradient;
        } catch (e) {
            return topRgba;
        }
    }

    function initPerfCharts() {
        if (perfCpuChart) return;
        const cpuEl = document.getElementById('perfCpuChart');
        const jvmEl = document.getElementById('perfJvmChart');
        const dbEl = document.getElementById('perfDbChart');
        const bwEl = document.getElementById('perfBwChart');
        if (!cpuEl || !jvmEl || !dbEl || !bwEl || typeof Chart === 'undefined') return;

        const cpuCtx = cpuEl.getContext('2d');
        const jvmCtx = jvmEl.getContext('2d');
        const dbCtx = dbEl.getContext('2d');
        const bwCtx = bwEl.getContext('2d');

        const baseOptions = {
            responsive: true,
            maintainAspectRatio: false,
            animation: { duration: 0 },
            interaction: { mode: 'index', intersect: false },
            elements: { point: { radius: 0, hoverRadius: 4 } },
            scales: {
                x: { display: false },
                y: {
                    border: { dash: [4, 4], color: 'rgba(255,255,255,0.06)' },
                    grid: { color: 'rgba(255,255,255,0.04)' },
                    ticks: { color: '#888', font: { family: "'Montserrat', sans-serif", size: 10 } }
                }
            },
            plugins: {
                legend: {
                    position: 'top',
                    align: 'end',
                    labels: { color: '#aaa', boxWidth: 10, font: { family: "'Montserrat', sans-serif", size: 11 } }
                },
                tooltip: {
                    backgroundColor: 'rgba(15, 17, 24, 0.92)',
                    titleColor: '#fff',
                    bodyColor: '#cbd5e1',
                    borderColor: 'rgba(255,255,255,0.12)',
                    borderWidth: 1,
                    padding: 10,
                    cornerRadius: 8
                }
            }
        };

        // 1. CPU Chart
        const cpuGrad = createGradient(cpuCtx, 'rgba(0, 240, 255, 0.25)', 'rgba(0, 240, 255, 0.0)');
        perfCpuChart = new Chart(cpuCtx, {
            type: 'line',
            data: {
                labels: Array(perfDataPoints).fill(''),
                datasets: [
                    {
                        label: 'Sistem CPU (%)',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#00f0ff',
                        backgroundColor: cpuGrad,
                        borderWidth: 2,
                        fill: true,
                        tension: 0.38
                    },
                    {
                        label: 'JVM Islem (%)',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#38bdf8',
                        backgroundColor: 'transparent',
                        borderDash: [4, 4],
                        borderWidth: 1.5,
                        fill: false,
                        tension: 0.38
                    }
                ]
            },
            options: {
                ...baseOptions,
                scales: {
                    ...baseOptions.scales,
                    y: { ...baseOptions.scales.y, min: 0, max: 100 }
                }
            }
        });

        // 2. JVM Heap Chart
        const jvmGrad = createGradient(jvmCtx, 'rgba(168, 85, 247, 0.25)', 'rgba(168, 85, 247, 0.0)');
        perfJvmChart = new Chart(jvmCtx, {
            type: 'line',
            data: {
                labels: Array(perfDataPoints).fill(''),
                datasets: [
                    {
                        label: 'Kullanilan Heap (MB)',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#a855f7',
                        backgroundColor: jvmGrad,
                        borderWidth: 2,
                        fill: true,
                        tension: 0.38
                    },
                    {
                        label: 'Toplam Ayrilan (MB)',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#c084fc',
                        backgroundColor: 'transparent',
                        borderDash: [3, 3],
                        borderWidth: 1.5,
                        fill: false,
                        tension: 0.38
                    }
                ]
            },
            options: baseOptions
        });

        // 3. HikariCP DB Pool Chart
        const dbGrad = createGradient(dbCtx, 'rgba(16, 185, 129, 0.25)', 'rgba(16, 185, 129, 0.0)');
        perfDbChart = new Chart(dbCtx, {
            type: 'line',
            data: {
                labels: Array(perfDataPoints).fill(''),
                datasets: [
                    {
                        label: 'Aktif Baglanti',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#10b981',
                        backgroundColor: dbGrad,
                        borderWidth: 2,
                        fill: true,
                        tension: 0.2
                    },
                    {
                        label: 'Bosta (Idle)',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#64748b',
                        backgroundColor: 'transparent',
                        borderDash: [3, 3],
                        borderWidth: 1.5,
                        fill: false,
                        tension: 0.2
                    }
                ]
            },
            options: {
                ...baseOptions,
                scales: {
                    ...baseOptions.scales,
                    y: { ...baseOptions.scales.y, min: 0, ticks: { stepSize: 5, color: '#888' } }
                }
            }
        });

        // 4. Bandwidth Chart
        const bwGrad = createGradient(bwCtx, 'rgba(245, 158, 11, 0.25)', 'rgba(245, 158, 11, 0.0)');
        perfBwChart = new Chart(bwCtx, {
            type: 'line',
            data: {
                labels: Array(perfDataPoints).fill(''),
                datasets: [
                    {
                        label: 'Trafik (Mbps)',
                        data: Array(perfDataPoints).fill(0),
                        borderColor: '#f59e0b',
                        backgroundColor: bwGrad,
                        borderWidth: 2,
                        fill: true,
                        tension: 0.38
                    }
                ]
            },
            options: {
                ...baseOptions,
                scales: {
                    ...baseOptions.scales,
                    y: { ...baseOptions.scales.y, min: 0 }
                }
            }
        });
    }

    const escapeHtml = (unsafe) => {
        if (!unsafe) return '';
        return String(unsafe).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;").replace(/'/g, "&#039;");
    };

    window.fetchPerformanceMetrics = function (force) {
        const spinner = document.getElementById('perfRefreshSpinner');
        if (spinner && force) spinner.classList.add('fa-spin');

        fetch('/admin/performance-metrics')
            .then(res => res.json())
            .then(data => {
                if (spinner) spinner.classList.remove('fa-spin');
                if (data.error) {
                    console.error("Perf metrics error:", data.error);
                    return;
                }

                // 1. CPU
                const cpu = data.cpu || {};
                const cpuVal = (cpu.systemPercent !== undefined) ? cpu.systemPercent : 0;
                const cpuProcVal = (cpu.processPercent !== undefined) ? cpu.processPercent : 0;
                const cpuEl = document.getElementById('perfCpuVal');
                const cpuBar = document.getElementById('perfCpuBar');
                const cpuProcEl = document.getElementById('perfCpuProcessVal');
                const cpuCoresEl = document.getElementById('perfCpuCoresVal');
                if (cpuEl) cpuEl.textContent = cpuVal.toFixed(1);
                if (cpuBar) cpuBar.style.width = Math.min(100, cpuVal) + '%';
                if (cpuProcEl) cpuProcEl.textContent = cpuProcVal.toFixed(1) + '%';
                if (cpuCoresEl) cpuCoresEl.textContent = (cpu.cores || '--') + ' Cekirdek';

                // 2. JVM Heap
                const jvm = data.jvm || {};
                const jvmPercent = (jvm.heapPercent !== undefined) ? jvm.heapPercent : 0;
                const jvmPercentEl = document.getElementById('perfJvmPercentVal');
                const jvmBar = document.getElementById('perfJvmBar');
                const jvmUsedEl = document.getElementById('perfJvmUsedVal');
                const jvmMaxEl = document.getElementById('perfJvmMaxVal');
                if (jvmPercentEl) jvmPercentEl.textContent = jvmPercent.toFixed(1);
                if (jvmBar) {
                    jvmBar.style.width = Math.min(100, jvmPercent) + '%';
                    jvmBar.style.background = (jvmPercent > 85) ? '#ef4444' : (jvmPercent > 70 ? '#f59e0b' : '#a855f7');
                    jvmBar.style.boxShadow = '0 0 10px ' + jvmBar.style.background;
                }
                if (jvmUsedEl) jvmUsedEl.textContent = (jvm.heapUsedMb || '--') + ' MB';
                if (jvmMaxEl) jvmMaxEl.textContent = (jvm.heapMaxMb || '--') + ' MB';

                // 3. HikariCP DB Pool
                const dbPool = data.dbPool || {};
                const dbActive = dbPool.active || 0;
                const dbMax = dbPool.maxPoolSize || 30;
                const dbActiveEl = document.getElementById('perfDbActiveVal');
                const dbMaxEl = document.getElementById('perfDbMaxVal');
                const dbBar = document.getElementById('perfDbBar');
                const dbIdleEl = document.getElementById('perfDbIdleVal');
                const dbAwaitingEl = document.getElementById('perfDbAwaitingVal');
                const awaitingBadge = document.getElementById('perfAwaitingBadge');
                const dbHealthBadge = document.getElementById('perfDbHealthBadge');

                if (dbActiveEl) dbActiveEl.textContent = dbActive;
                if (dbMaxEl) dbMaxEl.textContent = dbMax;
                if (dbBar) {
                    const usage = dbPool.usagePercent || 0;
                    dbBar.style.width = Math.min(100, usage) + '%';
                    dbBar.style.background = (dbPool.awaiting > 0 || usage > 85) ? '#ef4444' : (usage > 65 ? '#f59e0b' : '#10b981');
                    dbBar.style.boxShadow = '0 0 10px ' + dbBar.style.background;
                }
                if (dbIdleEl) dbIdleEl.textContent = dbPool.idle || 0;
                if (dbAwaitingEl) dbAwaitingEl.textContent = dbPool.awaiting || 0;
                if (awaitingBadge) {
                    if (dbPool.awaiting > 0) {
                        awaitingBadge.style.background = 'rgba(239, 68, 68, 0.2)';
                        awaitingBadge.style.color = '#ef4444';
                        awaitingBadge.innerHTML = '<i class="fas fa-triangle-exclamation"></i> KUYRUK: ' + dbPool.awaiting;
                    } else {
                        awaitingBadge.style.background = 'rgba(16, 185, 129, 0.15)';
                        awaitingBadge.style.color = '#34d399';
                        awaitingBadge.innerHTML = '<i class="fas fa-check-circle"></i> Kuyruk Yok (0)';
                    }
                }
                if (dbHealthBadge) {
                    if (dbPool.awaiting > 0) {
                        dbHealthBadge.className = 'perf-status-badge critical';
                        dbHealthBadge.innerHTML = '<span class="perf-status-dot"></span> DARBOGAZ ALARMI';
                    } else {
                        dbHealthBadge.className = 'perf-status-badge healthy';
                        dbHealthBadge.innerHTML = '<span class="perf-status-dot"></span> HAVUZ STABIL';
                    }
                }

                // 4. Threads & Bandwidth
                const bw = (data.bandwidthMbps !== undefined) ? data.bandwidthMbps : 0;
                const bwEl = document.getElementById('perfBwVal');
                const bwBar = document.getElementById('perfBwBar');
                const liveThEl = document.getElementById('perfLiveThreadsVal');
                const peakThEl = document.getElementById('perfPeakThreadsVal');
                if (bwEl) bwEl.textContent = bw.toFixed(2);
                if (bwBar) bwBar.style.width = Math.min(100, Math.max(10, bw * 10)) + '%';
                const threads = data.threads || {};
                if (liveThEl) liveThEl.textContent = threads.liveCount || '--';
                if (peakThEl) peakThEl.textContent = threads.peakCount || '--';

                // 5. Peer BL Dizi status
                const peer = data.peerBlDizi || {};
                const peerBadge = document.getElementById('perfPeerBadge');
                if (peerBadge) {
                    if (peer.online) {
                        peerBadge.className = 'perf-status-badge healthy';
                        peerBadge.innerHTML = '<span class="perf-status-dot"></span> CEVRIMICI (' + peer.latencyMs + ' ms)';
                    } else {
                        peerBadge.className = 'perf-status-badge critical';
                        peerBadge.innerHTML = '<span class="perf-status-dot"></span> CEVRIMDISI';
                    }
                }

                // 6. Uptime, RAM, GC
                const uptimeEl = document.getElementById('perfUptimeVal');
                const physRamEl = document.getElementById('perfPhysicalRamVal');
                const gcCountEl = document.getElementById('perfGcCountVal');
                const gcTimeEl = document.getElementById('perfGcTimeVal');
                if (uptimeEl) uptimeEl.textContent = data.uptimeFormatted || '--';
                const ram = data.ram || {};
                if (physRamEl) physRamEl.textContent = (ram.usedMb || '--') + ' MB / ' + (ram.totalMb || '--') + ' MB (%' + (ram.percent || 0) + ')';
                const gc = data.gc || {};
                if (gcCountEl) gcCountEl.textContent = (gc.count || 0) + ' Kez';
                if (gcTimeEl) gcTimeEl.textContent = (gc.timeMs || 0) + ' ms';

                // 7. Overall Diagnostic Badge & Alerts
                const overallBadge = document.getElementById('perfOverallBadge');
                const overallText = document.getElementById('perfOverallText');
                const alertsContainer = document.getElementById('perfAlertsContainer');
                const alerts = data.alerts || [];

                if (alerts.length > 0) {
                    if (overallBadge) {
                        const isCritical = alerts.some(a => a.level === 'danger');
                        overallBadge.className = 'perf-status-badge ' + (isCritical ? 'critical' : 'warning');
                    }
                    if (overallText) overallText.textContent = alerts.length + ' UYARI TESPIT EDILDI';

                    if (alertsContainer) {
                        alertsContainer.style.display = 'block';
                        alertsContainer.innerHTML = alerts.map(a => `
                            <div class="perf-panel" style="padding: 14px 20px; margin-bottom: 12px; display: flex; align-items: center; gap: 14px; background: ${a.level === 'danger' ? 'rgba(239, 68, 68, 0.12)' : 'rgba(245, 158, 11, 0.12)'}; border-color: ${a.level === 'danger' ? 'rgba(239, 68, 68, 0.35)' : 'rgba(245, 158, 11, 0.35)'}; color: ${a.level === 'danger' ? '#f87171' : '#fbbf24'};">
                                <i class="fas fa-triangle-exclamation" style="font-size: 1.25rem;"></i>
                                <div style="font-size: 0.88rem;"><strong>${escapeHtml(a.title || 'Uyari')}:</strong> ${escapeHtml(a.message || '')}</div>
                            </div>
                        `).join('');
                    }
                } else {
                    if (!isPaused) {
                        if (overallBadge) {
                            overallBadge.className = 'perf-status-badge healthy';
                        }
                        if (overallText) overallText.textContent = 'SISTEMLER OPTIMUM';
                    }
                    if (alertsContainer) {
                        alertsContainer.style.display = 'none';
                        alertsContainer.innerHTML = '';
                    }
                }

                // 8. Caches List
                const cachesList = document.getElementById('perfCachesList');
                if (cachesList && data.caches) {
                    cachesList.innerHTML = data.caches.map(c => `
                        <div class="perf-cache-pill">
                            <i class="fas fa-microchip" style="color: #fbbf24; font-size: 0.75rem;"></i>
                            <span>${escapeHtml(c)}</span>
                        </div>
                    `).join('');
                }

                // 9. Update Charts
                if (perfCpuChart) {
                    perfCpuChart.data.datasets[0].data.shift();
                    perfCpuChart.data.datasets[0].data.push(cpuVal);
                    perfCpuChart.data.datasets[1].data.shift();
                    perfCpuChart.data.datasets[1].data.push(cpuProcVal);
                    perfCpuChart.update();
                }
                if (perfJvmChart) {
                    perfJvmChart.data.datasets[0].data.shift();
                    perfJvmChart.data.datasets[0].data.push(jvm.heapUsedMb || 0);
                    perfJvmChart.data.datasets[1].data.shift();
                    perfJvmChart.data.datasets[1].data.push(jvm.heapTotalMb || 0);
                    perfJvmChart.update();
                }
                if (perfDbChart) {
                    perfDbChart.data.datasets[0].data.shift();
                    perfDbChart.data.datasets[0].data.push(dbActive);
                    perfDbChart.data.datasets[1].data.shift();
                    perfDbChart.data.datasets[1].data.push(dbPool.idle || 0);
                    perfDbChart.update();
                }
                if (perfBwChart) {
                    perfBwChart.data.datasets[0].data.shift();
                    perfBwChart.data.datasets[0].data.push(bw);
                    perfBwChart.update();
                }
            })
            .catch(err => {
                if (spinner) spinner.classList.remove('fa-spin');
                console.error("Perf fetch error:", err);
            });
    };

    window.startPerformanceMonitoring = function () {
        initPerfCharts();
        window.fetchPerformanceMetrics(true);
        if (perfInterval) clearInterval(perfInterval);
        if (!isPaused) {
            perfInterval = setInterval(() => window.fetchPerformanceMetrics(false), perfIntervalMs);
        }
    };

    window.stopPerformanceMonitoring = function () {
        if (perfInterval) {
            clearInterval(perfInterval);
            perfInterval = null;
        }
    };

    window.setPerfInterval = function(ms, btn) {
        perfIntervalMs = ms;
        const container = document.getElementById('perfIntervalPills');
        if (container) {
            container.querySelectorAll('.perf-pill-btn').forEach(b => {
                if (b.id !== 'perfPauseBtn') b.classList.remove('active');
            });
        }
        if (btn) btn.classList.add('active');
        if (!isPaused) {
            window.startPerformanceMonitoring();
        }
    };

    window.togglePerfPause = function(btn) {
        isPaused = !isPaused;
        const overallBadge = document.getElementById('perfOverallBadge');
        const overallText = document.getElementById('perfOverallText');

        if (isPaused) {
            window.stopPerformanceMonitoring();
            if (btn) btn.innerHTML = '<i class="fas fa-play"></i>';
            if (overallBadge) overallBadge.className = 'perf-status-badge warning';
            if (overallText) overallText.textContent = 'DURAKLATILDI';
        } else {
            if (btn) btn.innerHTML = '<i class="fas fa-pause"></i>';
            window.startPerformanceMonitoring();
        }
    };

    window.clearCacheFromPerf = function () {
        if (!confirm("Tum sistem onbellegini sifirlamak istediginize emin misiniz?")) return;
        fetch('/admin/clear-cache', { method: 'POST' })
            .then(res => res.json())
            .then(data => {
                alert(data.message || "Onbellek basariyla temizlendi.");
                window.fetchPerformanceMetrics(true);
            })
            .catch(err => alert("Onbellek temizlenirken hata olustu: " + err));
    };

    /* ===========================================================
       E-POSTA YÖNETİM MERKEZİ (ADMIN MAILBOX / WEBMAIL)
       =========================================================== */
    let currentMailAccount = (window.location.hostname && window.location.hostname.toLowerCase().includes('bldizi')) ? 'bldizi' : 'whodatidols';
    let currentMailFolder = 'INBOX';
    let currentMailPage = 0;
    let currentMailTotalPages = 1;
    let currentActiveMail = null;
    let allCurrentMessages = [];
    let mailIsLightMode = true;
    let mailShowRemoteImages = false;
    let mailFolderRequest = 0;
    let mailListRequest = 0;
    let mailDetailRequest = 0;

    window.initMailbox = function () {
        const accountSelect = document.getElementById('mailAccountSelect');
        const composeSelect = document.getElementById('composeFromAccount');
        const composeButton = document.getElementById('openComposeMailModalBtn');
        if (!accountSelect || !composeSelect || !composeButton) return;

        bindMailboxEvents();
        accountSelect.onchange = () => {
            currentMailAccount = accountSelect.value;
            currentMailPage = 0;
            currentMailFolder = 'INBOX';
            allCurrentMessages = [];

            const heading = document.getElementById('currentFolderName');
            if (heading) heading.innerHTML = '<i class="fas fa-inbox"></i> Gelen Kutusu';
            const folderList = document.getElementById('mailFolderList');
            if (folderList) folderList.replaceChildren();
            const search = document.getElementById('mailSearchInput');
            if (search) search.value = '';
            window.loadMailFolders();
            window.loadMailMessages(currentMailFolder, 0);
        };

        if (accountSelect.disabled) {
            composeButton.disabled = true;
            fetch('/admin/mail/accounts?account=' + encodeURIComponent(currentMailAccount))
                .then(res => {
                    if (!res.ok) throw new Error('Posta kutuları yüklenemedi');
                    return res.json();
                })
                .then(accounts => {
                    if (!Array.isArray(accounts) || !accounts.length) {
                        throw new Error('Posta kutusu bulunamadı');
                    }

                    accountSelect.replaceChildren();
                    composeSelect.replaceChildren();
                    for (const account of accounts) {
                        accountSelect.add(new Option(account.email, account.id));
                        composeSelect.add(new Option(account.displayName + ' <' + account.email + '>', account.id));
                    }

                    const active = accounts.find(account => account.id === currentMailAccount) || accounts[0];
                    accountSelect.value = active.id;
                    accountSelect.disabled = false;
                    composeButton.disabled = false;
                    accountSelect.onchange();
                })
                .catch(error => {
                    console.error(error);
                    accountSelect.replaceChildren(new Option('Posta kutuları yüklenemedi'));
                });
        } else {
            window.loadMailFolders();
            window.loadMailMessages(currentMailFolder, currentMailPage);
        }
    };

    window.loadMailFolders = function () {
        const folderListEl = document.getElementById('mailFolderList');
        if (!folderListEl) return;
        const request = ++mailFolderRequest;

        fetch('/admin/mail/folders?account=' + encodeURIComponent(currentMailAccount))
            .then(res => res.json())
            .then(folders => {
                if (request !== mailFolderRequest || !Array.isArray(folders)) return;
                folderListEl.innerHTML = '';
                let totalUnread = 0;

                folders.forEach(f => {
                    if (f.name.toLowerCase() === 'inbox') {
                        totalUnread = f.unreadCount;
                    }

                    const item = document.createElement('div');
                    item.className = `mail-folder-item ${f.name === currentMailFolder ? 'active' : ''}`;
                    item.onclick = () => {
                        document.querySelectorAll('.mail-folder-item').forEach(el => el.classList.remove('active'));
                        item.classList.add('active');
                        currentMailFolder = f.name;
                        currentMailPage = 0;
                        const heading = document.getElementById('currentFolderName');
                        if (heading) heading.innerHTML = `<i class="fas ${f.icon}"></i> ${f.displayName}`;
                        window.loadMailMessages(f.name, 0);
                    };

                    item.innerHTML = `
                        <div class="mail-folder-left">
                            <i class="fas ${f.icon}"></i>
                            <span>${f.displayName}</span>
                        </div>
                        ${f.unreadCount > 0 ? `<span class="mail-folder-badge">${f.unreadCount}</span>` : ''}
                    `;
                    folderListEl.appendChild(item);
                });

                // Sidebar rozetini güncelle
                const badge = document.getElementById('sidebar-mail-unread-badge');
                if (badge) {
                    if (totalUnread > 0) {
                        badge.textContent = totalUnread;
                        badge.style.display = 'inline-block';
                    } else {
                        badge.style.display = 'none';
                    }
                }
            })
            .catch(err => {
                console.error("Mail klasörleri alınamadı:", err);
            });
    };

    window.loadMailMessages = function (folder, page) {
        const container = document.getElementById('mailListContainer');
        const emptyState = document.getElementById('mailEmptyState');
        const detailContent = document.getElementById('mailDetailContent');
        if (!container) return;
        const request = ++mailListRequest;
        mailDetailRequest++;

        container.innerHTML = `
            <div style="padding: 40px; text-align: center; color: rgba(255,255,255,0.4);">
                <i class="fas fa-spinner fa-spin" style="font-size: 1.5rem; margin-bottom: 10px; color: #00f0ff;"></i>
                <div>E-postalar alınıyor...</div>
            </div>
        `;

        if (emptyState) emptyState.style.display = 'flex';
        if (detailContent) detailContent.style.display = 'none';
        currentActiveMail = null;

        fetch(`/admin/mail/messages?account=${encodeURIComponent(currentMailAccount)}&folder=${encodeURIComponent(folder)}&page=${page}&size=20`)
            .then(res => res.json())
            .then(data => {
                if (request !== mailListRequest) return;
                if (!data || !data.success) {
                    container.innerHTML = `
                        <div style="padding: 30px; text-align: center; color: #ef4444;">
                            <i class="fas fa-triangle-exclamation" style="font-size: 1.4rem; margin-bottom: 8px;"></i>
                            <div>${escapeHtml(data?.message || 'E-postalar yüklenemedi')}</div>
                        </div>
                    `;
                    return;
                }

                currentMailPage = data.page;
                currentMailTotalPages = Math.max(1, data.totalPages);
                allCurrentMessages = data.messages || [];

                // Toplam sayaç ve sayfalama
                const totalCountEl = document.getElementById('folderTotalCount');
                if (totalCountEl) totalCountEl.textContent = `${data.total || 0} mesaj`;

                updateMailPaginationUI();
                window.renderMailMessages(allCurrentMessages);
            })
            .catch(err => {
                if (request !== mailListRequest) return;
                console.error("Mesajlar yüklenemedi:", err);
                container.innerHTML = `
                    <div style="padding: 30px; text-align: center; color: #ef4444;">
                        <i class="fas fa-circle-xmark" style="font-size: 1.4rem; margin-bottom: 8px;"></i>
                        <div>Sunucu bağlantı hatası</div>
                    </div>
                `;
            });
    };

    window.renderMailMessages = function (messages) {
        const container = document.getElementById('mailListContainer');
        if (!container) return;

        if (!messages || messages.length === 0) {
            container.innerHTML = `
                <div style="padding: 40px; text-align: center; color: rgba(255,255,255,0.4);">
                    <i class="fas fa-inbox" style="font-size: 2rem; margin-bottom: 10px; opacity: 0.3;"></i>
                    <div>Bu klasörde e-posta bulunmuyor</div>
                </div>
            `;
            return;
        }

        container.innerHTML = '';
        messages.forEach(msg => {
            const item = document.createElement('div');
            item.className = `mail-item ${!msg.read ? 'unread' : ''}`;
            item.setAttribute('data-uid', msg.uid);

            item.onclick = () => {
                document.querySelectorAll('.mail-item').forEach(el => el.classList.remove('selected'));
                item.classList.add('selected');
                item.classList.remove('unread');
                window.openMailDetail(msg.uid, currentMailFolder, item);
            };

            item.innerHTML = `
                <div class="mail-item-top">
                    <span class="mail-item-sender" title="${escapeHtml(msg.from)}">${escapeHtml(msg.from)}</span>
                    <span class="mail-item-date">${msg.formattedDate}</span>
                </div>
                <div class="mail-item-subject">${escapeHtml(msg.subject)}</div>
                <div class="mail-item-snippet">${escapeHtml(msg.snippet || '')}</div>
            `;
            container.appendChild(item);
        });
    };

    window.openMailDetail = function (uid, folder, itemElement) {
        const emptyState = document.getElementById('mailEmptyState');
        const detailContent = document.getElementById('mailDetailContent');
        const bodyEl = document.getElementById('mailDetailHtmlBody');
        const subjectEl = document.getElementById('mailDetailSubject');
        const senderEl = document.getElementById('mailDetailSender');
        const recipientEl = document.getElementById('mailDetailRecipient');
        const dateEl = document.getElementById('mailDetailDate');
        const avatarEl = document.getElementById('mailSenderAvatar');

        if (!detailContent) return;
        const request = ++mailDetailRequest;
        const account = currentMailAccount;
        currentActiveMail = null;
        mailShowRemoteImages = false;
        document.getElementById('mailAttachments').hidden = true;
        document.getElementById('mailRemoteImages').hidden = true;
        subjectEl.textContent = 'E-posta yükleniyor…';
        senderEl.textContent = recipientEl.textContent = dateEl.textContent = '–';
        if (avatarEl) avatarEl.textContent = '–';

        if (emptyState) emptyState.style.display = 'none';
        detailContent.style.display = 'flex';
        bodyEl.textContent = '';
        bodyEl.appendChild(mailPreviewStatus('İleti yükleniyor…'));

        fetch(`/admin/mail/messages/${uid}?account=${encodeURIComponent(account)}&folder=${encodeURIComponent(folder)}`)
            .then(res => {
                if (!res.ok) throw new Error('E-posta detayı yüklenemedi');
                return res.json();
            })
            .then(mail => {
                if (request !== mailDetailRequest) return;
                currentActiveMail = mail;
                subjectEl.textContent = mail.subject || '(Konusuz)';
                senderEl.textContent = mail.from || '-';
                recipientEl.textContent = mail.to || '-';
                dateEl.textContent = mail.formattedDate || '-';

                // Avatar ilk harf
                let firstChar = 'W';
                if (mail.from) {
                    const cleanFrom = mail.from.replace(/<.*?>/, '').trim();
                    if (cleanFrom.length > 0) firstChar = cleanFrom.charAt(0).toUpperCase();
                }
                if (avatarEl) avatarEl.textContent = firstChar;

                renderMailAttachments(mail.attachments || [], account, mail.folder || folder, uid);
                renderMailPreview();
            })
            .catch(err => {
                if (request !== mailDetailRequest) return;
                console.error("Mail detay hatası:", err);
                subjectEl.textContent = 'E-posta açılamadı';
                bodyEl.replaceChildren(mailPreviewStatus('E-posta içeriği yüklenemedi.'));
            });
    };

    function mailPreviewStatus(text) {
        const status = document.createElement('p');
        status.className = 'mail-preview-status';
        status.textContent = text;
        status.setAttribute('role', 'status');
        return status;
    }

    function renderMailAttachments(attachments, account, folder, uid) {
        const section = document.getElementById('mailAttachments');
        const list = document.getElementById('mailAttachmentList');
        list.replaceChildren();
        section.hidden = attachments.length === 0;
        document.getElementById('mailAttachmentHeading').textContent = `Ekler (${attachments.length})`;

        const query = new URLSearchParams({account, folder});
        for (const attachment of attachments) {
            const item = document.createElement('li');
            const link = document.createElement('a');
            link.href = `/admin/mail/messages/${encodeURIComponent(uid)}/attachments/${encodeURIComponent(attachment.id)}?${query}`;
            link.download = attachment.name;
            const icon = document.createElement('i');
            icon.setAttribute('aria-hidden', 'true');
            icon.className = 'fas fa-download';
            const name = document.createElement('span');
            name.textContent = attachment.name;
            link.append(icon, name);
            if (attachment.size >= 0) {
                const size = document.createElement('small');
                const kib = attachment.size / 1024;
                size.textContent = kib < 1024 ? `${Math.max(1, Math.round(kib))} KB` : `${(kib / 1024).toFixed(1)} MB`;
                link.appendChild(size);
            }
            item.appendChild(link);
            list.appendChild(item);
        }
    }

    function renderMailPreview() {
        const body = document.getElementById('mailDetailHtmlBody');
        const controls = document.getElementById('mailRemoteImages');
        const button = document.getElementById('mailRemoteImagesButton');
        controls.hidden = !currentActiveMail.hasRemoteImages;
        button.textContent = mailShowRemoteImages ? 'Dış görselleri gizle' : 'Dış görselleri yükle';
        button.setAttribute('aria-pressed', String(mailShowRemoteImages));

        const frame = document.createElement('iframe');
        frame.className = 'mail-preview-frame';
        frame.title = 'E-posta içeriği';
        frame.setAttribute('sandbox', 'allow-popups allow-popups-to-escape-sandbox');
        frame.referrerPolicy = 'no-referrer';

        const colors = mailIsLightMode ? ['light', '#fff', '#172033', '#075d9d'] : ['dark', '#161c28', '#f1f5f9', '#7dd3fc'];
        const imageSources = mailShowRemoteImages ? 'data: https:' : 'data:';
        frame.srcdoc = `<!doctype html><html><head><meta charset="utf-8">
            <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src ${imageSources}; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'">
            <meta name="referrer" content="no-referrer">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
                :root { color-scheme: ${colors[0]}; background: ${colors[1]}; color: ${colors[2]}; }
                body { margin: 0; padding: clamp(12px, 3vw, 24px); font: 15px/1.55 system-ui, sans-serif; overflow-wrap: anywhere; }
                img { max-width: 100% !important; height: auto !important; }
                a { color: ${colors[3]}; }
                .message-text { white-space: pre-wrap; font: inherit; margin: 0; }
            </style></head>${currentActiveMail.htmlContent || '<body><p>E-posta içeriği boş.</p></body>'}</html>`;
        body.replaceChildren(frame);
    }

    function updateMailPaginationUI() {
        const prevBtn = document.getElementById('mailPrevPageBtn');
        const nextBtn = document.getElementById('mailNextPageBtn');
        const infoEl = document.getElementById('mailPageInfo');

        if (prevBtn) prevBtn.disabled = (currentMailPage <= 0);
        if (nextBtn) nextBtn.disabled = (currentMailPage >= currentMailTotalPages - 1);
        if (infoEl) infoEl.textContent = `Sayfa ${currentMailPage + 1} / ${currentMailTotalPages}`;
    }

    window.toggleMailLightMode = function () {
        mailIsLightMode = !mailIsLightMode;
        const button = document.getElementById('mailToggleLightModeBtn');
        button.innerHTML = mailIsLightMode
            ? '<i class="fas fa-moon" aria-hidden="true"></i> <span>Karanlık Görünüm</span>'
            : '<i class="fas fa-sun" aria-hidden="true"></i> <span>Açık Görünüm</span>';
        if (currentActiveMail) renderMailPreview();
    };

    function bindMailboxEvents() {
        const lightModeBtn = document.getElementById('mailToggleLightModeBtn');
        if (lightModeBtn) lightModeBtn.onclick = window.toggleMailLightMode;
        const remoteImagesButton = document.getElementById('mailRemoteImagesButton');
        if (remoteImagesButton) {
            remoteImagesButton.onclick = () => {
                if (!currentActiveMail) return;
                mailShowRemoteImages = !mailShowRemoteImages;
                renderMailPreview();
            };
        }

        // Yenile Butonu
        const refreshBtn = document.getElementById('refreshMailListBtn');
        if (refreshBtn && !refreshBtn.dataset.bound) {
            refreshBtn.dataset.bound = 'true';
            refreshBtn.onclick = () => {
                window.loadMailFolders();
                window.loadMailMessages(currentMailFolder, currentMailPage);
            };
        }

        // Önceki / Sonraki Sayfa
        const prevBtn = document.getElementById('mailPrevPageBtn');
        if (prevBtn && !prevBtn.dataset.bound) {
            prevBtn.dataset.bound = 'true';
            prevBtn.onclick = () => {
                if (currentMailPage > 0) {
                    window.loadMailMessages(currentMailFolder, currentMailPage - 1);
                }
            };
        }

        const nextBtn = document.getElementById('mailNextPageBtn');
        if (nextBtn && !nextBtn.dataset.bound) {
            nextBtn.dataset.bound = 'true';
            nextBtn.onclick = () => {
                if (currentMailPage < currentMailTotalPages - 1) {
                    window.loadMailMessages(currentMailFolder, currentMailPage + 1);
                }
            };
        }

        // Arama Filtresi
        const searchInput = document.getElementById('mailSearchInput');
        if (searchInput && !searchInput.dataset.bound) {
            searchInput.dataset.bound = 'true';
            searchInput.addEventListener('input', function () {
                const q = this.value.toLowerCase().trim();
                if (!q) {
                    window.renderMailMessages(allCurrentMessages);
                    return;
                }
                const filtered = allCurrentMessages.filter(m =>
                    (m.subject && m.subject.toLowerCase().includes(q)) ||
                    (m.from && m.from.toLowerCase().includes(q)) ||
                    (m.snippet && m.snippet.toLowerCase().includes(q))
                );
                window.renderMailMessages(filtered);
            });
        }

        // Aksiyon Butonları: Yanıtla, İlet, Sil, Spam
        const replyBtn = document.getElementById('mailReplyBtn');
        if (replyBtn && !replyBtn.dataset.bound) {
            replyBtn.dataset.bound = 'true';
            replyBtn.onclick = window.mailReplyCurrent;
        }

        const forwardBtn = document.getElementById('mailForwardBtn');
        if (forwardBtn && !forwardBtn.dataset.bound) {
            forwardBtn.dataset.bound = 'true';
            forwardBtn.onclick = window.mailForwardCurrent;
        }

        const deleteBtn = document.getElementById('mailDeleteBtn');
        if (deleteBtn && !deleteBtn.dataset.bound) {
            deleteBtn.dataset.bound = 'true';
            deleteBtn.onclick = window.mailDeleteCurrent;
        }

        const spamBtn = document.getElementById('mailMarkSpamBtn');
        if (spamBtn && !spamBtn.dataset.bound) {
            spamBtn.dataset.bound = 'true';
            spamBtn.onclick = window.mailSpamCurrent;
        }

        // Compose Modal Açma & Kapatma
        const openComposeBtn = document.getElementById('openComposeMailModalBtn');
        if (openComposeBtn && !openComposeBtn.dataset.bound) {
            openComposeBtn.dataset.bound = 'true';
            openComposeBtn.onclick = () => window.openComposeMailModal();
        }

        const closeComposeBtn = document.getElementById('closeComposeMailModalBtn');
        if (closeComposeBtn && !closeComposeBtn.dataset.bound) {
            closeComposeBtn.dataset.bound = 'true';
            closeComposeBtn.onclick = window.closeComposeMailModal;
        }

        const cancelComposeBtn = document.getElementById('cancelComposeMailBtn');
        if (cancelComposeBtn && !cancelComposeBtn.dataset.bound) {
            cancelComposeBtn.dataset.bound = 'true';
            cancelComposeBtn.onclick = window.closeComposeMailModal;
        }

        const toggleCcBtn = document.getElementById('toggleCcBccBtn');
        if (toggleCcBtn && !toggleCcBtn.dataset.bound) {
            toggleCcBtn.dataset.bound = 'true';
            toggleCcBtn.onclick = () => {
                const ccRow = document.getElementById('composeCcRow');
                const bccRow = document.getElementById('composeBccRow');
                const isHidden = ccRow.style.display === 'none';
                ccRow.style.display = isHidden ? 'flex' : 'none';
                bccRow.style.display = isHidden ? 'flex' : 'none';
            };
        }
    }

    window.mailReplyCurrent = function () {
        if (!currentActiveMail) return;
        let to = currentActiveMail.from || '';
        const match = to.match(/<([^>]+)>/);
        if (match) to = match[1];

        const subject = currentActiveMail.subject.startsWith('Re:') ? currentActiveMail.subject : `Re: ${currentActiveMail.subject}`;
        const quote = `\n\n--- ${currentActiveMail.from} (${currentActiveMail.formattedDate}) yazdı ---\n${currentActiveMail.plainTextContent || ''}`;

        window.openComposeMailModal(to, subject, quote);
    };

    window.mailForwardCurrent = function () {
        if (!currentActiveMail) return;
        const subject = currentActiveMail.subject.startsWith('Fwd:') ? currentActiveMail.subject : `Fwd: ${currentActiveMail.subject}`;
        const quote = `\n\n--- İletilen Mesaj ---\nGönderici: ${currentActiveMail.from}\nTarih: ${currentActiveMail.formattedDate}\nKonu: ${currentActiveMail.subject}\n\n${currentActiveMail.plainTextContent || ''}`;

        window.openComposeMailModal('', subject, quote);
    };

    window.mailDeleteCurrent = function () {
        if (!currentActiveMail) return;
        if (!confirm("Bu e-postayı silmek istediğinize emin misiniz?")) return;

        fetch(`/admin/mail/messages/${currentActiveMail.uid}?account=${encodeURIComponent(currentMailAccount)}&folder=${encodeURIComponent(currentMailFolder)}`, {
            method: 'DELETE'
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    window.loadMailMessages(currentMailFolder, currentMailPage);
                    window.loadMailFolders();
                } else {
                    alert("Silme başarısız: " + (data.message || ''));
                }
            })
            .catch(err => alert("Silme hatası: " + err));
    };

    window.mailSpamCurrent = function () {
        if (!currentActiveMail) return;
        if (!confirm("Bu e-postayı spam olarak işaretlemek istiyor musunuz?")) return;

        fetch(`/admin/mail/messages/${currentActiveMail.uid}/spam?account=${encodeURIComponent(currentMailAccount)}&folder=${encodeURIComponent(currentMailFolder)}`, {
            method: 'POST'
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert("E-posta spam klasörüne taşındı.");
                    window.loadMailMessages(currentMailFolder, currentMailPage);
                    window.loadMailFolders();
                } else {
                    alert("İşlem başarısız: " + (data.message || ''));
                }
            })
            .catch(err => alert("Spam taşıma hatası: " + err));
    };

    window.openComposeMailModal = function (to = '', subject = '', body = '') {
        const modal = document.getElementById('composeMailModal');
        const fromSelect = document.getElementById('composeFromAccount');
        if (!modal || !fromSelect || !fromSelect.options.length) return;

        fromSelect.value = currentMailAccount;
        document.getElementById('composeTo').value = to;
        document.getElementById('composeSubject').value = subject;
        document.getElementById('composeBody').value = body;
        document.getElementById('composeCc').value = '';
        document.getElementById('composeBcc').value = '';

        modal.style.display = 'flex';
    };

    window.closeComposeMailModal = function () {
        const modal = document.getElementById('composeMailModal');
        if (modal) modal.style.display = 'none';
    };

    window.handleSendMail = function (e) {
        e.preventDefault();
        const submitBtn = document.getElementById('sendMailSubmitBtn');
        const to = document.getElementById('composeTo').value.trim();
        const cc = document.getElementById('composeCc').value.trim();
        const bcc = document.getElementById('composeBcc').value.trim();
        const subject = document.getElementById('composeSubject').value.trim();
        const body = document.getElementById('composeBody').value.trim();
        const fromAccount = document.getElementById('composeFromAccount').value;

        if (!fromAccount || !to || !subject || !body) {
            alert("Lütfen kime, konu ve mesaj alanlarını doldurunuz.");
            return;
        }

        const originalText = submitBtn.innerHTML;
        submitBtn.disabled = true;
        submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Gönderiliyor...';

        fetch('/admin/mail/send', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ to, cc, bcc, subject, body, isHtml: true, account: fromAccount })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert("E-posta başarıyla gönderildi!");
                    window.closeComposeMailModal();
                    if (currentMailAccount === fromAccount && currentMailFolder.toLowerCase().includes('sent')) {
                        window.loadMailMessages(currentMailFolder, 0);
                    }
                } else {
                    alert("E-posta gönderilemedi: " + (data.message || ''));
                }
            })
            .catch(err => {
                alert("Gönderim sırasında hata oluştu: " + err);
            })
            .finally(() => {
                submitBtn.disabled = false;
                submitBtn.innerHTML = originalText;
            });
    };

    /* ===========================================================
       ÖZEL SAYFALAR & LANDING PAGES YÖNETİMİ
       =========================================================== */
    let allCustomPages = [];
    let currentCpPlatformFilter = 'all';
    let currentCpEditorPageId = null;
    let currentCpEditorActivePath = null;
    let currentCpEditorFiles = [];

    window.loadCustomPages = function () {
        const tbody = document.getElementById('customPagesTableBody');
        const refreshIcon = document.getElementById('cpRefreshIcon');
        if (refreshIcon) refreshIcon.classList.add('fa-spin');

        if (tbody) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="text-align: center; padding: 50px; color: rgba(255,255,255,0.4);">
                        <i class="fas fa-circle-notch fa-spin" style="font-size: 1.8rem; color: #00f0ff; margin-bottom: 12px; display: block;"></i>
                        Sayfalar taranıyor ve yükleniyor...
                    </td>
                </tr>
            `;
        }

        fetch('/admin/api/custom-pages', {
            headers: { 'Accept': 'application/json' }
        })
            .then(async res => {
                if (!res.ok) {
                    const data = await res.json().catch(() => null);
                    throw new Error((data && data.message) ? data.message : `Sunucu hatası (${res.status})`);
                }
                return res.json();
            })
            .then(pages => {
                if (refreshIcon) refreshIcon.classList.remove('fa-spin');
                if (!Array.isArray(pages)) pages = [];
                allCustomPages = pages || [];
                updateCustomPagesStats(allCustomPages);
                window.filterCustomPagesTable();
            })
            .catch(err => {
                if (refreshIcon) refreshIcon.classList.remove('fa-spin');
                console.error("Özel sayfalar alınamadı:", err);
                if (tbody) {
                    tbody.innerHTML = `
                        <tr>
                            <td colspan="8" style="text-align: center; padding: 45px; color: #ef4444;">
                                <i class="fas fa-triangle-exclamation" style="font-size: 1.8rem; margin-bottom: 10px; display: block;"></i>
                                Sayfalar yüklenemedi: ${escapeHtml(err.message || err)}
                            </td>
                        </tr>
                    `;
                }
            });
    };

    function updateCustomPagesStats(pages) {
        const totalEl = document.getElementById('cpStatTotal');
        const activeEl = document.getElementById('cpStatActive');
        const sizeEl = document.getElementById('cpStatSize');

        const total = pages.length;
        const active = pages.filter(p => p.active).length;
        const totalBytes = pages.reduce((acc, p) => acc + (p.totalSize || 0), 0);

        if (totalEl) totalEl.textContent = total;
        if (activeEl) activeEl.textContent = active;
        if (sizeEl) sizeEl.textContent = formatBytes(totalBytes);
    }

    function formatBytes(bytes) {
        if (bytes <= 0) return '0 B';
        if (bytes < 1024) return bytes + ' B';
        if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
        if (bytes < 1024 * 1024 * 1024) return (bytes / (1024 * 1024)).toFixed(2) + ' MB';
        return (bytes / (1024 * 1024 * 1024)).toFixed(2) + ' GB';
    }

    window.setCpPlatformFilter = function (filter, btn) {
        currentCpPlatformFilter = filter || 'all';
        document.querySelectorAll('.cp-filter-tab').forEach(b => b.classList.remove('active'));
        if (btn) btn.classList.add('active');
        window.filterCustomPagesTable();
    };

    window.filterCustomPagesTable = function () {
        const query = (document.getElementById('cpSearchFilter')?.value || '').toLowerCase().trim();
        let filtered = allCustomPages;

        if (currentCpPlatformFilter && currentCpPlatformFilter !== 'all') {
            filtered = filtered.filter(p => (p.targetSite || 'whodatidols').toLowerCase() === currentCpPlatformFilter.toLowerCase());
        }

        if (query) {
            filtered = filtered.filter(p =>
                (p.slug && p.slug.toLowerCase().includes(query)) ||
                (p.title && p.title.toLowerCase().includes(query))
            );
        }
        window.renderCustomPagesTable(filtered);
    };

    window.renderCustomPagesTable = function (pages) {
        const tbody = document.getElementById('customPagesTableBody');
        if (!tbody) return;

        if (!pages || pages.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="8" style="padding: 0;">
                        <div class="cp-empty-state">
                            <div class="cp-empty-icon-wrap">
                                <i class="fas fa-file-zipper"></i>
                            </div>
                            <h3 class="cp-empty-title">Henüz Yayınlanmış Özel Sayfa Yok</h3>
                            <p class="cp-empty-desc">Tek bir ZIP veya HTML dosyası yükleyerek istediğiniz web sitesini anında <strong>whodatidols.com/uzanti</strong> veya <strong>bldizi.com/uzanti</strong> altında yayına alabilirsiniz.</p>
                            <button type="button" class="btn btn-primary cp-empty-cta-btn" onclick="window.openCustomPageUploadModal()" style="background: linear-gradient(135deg, #00f0ff 0%, #00a8e8 100%); color: #000; border: none; box-shadow: 0 4px 18px rgba(0, 240, 255, 0.35);">
                                <i class="fas fa-cloud-arrow-up"></i> İlk Sayfayı / ZIP'i Yayınla
                            </button>
                        </div>
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = pages.map(page => {
            const targetSite = page.targetSite || 'whodatidols';
            const isLocal = (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1');

            let siteBadgeHtml = '';
            let liveUrl = `/${escapeHtml(page.slug)}`;

            if (targetSite === 'bldizi') {
                siteBadgeHtml = `<span class="cp-plat-badge plat-bldizi"><i class="fas fa-heart"></i> BLD</span>`;
                liveUrl = isLocal ? `http://localhost:8082/${page.slug}` : `https://bldizi.com/${page.slug}`;
            } else if (targetSite === 'all') {
                siteBadgeHtml = `<span class="cp-plat-badge plat-all"><i class="fas fa-layer-group"></i> Her İkisi</span>`;
                liveUrl = `/${escapeHtml(page.slug)}`;
            } else {
                siteBadgeHtml = `<span class="cp-plat-badge plat-wdi"><i class="fas fa-shield-halved"></i> Who Dat Idols</span>`;
                liveUrl = isLocal ? `http://localhost:8080/${page.slug}` : `https://whodatidols.com/${page.slug}`;
            }

            return `
                <tr>
                    <td>
                        <div style="font-weight: 700; color: #fff; font-size: 0.95rem;">${escapeHtml(page.title || page.slug)}</div>
                        <div style="font-size: 0.72rem; color: rgba(255,255,255,0.4); font-family: monospace; margin-top: 2px;">ID: ${page.id}</div>
                    </td>
                    <td>
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <a href="${liveUrl}" target="_blank" class="cp-table-url-link" title="Yeni sekmede aç: ${escapeHtml(liveUrl)}">
                                <i class="fas fa-arrow-up-right-from-square"></i> /${escapeHtml(page.slug)}
                            </a>
                            <button type="button" class="btn btn-sm" style="padding: 3px 8px; font-size: 0.72rem; background: rgba(255,255,255,0.06); border: 1px solid rgba(255,255,255,0.1); color: rgba(255,255,255,0.7); border-radius: 6px;" onclick="window.copyCustomPageUrl('${escapeHtml(page.slug)}', '${targetSite}', this)" title="Adresi Kopyala">
                                <i class="fas fa-copy"></i>
                            </button>
                        </div>
                    </td>
                    <td>
                        ${(() => {
                            let badgeClass = 'cp-badge-wdi';
                            let iconClass = 'fa-shield-halved';
                            let displayName = 'Who Dat Idols';

                            if (targetSite === 'bldizi') {
                                badgeClass = 'cp-badge-bldizi';
                                iconClass = 'fa-heart';
                                displayName = 'BLD';
                            } else if (targetSite === 'all') {
                                badgeClass = 'cp-badge-all';
                                iconClass = 'fa-layer-group';
                                displayName = 'Her İkisi (Tümü)';
                            }

                            return `
                                <button type="button" class="cp-platform-badge-btn ${badgeClass}" onclick="window.openPlatformMenu('${page.id}', '${targetSite}', this, event)" title="Platformu değiştirmek için tıklayın">
                                    <i class="fas ${iconClass}"></i>
                                    <span>${displayName}</span>
                                    <i class="fas fa-chevron-down cp-badge-arrow"></i>
                                </button>
                            `;
                        })()}
                    </td>
                    <td>
                        <span style="font-size: 0.82rem; color: #94a3b8; font-family: monospace; background: rgba(255,255,255,0.04); padding: 4px 8px; border-radius: 6px; border: 1px solid rgba(255,255,255,0.06);">${escapeHtml(page.entryFile || 'index.html')}</span>
                    </td>
                    <td>
                        <div style="font-size: 0.88rem; color: #fff; font-weight: 600;">${page.fileCount} dosya</div>
                        <div style="font-size: 0.74rem; color: rgba(255,255,255,0.45); font-family: monospace;">${page.formattedSize || '-'}</div>
                    </td>
                    <td>
                        <button type="button" class="btn btn-sm ${page.active ? 'btn-success' : 'btn-secondary'}" style="padding: 4px 12px; font-size: 0.75rem; border-radius: 20px; font-weight: 600;" onclick="window.toggleCustomPageStatus('${page.id}')" title="Durumu Değiştir">
                            <i class="fas ${page.active ? 'fa-check' : 'fa-pause'}"></i> ${page.active ? 'Yayında' : 'Pasif'}
                        </button>
                    </td>
                    <td>
                        <span style="font-size: 0.82rem; color: rgba(255,255,255,0.6);">${page.formattedCreatedAt || '-'}</span>
                    </td>
                    <td>
                        <div class="cp-action-btn-group" style="display: flex; gap: 6px; justify-content: flex-end;">
                            <button type="button" class="btn btn-sm btn-primary" style="padding: 5px 10px; font-size: 0.78rem; border-radius: 8px;" onclick="window.openCustomPageEditor('${page.id}', '${escapeHtml(page.title || page.slug)}', '${escapeHtml(page.slug)}')" title="Kodu Düzenle">
                                <i class="fas fa-code"></i> Kod Düzenle
                            </button>
                            <button type="button" class="btn btn-sm btn-danger" style="padding: 5px 10px; font-size: 0.78rem; border-radius: 8px;" onclick="window.deleteCustomPage('${page.id}', '${escapeHtml(page.slug)}')" title="Tamamen Sil">
                                <i class="fas fa-trash-can"></i> Sil
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    };

    window.copyCustomPageUrl = function (slug, targetSite, btn) {
        const isLocal = (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1');
        let fullUrl;
        if (targetSite === 'bldizi') {
            fullUrl = isLocal ? `http://localhost:8082/${slug}` : `https://bldizi.com/${slug}`;
        } else if (targetSite === 'all') {
            fullUrl = `${window.location.origin}/${slug}`;
        } else {
            fullUrl = isLocal ? `http://localhost:8080/${slug}` : `https://whodatidols.com/${slug}`;
        }
        navigator.clipboard.writeText(fullUrl).then(() => {
            if (btn) {
                const origHtml = btn.innerHTML;
                btn.innerHTML = '<i class="fas fa-check" style="color: #10b981;"></i>';
                setTimeout(() => { btn.innerHTML = origHtml; }, 1500);
            }
        });
    };

    window.handleCpTargetSiteChange = function (site) {
        document.querySelectorAll('.cp-site-card').forEach(el => el.classList.remove('active'));
        const prefixTextEl = document.getElementById('cpSlugPrefixText');
        const prefixIconEl = document.getElementById('cpSlugPrefixIcon');

        if (site === 'bldizi') {
            document.getElementById('cpCardBldizi')?.classList.add('active');
            const radio = document.querySelector('input[name="cpTargetSite"][value="bldizi"]');
            if (radio) radio.checked = true;
            if (prefixTextEl) prefixTextEl.textContent = 'bldizi.com/';
            if (prefixIconEl) {
                prefixIconEl.className = 'fas fa-heart';
                prefixIconEl.style.color = '#ff4081';
            }
        } else if (site === 'all') {
            document.getElementById('cpCardAll')?.classList.add('active');
            const radio = document.querySelector('input[name="cpTargetSite"][value="all"]');
            if (radio) radio.checked = true;
            if (prefixTextEl) prefixTextEl.textContent = 'Ortak /';
            if (prefixIconEl) {
                prefixIconEl.className = 'fas fa-layer-group';
                prefixIconEl.style.color = '#c084fc';
            }
        } else {
            document.getElementById('cpCardWdi')?.classList.add('active');
            const radio = document.querySelector('input[name="cpTargetSite"][value="whodatidols"]');
            if (radio) radio.checked = true;
            if (prefixTextEl) prefixTextEl.textContent = 'whodatidols.com/';
            if (prefixIconEl) {
                prefixIconEl.className = 'fas fa-shield-halved';
                prefixIconEl.style.color = '#00f0ff';
            }
        }
        window.updateCpLivePreview();
    };

    window.updateCpLivePreview = function () {
        const slugInput = document.getElementById('cpSlugInput');
        const previewEl = document.getElementById('cpLiveUrlPreview');
        if (!previewEl) return;
        const slug = (slugInput && slugInput.value.trim()) ? slugInput.value.trim() : 'kampanya';
        const radio = document.querySelector('input[name="cpTargetSite"]:checked');
        const site = radio ? radio.value : 'whodatidols';

        if (site === 'bldizi') {
            previewEl.textContent = `https://bldizi.com/${slug}`;
        } else if (site === 'all') {
            previewEl.textContent = `https://whodatidols.com/${slug} ve https://bldizi.com/${slug}`;
        } else {
            previewEl.textContent = `https://whodatidols.com/${slug}`;
        }
    };


    let currentOpenPlatformMenuId = null;

    window.openPlatformMenu = function (pageId, currentSite, btn, event) {
        if (event) {
            event.stopPropagation();
            event.preventDefault();
        }

        let menu = document.getElementById('cpFloatingPlatformMenu');
        if (!menu) {
            menu = document.createElement('div');
            menu.id = 'cpFloatingPlatformMenu';
            menu.className = 'cp-floating-menu';
            document.body.appendChild(menu);

            // Document click to close menu
            document.addEventListener('click', function (e) {
                if (menu && menu.classList.contains('show')) {
                    if (!menu.contains(e.target) && !e.target.closest('.cp-platform-badge-btn')) {
                        menu.classList.remove('show');
                        document.querySelectorAll('.cp-platform-badge-btn').forEach(b => b.classList.remove('active'));
                        currentOpenPlatformMenuId = null;
                    }
                }
            });

            // Escape key to close
            document.addEventListener('keydown', function (e) {
                if (e.key === 'Escape' && menu && menu.classList.contains('show')) {
                    menu.classList.remove('show');
                    document.querySelectorAll('.cp-platform-badge-btn').forEach(b => b.classList.remove('active'));
                    currentOpenPlatformMenuId = null;
                }
            });
        }

        // If clicking the same open button, toggle it off
        if (currentOpenPlatformMenuId === pageId && menu.classList.contains('show')) {
            menu.classList.remove('show');
            btn.classList.remove('active');
            currentOpenPlatformMenuId = null;
            return;
        }

        currentOpenPlatformMenuId = pageId;
        document.querySelectorAll('.cp-platform-badge-btn').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');

        menu.innerHTML = `
            <div class="cp-menu-header">
                <i class="fas fa-arrow-right-arrow-left"></i> Yayın Platformunu Değiştir
            </div>
            <div class="cp-menu-item ${currentSite === 'whodatidols' ? 'active' : ''}" onclick="window.selectCustomPagePlatform('${pageId}', 'whodatidols')">
                <div class="cp-menu-item-icon wdi">
                    <i class="fas fa-shield-halved"></i>
                </div>
                <div class="cp-menu-item-content">
                    <div class="cp-menu-item-title">Who Dat Idols</div>
                    <div class="cp-menu-item-sub">whodatidols.com</div>
                </div>
                ${currentSite === 'whodatidols' ? '<i class="fas fa-check cp-menu-item-check" style="color: #00f0ff;"></i>' : ''}
            </div>

            <div class="cp-menu-item ${currentSite === 'bldizi' ? 'active' : ''}" onclick="window.selectCustomPagePlatform('${pageId}', 'bldizi')">
                <div class="cp-menu-item-icon bldizi">
                    <i class="fas fa-heart"></i>
                </div>
                <div class="cp-menu-item-content">
                    <div class="cp-menu-item-title">BLD</div>
                    <div class="cp-menu-item-sub">bldizi.com</div>
                </div>
                ${currentSite === 'bldizi' ? '<i class="fas fa-check cp-menu-item-check" style="color: #ff4081;"></i>' : ''}
            </div>

            <div class="cp-menu-item ${currentSite === 'all' ? 'active' : ''}" onclick="window.selectCustomPagePlatform('${pageId}', 'all')">
                <div class="cp-menu-item-icon all">
                    <i class="fas fa-layer-group"></i>
                </div>
                <div class="cp-menu-item-content">
                    <div class="cp-menu-item-title">Her İkisi (Tümü)</div>
                    <div class="cp-menu-item-sub">Ortak Yayın (Tüm Siteler)</div>
                </div>
                ${currentSite === 'all' ? '<i class="fas fa-check cp-menu-item-check" style="color: #c084fc;"></i>' : ''}
            </div>
        `;

        menu.classList.add('show');

        // Position the menu right below the button
        const rect = btn.getBoundingClientRect();
        const scrollY = window.scrollY || window.pageYOffset;
        const scrollX = window.scrollX || window.pageXOffset;

        menu.style.top = (rect.bottom + scrollY + 8) + 'px';
        menu.style.left = (rect.left + scrollX) + 'px';
    };

    window.selectCustomPagePlatform = function (id, newSite) {
        const menu = document.getElementById('cpFloatingPlatformMenu');
        if (menu) menu.classList.remove('show');
        document.querySelectorAll('.cp-platform-badge-btn').forEach(b => b.classList.remove('active'));
        currentOpenPlatformMenuId = null;

        window.changeCustomPageSite(id, newSite);
    };

    window.changeCustomPageSite = function (id, newSite, btn) {
        if (btn) {
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i>';
        }
        const formData = new FormData();
        formData.append('targetSite', newSite);
        fetch(`/admin/api/custom-pages/${id}/site`, {
            method: 'POST',
            body: formData
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    window.loadCustomPages();
                } else {
                    alert("Platform güncellenemedi: " + (data.message || ''));
                    window.loadCustomPages();
                }
            })
            .catch(err => {
                alert("Platform güncelleme hatası: " + err);
                window.loadCustomPages();
            });
    };

    window.openCustomPageUploadModal = function () {
        const modal = document.getElementById('customPageUploadModal');
        const form = document.getElementById('customPageUploadForm');
        if (form) form.reset();
        if (typeof window.handleCpTargetSiteChange === 'function') {
            window.handleCpTargetSiteChange('whodatidols');
        }
        const progressWrap = document.getElementById('cpUploadProgressWrap');
        if (progressWrap) progressWrap.style.display = 'none';
        const dropContent = document.getElementById('cpDropContent');
        if (dropContent) {
            dropContent.innerHTML = `
                <div class="cp-drop-icon-wrap">
                    <i class="fas fa-file-arrow-up"></i>
                </div>
                <div class="cp-drop-title">ZIP veya HTML dosyasını buraya sürükleyin</div>
                <div class="cp-drop-sub">veya bilgisayarınızdan seçmek için tıklayın</div>
                <div class="cp-drop-tags">
                    <span class="cp-tag-pill">.ZIP</span>
                    <span class="cp-tag-pill">.HTML</span>
                    <span class="cp-tag-pill">.HTM</span>
                </div>
            `;
        }
        window.updateCpLivePreview();
        if (modal) modal.style.display = 'flex';
    };

    window.closeCustomPageUploadModal = function () {
        const modal = document.getElementById('customPageUploadModal');
        if (modal) modal.style.display = 'none';
    };

    window.handleCpFileSelected = function (input) {
        if (!input.files || input.files.length === 0) return;
        const file = input.files[0];
        const dropContent = document.getElementById('cpDropContent');
        if (dropContent) {
            dropContent.innerHTML = `
                <div class="cp-drop-icon-wrap" style="background: rgba(16, 185, 129, 0.15); color: #10b981; border: 1px solid rgba(16, 185, 129, 0.3);">
                    <i class="fas fa-file-zipper"></i>
                </div>
                <div class="cp-drop-title" style="color: #fff; font-size: 1.05rem;">${escapeHtml(file.name)}</div>
                <div class="cp-drop-sub" style="color: #00f0ff; font-weight: 600; font-family: monospace; margin-top: 4px;">${formatBytes(file.size)}</div>
            `;
        }

        // Slug boşsa dosya adından otomatik öner
        const slugInput = document.getElementById('cpSlugInput');
        if (slugInput && !slugInput.value) {
            let suggested = file.name.replace(/\.[^/.]+$/, "")
                .toLowerCase()
                .replace(/[^a-z0-9]+/g, '-')
                .replace(/^-+|-+$/g, '');
            slugInput.value = suggested;
        }
        window.updateCpLivePreview();
    };

    window.sanitizeCpSlugInput = function (input) {
        if (!input) return;
        input.value = input.value.toLowerCase().replace(/[^a-z0-9-_]/g, '');
    };

    window.handleCustomPageUpload = function (e) {
        e.preventDefault();
        const fileInput = document.getElementById('cpFileInput');
        const slugInput = document.getElementById('cpSlugInput');
        const titleInput = document.getElementById('cpTitleInput');
        const submitBtn = document.getElementById('cpUploadSubmitBtn');
        const progressWrap = document.getElementById('cpUploadProgressWrap');
        const progressBar = document.getElementById('cpUploadProgressBar');
        const percentEl = document.getElementById('cpUploadPercent');
        const statusEl = document.getElementById('cpUploadProgressStatus');

        if (!fileInput.files || fileInput.files.length === 0) {
            alert("Lütfen yüklenecek bir ZIP veya HTML dosyası seçin.");
            return;
        }
        const slug = slugInput.value.trim();
        if (!slug) {
            alert("Lütfen bir URL uzantısı (slug) belirleyin.");
            return;
        }

        const targetSiteInput = document.querySelector('input[name="cpTargetSite"]:checked');
        const targetSite = targetSiteInput ? targetSiteInput.value : 'whodatidols';

        const formData = new FormData();
        formData.append('file', fileInput.files[0]);
        formData.append('slug', slug);
        formData.append('title', titleInput.value.trim() || slug);
        formData.append('targetSite', targetSite);

        if (progressWrap) progressWrap.style.display = 'block';
        if (progressBar) progressBar.style.width = '0%';
        if (percentEl) percentEl.textContent = '0%';
        if (statusEl) statusEl.textContent = 'Yükleniyor...';
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> İşleniyor...';
        }

        const xhr = new XMLHttpRequest();
        xhr.open('POST', '/admin/api/custom-pages/upload', true);

        xhr.upload.onprogress = function (e) {
            if (e.lengthComputable) {
                const percent = Math.round((e.loaded / e.total) * 100);
                if (progressBar) progressBar.style.width = percent + '%';
                if (percentEl) percentEl.textContent = percent + '%';
                if (percent === 100 && statusEl) {
                    statusEl.textContent = 'ZIP açılıyor ve dosyalar yerleştiriliyor...';
                }
            }
        };

        xhr.onload = function () {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.innerHTML = '<i class="fas fa-upload"></i> Yükle ve Yayına Al';
            }
            try {
                const data = JSON.parse(xhr.responseText);
                if (xhr.status >= 200 && xhr.status < 300 && data.success) {
                    const displayDomain = targetSite === 'bldizi' ? 'bldizi.com' : (targetSite === 'all' ? 'Tüm Siteler' : 'whodatidols.com');
                    alert(`Sayfa başarıyla yüklendi ve [${displayDomain}] üzerinde yayına alındı!\nURL: /${slug}`);
                    window.closeCustomPageUploadModal();
                    window.loadCustomPages();
                } else {
                    alert("Yükleme başarısız: " + (data.message || xhr.statusText));
                }
            } catch (err) {
                alert("Sunucu yanıtı işlenemedi: " + xhr.responseText);
            }
        };

        xhr.onerror = function () {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.innerHTML = '<i class="fas fa-upload"></i> Yükle ve Yayına Al';
            }
            alert("Ağ hatası veya bağlantı kesildi.");
        };

        xhr.send(formData);
    };

    window.toggleCustomPageStatus = function (id) {
        fetch(`/admin/api/custom-pages/${id}/toggle`, { method: 'POST' })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    window.loadCustomPages();
                } else {
                    alert("Durum güncellenemedi: " + (data.message || ''));
                }
            })
            .catch(err => alert("İşlem hatası: " + err));
    };

    window.deleteCustomPage = function (id, slug) {
        if (!confirm(`'/${slug}' sayfasını ve sunucudaki tüm dosyalarını (resimler, HTML, CSS, JS vb.) tamamen silmek istediğinize emin misiniz?\n\nBu işlem geri alınamaz!`)) {
            return;
        }

        fetch(`/admin/api/custom-pages/${id}`, { method: 'DELETE' })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert(`'/${slug}' sayfası ve tüm dosyaları sistemden tamamen temizlendi.`);
                    window.loadCustomPages();
                } else {
                    alert("Silme başarısız: " + (data.message || ''));
                }
            })
            .catch(err => alert("Silme hatası: " + err));
    };

    /* --- KOD EDİTÖRÜ --- */
    window.openCustomPageEditor = function (id, title, slug) {
        currentCpEditorPageId = id;
        currentCpEditorActivePath = null;
        currentCpEditorFiles = [];

        const modal = document.getElementById('customPageEditorModal');
        const titleEl = document.getElementById('cpEditorPageTitle');
        const slugTag = document.getElementById('cpEditorSlugTag');
        const liveBtn = document.getElementById('cpEditorViewLiveBtn');
        const fileListEl = document.getElementById('cpEditorFileList');
        const textarea = document.getElementById('cpEditorTextarea');

        if (titleEl) titleEl.textContent = title || slug;
        if (slugTag) slugTag.textContent = '/' + slug;
        if (liveBtn) {
            const page = allCustomPages.find(p => p.id === id);
            const isLocal = (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1');
            if (page && page.targetSite === 'bldizi') {
                liveBtn.href = isLocal ? `http://localhost:8082/${slug}` : `https://bldizi.com/${slug}`;
            } else if (page && page.targetSite === 'whodatidols') {
                liveBtn.href = isLocal ? `http://localhost:8080/${slug}` : `https://whodatidols.com/${slug}`;
            } else {
                liveBtn.href = `/${slug}`;
            }
        }
        if (textarea) textarea.value = 'Dosyalar taranıyor...';
        if (fileListEl) fileListEl.innerHTML = '<div style="padding: 15px; color: rgba(255,255,255,0.4); text-align: center;"><i class="fas fa-spinner fa-spin"></i> Yükleniyor...</div>';

        if (modal) modal.style.display = 'flex';

        fetch(`/admin/api/custom-pages/${id}/files`)
            .then(res => res.json())
            .then(files => {
                currentCpEditorFiles = files || [];
                renderCpEditorFileList(currentCpEditorFiles);
                if (currentCpEditorFiles.length > 0) {
                    window.loadCustomPageFile(currentCpEditorFiles[0]);
                } else {
                    if (textarea) textarea.value = '// Bu sayfada düzenlenebilir metin dosyası bulunamadı.';
                }
            })
            .catch(err => {
                if (fileListEl) fileListEl.innerHTML = `<div style="padding: 15px; color: #ef4444;">Dosyalar listelenemedi: ${escapeHtml(err.message || err)}</div>`;
            });
    };

    function renderCpEditorFileList(files) {
        const container = document.getElementById('cpEditorFileList');
        if (!container) return;

        if (files.length === 0) {
            container.innerHTML = '<div style="padding: 10px; color: rgba(255,255,255,0.4); font-size: 0.8rem;">Dosya yok</div>';
            return;
        }

        container.innerHTML = files.map(path => {
            let icon = 'fa-file-code';
            if (path.endsWith('.html') || path.endsWith('.htm')) icon = 'fa-file-lines';
            else if (path.endsWith('.css')) icon = 'fa-css3-alt';
            else if (path.endsWith('.js')) icon = 'fa-square-js';
            else if (path.endsWith('.json')) icon = 'fa-brackets-curly';

            const isActive = (path === currentCpEditorActivePath);
            return `
                <div class="cp-editor-file-item ${isActive ? 'active' : ''}" onclick="window.loadCustomPageFile('${escapeHtml(path)}')">
                    <i class="fas ${icon}" style="color: ${path.endsWith('.html') ? '#00f0ff' : path.endsWith('.css') ? '#38bdf8' : '#f59e0b'};"></i>
                    <span>${escapeHtml(path)}</span>
                </div>
            `;
        }).join('');
    }

    window.loadCustomPageFile = function (path) {
        if (!currentCpEditorPageId) return;
        currentCpEditorActivePath = path;
        renderCpEditorFileList(currentCpEditorFiles);

        const activePathEl = document.getElementById('cpEditorActiveFilePath');
        const textarea = document.getElementById('cpEditorTextarea');
        if (activePathEl) activePathEl.textContent = path;
        if (textarea) textarea.value = 'Dosya içeriği yükleniyor...';

        fetch(`/admin/api/custom-pages/${currentCpEditorPageId}/file?path=${encodeURIComponent(path)}`)
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    if (textarea) textarea.value = data.content;
                } else {
                    if (textarea) textarea.value = `// Hata: ${data.message || 'Dosya okunamadı'}`;
                }
            })
            .catch(err => {
                if (textarea) textarea.value = `// Ağ hatası: ${err}`;
            });
    };

    window.saveCustomPageFile = function () {
        if (!currentCpEditorPageId || !currentCpEditorActivePath) return;

        const textarea = document.getElementById('cpEditorTextarea');
        const saveBtn = document.getElementById('cpEditorSaveBtn');
        const content = textarea ? textarea.value : '';

        const origHtml = saveBtn.innerHTML;
        saveBtn.disabled = true;
        saveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Kaydediliyor...';

        fetch(`/admin/api/custom-pages/${currentCpEditorPageId}/file`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                path: currentCpEditorActivePath,
                content: content
            })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    saveBtn.innerHTML = '<i class="fas fa-check" style="color: #10b981;"></i> Kaydedildi!';
                    setTimeout(() => {
                        saveBtn.disabled = false;
                        saveBtn.innerHTML = origHtml;
                    }, 1200);
                    window.loadCustomPages();
                } else {
                    alert("Kaydedilemedi: " + (data.message || ''));
                    saveBtn.disabled = false;
                    saveBtn.innerHTML = origHtml;
                }
            })
            .catch(err => {
                alert("Kayıt hatası: " + err);
                saveBtn.disabled = false;
                saveBtn.innerHTML = origHtml;
            });
    };

    window.closeCustomPageEditorModal = function () {
        const modal = document.getElementById('customPageEditorModal');
        if (modal) modal.style.display = 'none';
    };

    /* ============================================================
     * TELİF / DMCA İTİRAZ MERKEZİ (ONAY KUYRUĞU + SAĞLIK TESTİ)
     * ============================================================ */
    let dmcaNoticesCache = [];
    let dmcaSettingsCache = {};
    let currentDmcaAppealId = null;
    let dmcaSearchTimer = null;
    let dmcaCurrentViewTab = 'approval'; // 'approval' | 'table'

    function updateDmcaSidebarBadge(pendingCount) {
        const badge = document.getElementById('sidebar-dmca-pending-badge');
        if (!badge) return;
        const count = Number(pendingCount || 0);
        if (count > 0) {
            badge.textContent = count > 99 ? '99+' : String(count);
            badge.style.display = 'inline-block';
        } else {
            badge.style.display = 'none';
        }
    }

    function dmcaStatusBadgeHtml(notice) {
        const st = (notice.status || 'NEW').toUpperCase();
        if (st === 'REINSTATED') {
            return '<span class="dmca-pill ok"><i class="fas fa-circle-check"></i> Geri Eklendi</span>';
        }
        if (st === 'APPEALED') {
            const rem = notice.remainingBusinessDays;
            if (notice.deadlineExpired) {
                return '<span class="dmca-pill danger"><i class="fas fa-hourglass-end"></i> 14 İş Günü Doldu!</span>';
            }
            const dayTxt = (rem !== null && rem !== undefined) ? ` (${rem} iş günü kaldı)` : '';
            const methodTxt = notice.appealMethod === 'EMAIL_DMCA_AGENT' ? 'Mail 512g' : 'Web Form';
            return `<span class="dmca-pill cyan"><i class="fas fa-hourglass-half"></i> İtiraz Edildi [${methodTxt}]${dayTxt}</span>`;
        }
        if (st === 'ABUSE_REPORTED') {
            return '<span class="dmca-pill warn"><i class="fas fa-file-shield"></i> Suistimal Raporlandı</span>';
        }
        if (st === 'FAKE_FLAGGED') {
            return '<span class="dmca-pill danger"><i class="fas fa-robot"></i> Onay Bekliyor (Sahte İşaretli)</span>';
        }
        if (st === 'IGNORED') {
            return '<span class="dmca-pill"><i class="fas fa-eye-slash"></i> Yoksayıldı</span>';
        }
        return '<span class="dmca-pill warn"><i class="fas fa-bell"></i> Onay Bekliyor</span>';
    }

    function dmcaRiskBadgeHtml(riskLevel) {
        if ((riskLevel || '').toUpperCase() === 'SAFE') {
            return '<span class="dmca-pill ok" title="Video barındırmayan katalog/liste sayfası"><i class="fas fa-shield-check"></i> GÜVENLİ (Katalog)</span>';
        }
        return '<span class="dmca-pill warn" title="Video/bölüm sayfası: 512(g) itirazında yasal bilgiler karşı tarafa gidebilir"><i class="fas fa-triangle-exclamation"></i> VİDEO / BÖLÜM</span>';
    }

    function showDmcaInlineNotice(message, isError = false) {
        const box = document.getElementById('dmcaInlineNotice');
        if (!box) return;
        if (!message) {
            box.style.display = 'none';
            return;
        }
        box.className = `dmca-inline-notice${isError ? ' error' : ''}`;
        box.innerHTML = `<i class="fas ${isError ? 'fa-circle-exclamation' : 'fa-circle-check'}"></i> <span>${escapeHtml(message)}</span>`;
        box.style.display = 'flex';
        clearTimeout(box._timer);
        box._timer = setTimeout(() => {
            box.style.display = 'none';
        }, 4500);
    }

    function renderDmcaReadiness(settings) {
        const statusText = document.getElementById('dmcaSyncStatusText');
        const pillsEl = document.getElementById('dmcaReadinessPills');
        if (statusText) {
            if (settings.lastSyncMsg) {
                const timeStr = settings.lastSyncAt ? new Date(settings.lastSyncAt).toLocaleString('tr-TR') : '';
                statusText.textContent = `Son tarama${timeStr ? ' (' + timeStr + ')' : ''}: ${settings.lastSyncMsg}`;
            } else {
                statusText.textContent = 'Sistem hazır. "Sistem Sağlığı" ile IMAP/SMTP ve DB kontrollerini test edebilirsiniz.';
            }
        }
        if (pillsEl) {
            const wdiPill = settings.wdiMailboxConfigured
                ? '<span class="dmca-pill ok"><i class="fas fa-envelope"></i> telif@whodatidols.com Hazır</span>'
                : '<span class="dmca-pill danger"><i class="fas fa-envelope"></i> MAIL_TELIF_PASSWORD Eksik</span>';
            const bldiziPill = settings.bldiziMailboxConfigured
                ? '<span class="dmca-pill ok"><i class="fas fa-envelope"></i> telif@bldizi.com Hazır</span>'
                : '<span class="dmca-pill warn"><i class="fas fa-envelope"></i> BLDIZI_TELIF_PASSWORD Eksik</span>';
            const legalPill = settings.legalProfileComplete
                ? '<button type="button" class="dmca-pill ok clickable" onclick="window.openDmcaSettingsModal()"><i class="fas fa-id-card"></i> 512(g) Yasal Profil Hazır</button>'
                : '<button type="button" class="dmca-pill warn clickable" onclick="window.openDmcaSettingsModal()" title="Yasal bilgileri doldurmak için tıklayın"><i class="fas fa-id-card"></i> 512(g) Yasal Profil Eksik</button>';
            const lockPill = '<span class="dmca-pill cyan"><i class="fas fa-lock"></i> Onaysız Gönderim Kapalı</span>';
            pillsEl.innerHTML = `${wdiPill}${bldiziPill}${legalPill}${lockPill}`;
        }
    }

    window.runDmcaHealthCheck = function () {
        const btn = document.getElementById('dmcaHealthBtn');
        const panel = document.getElementById('dmcaHealthResultsPanel');
        const listEl = document.getElementById('dmcaHealthChecksList');
        const overallBadge = document.getElementById('dmcaHealthOverallBadge');
        const origHtml = btn ? btn.innerHTML : '';

        if (btn) {
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Doğrulanıyor...';
        }
        if (panel) panel.style.display = 'flex';
        if (listEl) listEl.innerHTML = '<div style="color:rgba(255,255,255,0.6); font-size:0.84rem;"><i class="fas fa-spinner fa-spin"></i> DB, IMAP, SMTP ve yasal ayarlar test ediliyor...</div>';

        fetch('/admin/api/dmca/health-check')
            .then(res => res.json())
            .then(data => {
                if (!data || !data.success) {
                    if (listEl) listEl.innerHTML = `<div style="color:#f87171;">Doğrulama başarısız: ${escapeHtml(data?.message || 'Hata')}</div>`;
                    return;
                }
                const st = (data.overallStatus || 'PARTIAL').toUpperCase();
                if (overallBadge) {
                    if (st === 'HEALTHY') {
                        overallBadge.className = 'dmca-pill ok';
                        overallBadge.textContent = 'TÜM SİSTEMLER SAĞLIKLI';
                    } else if (st === 'ERROR') {
                        overallBadge.className = 'dmca-pill danger';
                        overallBadge.textContent = 'KRİTİK HATA';
                    } else {
                        overallBadge.className = 'dmca-pill warn';
                        overallBadge.textContent = 'KISMİ HAZIR (EKSİKLER VAR)';
                    }
                }
                const checks = data.checks || [];
                if (listEl) {
                    listEl.innerHTML = checks.map(c => {
                        const sev = (c.severity || 'WARN').toLowerCase();
                        const icon = sev === 'ok'
                            ? '<i class="fas fa-circle-check" style="color:#34d399; font-size:1rem; margin-top:2px;"></i>'
                            : (sev === 'error'
                                ? '<i class="fas fa-circle-xmark" style="color:#f87171; font-size:1rem; margin-top:2px;"></i>'
                                : '<i class="fas fa-triangle-exclamation" style="color:#fbbf24; font-size:1rem; margin-top:2px;"></i>');
                        return `
                            <div class="dmca-health-item ${sev}">
                                ${icon}
                                <div>
                                    <div style="font-weight:700; color:#fff; margin-bottom:2px;">${escapeHtml(c.title)}</div>
                                    <div style="color:rgba(255,255,255,0.72); line-height:1.4;">${escapeHtml(c.detail)}</div>
                                </div>
                            </div>
                        `;
                    }).join('');
                }
            })
            .catch(err => {
                if (listEl) listEl.innerHTML = `<div style="color:#f87171;">Bağlantı hatası: ${escapeHtml(err)}</div>`;
            })
            .finally(() => {
                if (btn) {
                    btn.disabled = false;
                    btn.innerHTML = origHtml;
                }
            });
    };

    window.switchDmcaViewTab = function (tab) {
        dmcaCurrentViewTab = tab === 'table' ? 'table' : 'approval';
        const approvalBtn = document.getElementById('dmcaTabApprovalBtn');
        const tableBtn = document.getElementById('dmcaTabTableBtn');
        const approvalWrap = document.getElementById('dmcaApprovalQueueWrap');
        const tableWrap = document.getElementById('dmcaTableWrap');
        const statusFilter = document.getElementById('dmcaStatusFilter');

        if (approvalBtn) approvalBtn.classList.toggle('active', dmcaCurrentViewTab === 'approval');
        if (tableBtn) tableBtn.classList.toggle('active', dmcaCurrentViewTab === 'table');
        if (approvalWrap) approvalWrap.style.display = dmcaCurrentViewTab === 'approval' ? 'flex' : 'none';
        if (tableWrap) tableWrap.style.display = dmcaCurrentViewTab === 'table' ? 'block' : 'none';
        if (statusFilter) statusFilter.style.display = dmcaCurrentViewTab === 'table' ? 'inline-block' : 'none';

        window.loadDmcaNotices();
    };

    window.loadDmcaNotices = function () {
        const site = document.getElementById('dmcaSiteFilter')?.value || 'ALL';
        const status = dmcaCurrentViewTab === 'approval'
            ? 'PENDING_APPROVAL'
            : (document.getElementById('dmcaStatusFilter')?.value || 'ALL');
        const search = document.getElementById('dmcaSearchInput')?.value || '';

        const params = new URLSearchParams({ site, status });
        if (search.trim()) params.set('search', search.trim());

        fetch(`/admin/api/dmca?${params.toString()}`)
            .then(res => res.json())
            .then(data => {
                if (!data || !data.success) return;
                dmcaNoticesCache = data.notices || [];
                dmcaSettingsCache = data.settings || {};

                const stats = data.stats || {};
                const pendingApp = stats.pendingApprovalCount !== undefined ? stats.pendingApprovalCount : (stats.pendingCount || 0);

                const elTotal = document.getElementById('dmcaStatTotal');
                const elPending = document.getElementById('dmcaStatPending');
                const elFake = document.getElementById('dmcaStatFake');
                const elSafe = document.getElementById('dmcaStatSafePending');
                const elAppealed = document.getElementById('dmcaStatAppealed');
                const elOverdue = document.getElementById('dmcaStatOverdue');
                const tabBadge = document.getElementById('dmcaApprovalTabBadge');

                if (elTotal) elTotal.textContent = stats.total || 0;
                if (elPending) elPending.textContent = pendingApp;
                if (elFake) elFake.textContent = stats.fakeCount || 0;
                if (elSafe) elSafe.textContent = stats.safePendingCount || 0;
                if (elAppealed) elAppealed.textContent = stats.appealedCount || 0;
                if (elOverdue) elOverdue.textContent = stats.overdueCount || 0;
                if (tabBadge) tabBadge.textContent = pendingApp;

                updateDmcaSidebarBadge(pendingApp);
                renderDmcaReadiness(dmcaSettingsCache);

                if (dmcaCurrentViewTab === 'approval') {
                    renderDmcaApprovalQueue(dmcaNoticesCache);
                } else {
                    renderDmcaTable(dmcaNoticesCache);
                }
            })
            .catch(err => console.error('DMCA verileri yüklenemedi:', err));
    };

    function renderDmcaApprovalQueue(list) {
        const container = document.getElementById('dmcaApprovalQueueWrap');
        if (!container) return;

        if (!list || list.length === 0) {
            container.innerHTML = `
                <div style="text-align:center; padding: 38px 20px; border:1px dashed rgba(255,255,255,0.12); border-radius:14px; background: rgba(255,255,255,0.015); color:rgba(255,255,255,0.58);">
                    <i class="fas fa-circle-check" style="font-size:2rem; color:var(--primary); margin-bottom:10px; display:block;"></i>
                    <div style="font-weight:700; color:#fff; margin-bottom:4px;">Onay bekleyen telif taslağı yok</div>
                    <div style="font-size:0.82rem;">Yeni bildirim çekmek için <strong>"Mail Kutularını Tara"</strong> veya eldeki mailleri test etmek için <strong>"Mail İçe Aktar"</strong> butonunu kullanabilirsiniz.</div>
                </div>
            `;
            return;
        }

        const legalReady = Boolean(dmcaSettingsCache.legalProfileComplete);

        container.innerHTML = list.map(n => {
            const id = escapeHtml(n.id);
            const siteBadge = n.site === 'bldizi'
                ? '<span class="dmca-pill" style="background:rgba(168,85,247,0.16); border-color:rgba(168,85,247,0.4); color:#d8b4fe;">BLD</span>'
                : '<span class="dmca-pill cyan">WHO DAT IDOLS</span>';
            const scoreClass = n.fakeScore >= 70 ? 'danger' : (n.fakeScore >= 40 ? 'warn' : '');
            const isSensitive = (n.riskLevel || '').toUpperCase() !== 'SAFE';
            const lumenHtml = n.lumenUrl
                ? `<a href="${escapeHtml(n.lumenUrl)}" target="_blank" rel="noopener noreferrer" class="dmca-lumen-link"><i class="fas fa-arrow-up-right-from-square"></i> Lumen #${escapeHtml(n.lumenId || '')}</a>`
                : '';

            return `
                <div class="dmca-approval-card" data-notice-id="${id}">
                    <div class="dmca-approval-card-top">
                        <div style="flex:1; min-width:260px;">
                            <div class="dmca-approval-meta-pills" style="margin-bottom:8px;">
                                ${siteBadge}
                                ${dmcaRiskBadgeHtml(n.riskLevel)}
                                <span class="dmca-pill ${scoreClass}">${n.fakeScore || 0}/100 Sahte</span>
                                <span style="font-size:0.76rem; color:rgba(255,255,255,0.5);">${escapeHtml(n.claimDateText || '-')}</span>
                                ${lumenHtml}
                            </div>
                            <a href="${escapeHtml(n.affectedUrl)}" target="_blank" rel="noopener noreferrer" class="dmca-url-link" style="font-size:0.95rem;">${escapeHtml(n.affectedUrl)}</a>
                            <div style="font-size:0.8rem; color:rgba(255,255,255,0.72); margin-top:4px;">
                                <strong>Hak Sahibi:</strong> ${escapeHtml(n.claimant || '-')} &nbsp;|&nbsp;
                                <strong>Ref ID:</strong> <code class="dmca-code-pill">${escapeHtml(n.referenceId || '-')}</code>
                                <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm" style="padding:2px 8px; font-size:0.72rem;" onclick="window.copyTextDirect('${escapeHtml(n.referenceId || '')}', 'Referans ID')"><i class="fas fa-copy"></i></button>
                            </div>
                        </div>
                    </div>

                    <div class="dmca-desc-text" style="font-size:0.79rem;">
                        <div><strong>Şikayet Özeti:</strong> ${escapeHtml(n.claimDescription || '(Yok)')}</div>
                        <div class="dmca-reasons-text" style="margin-top:5px;"><strong>Analiz:</strong> ${escapeHtml(n.fakeReasons || '-')}</div>
                    </div>

                    <div class="dmca-draft-tabs">
                        <button type="button" class="dmca-draft-tab-btn active" id="draftTabWeb-${id}" onclick="window.switchCardDraftMode('${id}', 'web')">
                            <i class="fas fa-window-maximize"></i> Web Formu Savunması (g.co/legal)
                        </button>
                        <button type="button" class="dmca-draft-tab-btn" id="draftTabMail-${id}" onclick="window.switchCardDraftMode('${id}', 'email')">
                            <i class="fas fa-envelope"></i> 512(g) E-Posta Taslağı (dmca-agent@google.com)
                        </button>
                    </div>

                    <div id="draftWebPane-${id}">
                        <textarea id="cardWebDraft-${id}" rows="5" class="dmca-textarea">${escapeHtml(n.preparedDefenseText || '')}</textarea>
                    </div>

                    <div id="draftMailPane-${id}" style="display:none;">
                        <div class="dmca-email-subject-row">
                            <label for="cardEmailSubject-${id}">E-Posta Konusu (Taslak)</label>
                            <input type="text" id="cardEmailSubject-${id}" class="dmca-input" value="${escapeHtml(n.preparedEmailSubject || '')}" placeholder="Counter-Notice konu başlığı...">
                        </div>
                        <textarea id="cardEmailDraft-${id}" rows="7" class="dmca-textarea">${escapeHtml(n.preparedEmailBody || '')}</textarea>
                        <div class="dmca-approval-lock-note">
                            <i class="fas fa-lock"></i>
                            <span><strong>Onay Kilidi Aktif:</strong> Bu taslak düzenlenebilir durumdadır; siz <em>Onayla &amp; 512(g) Mail Gönder</em> butonuna basıp onaylamadıkça gönderilmez.</span>
                        </div>
                        ${!legalReady ? '<div style="font-size:0.78rem; color:#fbbf24; margin-top:6px;"><i class="fas fa-exclamation-triangle"></i> 512(g) e-posta göndermek için önce <strong>Yasal Ayarlar</strong> kısmını doldurun.</div>' : ''}
                    </div>

                    ${isSensitive ? `
                        <label class="dmca-sensitive-check" style="margin:0; font-size:0.78rem; color:#fcd34d;">
                            <input type="checkbox" id="cardSensitiveCb-${id}">
                            <span>Bu URL <strong>video/bölüm sayfasıdır</strong>; 512(g) mail itirazında yasal bilgilerimin karşı tarafa gidebileceğini onaylıyorum.</span>
                        </label>
                    ` : ''}

                    <div class="dmca-approval-card-actions">
                        <div style="display:flex; gap:8px; flex-wrap:wrap;">
                            <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm" onclick="window.saveDmcaCardDraft('${id}')">
                                <i class="fas fa-floppy-disk"></i> Taslağı Kaydet
                            </button>
                            <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm" onclick="window.refreshDmcaCardDraft('${id}')" title="Güncel yasal profile göre şablondan yeniden oluştur">
                                <i class="fas fa-arrows-rotate"></i> Şablondan Yenile
                            </button>
                            <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm" onclick="window.ignoreDmcaCard('${id}')">
                                <i class="fas fa-eye-slash"></i> Yoksay
                            </button>
                        </div>
                        <div style="display:flex; gap:8px; flex-wrap:wrap;">
                            <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm" onclick="window.copyCardDefenseAndOpen('${id}', '${escapeHtml(n.referenceId || '')}')">
                                <i class="fas fa-arrow-up-right-from-square"></i> Kopyala &amp; g.co/legal
                            </button>
                            <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm" style="border-color:rgba(var(--primary-rgb),0.45); color:var(--primary);" onclick="window.approveCardWebAppeal('${id}')">
                                <i class="fas fa-check"></i> Web İtirazını Onayla
                            </button>
                            <button type="button" class="dmca-toolbar-btn dmca-toolbar-btn-sm dmca-toolbar-btn-primary" onclick="window.approveCardEmailAppeal('${id}', ${isSensitive})">
                                <i class="fas fa-paper-plane"></i> Onayla &amp; 512(g) Mail Gönder
                            </button>
                        </div>
                    </div>
                </div>
            `;
        }).join('');
    }

    window.switchCardDraftMode = function (id, mode) {
        const webPane = document.getElementById(`draftWebPane-${id}`);
        const mailPane = document.getElementById(`draftMailPane-${id}`);
        const webBtn = document.getElementById(`draftTabWeb-${id}`);
        const mailBtn = document.getElementById(`draftTabMail-${id}`);
        const isMail = mode === 'email';
        if (webPane) webPane.style.display = isMail ? 'none' : 'block';
        if (mailPane) mailPane.style.display = isMail ? 'block' : 'none';
        if (webBtn) webBtn.classList.toggle('active', !isMail);
        if (mailBtn) mailBtn.classList.toggle('active', isMail);
    };

    window.copyTextDirect = function (txt, label) {
        if (!txt || txt === '-') return;
        navigator.clipboard?.writeText(txt).then(() => alert(`${label || 'Metin'} kopyalandı: ${txt}`));
    };

    window.saveDmcaCardDraft = function (id) {
        const defenseText = document.getElementById(`cardWebDraft-${id}`)?.value || '';
        const emailSubject = document.getElementById(`cardEmailSubject-${id}`)?.value || '';
        const emailBody = document.getElementById(`cardEmailDraft-${id}`)?.value || '';
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/draft`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ defenseText, emailSubject, emailBody })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    showDmcaInlineNotice('İtiraz taslağı kaydedildi (henüz gönderilmedi, onayınızı bekliyor).');
                } else {
                    showDmcaInlineNotice(data.message || 'Taslak kaydedilemedi.', true);
                }
            })
            .catch(err => showDmcaInlineNotice('Hata: ' + err, true));
    };

    window.refreshDmcaCardDraft = function (id) {
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/refresh-draft`, { method: 'POST' })
            .then(res => res.json())
            .then(data => {
                if (data.success && data.notice) {
                    const n = data.notice;
                    const webTa = document.getElementById(`cardWebDraft-${id}`);
                    const subjIn = document.getElementById(`cardEmailSubject-${id}`);
                    const mailTa = document.getElementById(`cardEmailDraft-${id}`);
                    if (webTa) webTa.value = n.preparedDefenseText || '';
                    if (subjIn) subjIn.value = n.preparedEmailSubject || '';
                    if (mailTa) mailTa.value = n.preparedEmailBody || '';
                    showDmcaInlineNotice('Taslak metinleri güncel yasal profilinize göre yenilendi (gönderilmedi).');
                } else {
                    showDmcaInlineNotice(data.message || 'Taslak yenilenemedi.', true);
                }
            })
            .catch(err => showDmcaInlineNotice('Hata: ' + err, true));
    };

    window.copyCardDefenseAndOpen = function (id, refId) {
        const txt = document.getElementById(`cardWebDraft-${id}`)?.value || '';
        if (navigator.clipboard && txt) {
            navigator.clipboard.writeText(txt).catch(() => {});
        }
        window.open('https://reportcontent.google.com/landing/counter_notice', '_blank', 'noopener');
        if (refId && refId !== '-') {
            alert('Savunma taslağı panoya kopyalandı! Açılan Google formunda Referans ID alanına şunu yapıştırın:\n\n' + refId);
        }
    };

    window.approveCardWebAppeal = function (id) {
        const defenseText = document.getElementById(`cardWebDraft-${id}`)?.value || '';
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/mark-web-appealed`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ defenseText })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert('Onaylandı! Web formu itirazı işlendi ve 14 iş günü sayacı başlatıldı.');
                    window.loadDmcaNotices();
                } else {
                    alert(data.message || 'İşlem başarısız.');
                }
            })
            .catch(err => alert('Hata: ' + err));
    };

    window.approveCardEmailAppeal = function (id, isSensitive) {
        const allowSensitive = isSensitive ? Boolean(document.getElementById(`cardSensitiveCb-${id}`)?.checked) : false;
        if (isSensitive && !allowSensitive) {
            alert('Bu URL video/bölüm sayfasıdır. Onay kutusunu işaretlemeden 512(g) e-posta karşı bildirimi gönderilemez.');
            return;
        }
        if (!confirm('Onayınız ile Google Copyright Agent (dmca-agent@google.com) adresine 17 U.S.C. § 512(g) karşı bildirimi gönderilsin mi?')) {
            return;
        }
        const customSubject = document.getElementById(`cardEmailSubject-${id}`)?.value || '';
        const customBody = document.getElementById(`cardEmailDraft-${id}`)?.value || '';
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/send-email-appeal`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ allowSensitive, customSubject, customBody })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    showDmcaInlineNotice(data.message || 'Onayınız ile karşı bildirim e-postası gönderildi!');
                    window.loadDmcaNotices();
                } else {
                    showDmcaInlineNotice('Gönderilemedi: ' + (data.message || 'Bilinmeyen hata'), true);
                }
            })
            .catch(err => showDmcaInlineNotice('Bağlantı hatası: ' + err, true));
    };

    window.ignoreDmcaCard = function (id) {
        if (!confirm('Bu bildirimi itiraz etmeden "Yoksayıldı" olarak işaretlemek istiyor musunuz?')) return;
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/status`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ status: 'IGNORED' })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) window.loadDmcaNotices();
            });
    };

    function renderDmcaTable(list) {
        const tbody = document.getElementById('dmcaTableBody');
        if (!tbody) return;
        const selectAllEl = document.getElementById('dmcaSelectAll');
        if (selectAllEl) selectAllEl.checked = false;

        if (!list || list.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 34px; color: rgba(255,255,255,0.45);">Kayıt bulunamadı. "Mail Kutularını Tara" veya "Mail Yapıştır / İçe Aktar" ile başlayabilirsiniz.</td></tr>';
            return;
        }

        tbody.innerHTML = list.map(n => {
            const siteBadge = n.site === 'bldizi'
                ? '<span class="dmca-pill" style="background:rgba(168,85,247,0.16); border-color:rgba(168,85,247,0.4); color:#d8b4fe;">BLD</span>'
                : '<span class="dmca-pill cyan">WDI</span>';
            const dateDisplay = n.claimDateText || (n.createdAt ? new Date(n.createdAt).toLocaleDateString('tr-TR') : '-');
            const lumenHtml = n.lumenUrl
                ? `<a href="${escapeHtml(n.lumenUrl)}" target="_blank" rel="noopener noreferrer" class="dmca-lumen-link"><i class="fas fa-arrow-up-right-from-square"></i> Lumen #${escapeHtml(n.lumenId || '')}</a>`
                : '<span style="opacity:0.45; font-size:0.78rem;">Lumen linki yok</span>';
            const refHtml = n.referenceId
                ? `<div style="margin-top:4px;"><code class="dmca-code-pill">${escapeHtml(n.referenceId)}</code></div>`
                : '';
            const scoreClass = n.fakeScore >= 70 ? 'danger' : (n.fakeScore >= 40 ? 'warn' : '');
            const scoreBadge = `<span class="dmca-pill ${scoreClass}">${n.fakeScore || 0}/100 Sahte</span>`;

            return `
                <tr>
                    <td><input type="checkbox" class="dmca-row-check" value="${escapeHtml(n.id)}"></td>
                    <td>
                        ${siteBadge}
                        <div style="font-size:0.76rem; color:rgba(255,255,255,0.55); margin-top:5px;">${escapeHtml(dateDisplay)}</div>
                    </td>
                    <td>
                        <a href="${escapeHtml(n.affectedUrl)}" target="_blank" rel="noopener noreferrer" class="dmca-url-link">${escapeHtml(n.affectedUrl)}</a>
                        <div>${dmcaRiskBadgeHtml(n.riskLevel)}</div>
                    </td>
                    <td>
                        ${lumenHtml}
                        ${refHtml}
                    </td>
                    <td>
                        <div style="font-weight:600; color:#fff; font-size:0.84rem;">${escapeHtml(n.claimant || '-')}</div>
                        <div style="margin-top:4px;" title="${escapeHtml(n.fakeReasons || '')}">${scoreBadge}</div>
                    </td>
                    <td>${dmcaStatusBadgeHtml(n)}</td>
                    <td>
                        <div style="display:flex; gap:6px; flex-wrap:wrap;">
                            <button type="button" class="btn btn-primary btn-sm" onclick="window.openDmcaAppealModal('${escapeHtml(n.id)}')">
                                <i class="fas fa-gavel"></i> İtiraz / Detay
                            </button>
                            <button type="button" class="btn btn-secondary btn-sm" title="Google'a Geri Eklendi İşaretle" onclick="window.quickMarkDmcaReinstated('${escapeHtml(n.id)}')">
                                <i class="fas fa-check"></i>
                            </button>
                            <button type="button" class="btn btn-danger btn-sm" title="Sil" onclick="window.deleteDmcaNotice('${escapeHtml(n.id)}')">
                                <i class="fas fa-trash"></i>
                            </button>
                        </div>
                    </td>
                </tr>
            `;
        }).join('');
    }

    window.handleDmcaSearchInput = function () {
        if (dmcaSearchTimer) clearTimeout(dmcaSearchTimer);
        dmcaSearchTimer = setTimeout(() => window.loadDmcaNotices(), 280);
    };

    window.toggleDmcaSelectAll = function (master) {
        document.querySelectorAll('.dmca-row-check').forEach(cb => {
            cb.checked = Boolean(master.checked);
        });
    };

    function getSelectedDmcaIds() {
        return Array.from(document.querySelectorAll('.dmca-row-check:checked')).map(cb => cb.value);
    }

    window.syncDmcaMailboxes = function () {
        const btn = document.getElementById('dmcaSyncBtn');
        const origHtml = btn ? btn.innerHTML : '';
        if (btn) {
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Taranıyor...';
        }
        fetch('/admin/api/dmca/sync', { method: 'POST' })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    const warnTxt = (data.warnings && data.warnings.length > 0)
                        ? '\n\nUyarılar:\n- ' + data.warnings.join('\n- ')
                        : '';
                    alert((data.message || 'Tarama tamamlandı.') + warnTxt);
                    window.loadDmcaNotices();
                } else {
                    alert('Tarama hatası: ' + (data.message || 'Bilinmeyen hata'));
                }
            })
            .catch(err => alert('Bağlantı hatası: ' + err))
            .finally(() => {
                if (btn) {
                    btn.disabled = false;
                    btn.innerHTML = origHtml;
                }
            });
    };

    /* --- MANUEL / TOPLU MAİL İÇE AKTARMA --- */
    window.openDmcaImportModal = function () {
        const modal = document.getElementById('dmcaImportModal');
        const ta = document.getElementById('dmcaImportTextarea');
        if (ta) ta.value = '';
        if (modal) modal.style.display = 'flex';
    };

    window.closeDmcaImportModal = function () {
        const modal = document.getElementById('dmcaImportModal');
        if (modal) modal.style.display = 'none';
    };

    window.submitDmcaImport = function () {
        const rawText = document.getElementById('dmcaImportTextarea')?.value || '';
        const defaultSite = document.getElementById('dmcaImportSiteSelect')?.value || 'whodatidols';
        const btn = document.getElementById('dmcaImportSubmitBtn');
        if (!rawText.trim()) {
            alert('Lütfen en az bir telif e-postası metni yapıştırın.');
            return;
        }
        const orig = btn ? btn.innerHTML : '';
        if (btn) {
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Ayrıştırılıyor...';
        }
        fetch('/admin/api/dmca/parse', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ rawText, defaultSite })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert(`Ayrıştırılan: ${data.parsedCount || 0} | Onay Kuyruğuna Eklenen: ${data.savedCount || 0} | Mükerrer Atlanan: ${data.duplicateCount || 0}`);
                    window.closeDmcaImportModal();
                    window.switchDmcaViewTab('approval');
                } else {
                    alert(data.message || 'Ayrıştırma başarısız.');
                }
            })
            .catch(err => alert('Hata: ' + err))
            .finally(() => {
                if (btn) {
                    btn.disabled = false;
                    btn.innerHTML = orig;
                }
            });
    };

    /* --- İTİRAZ & DETAY MODALI --- */
    window.openDmcaAppealModal = function (id) {
        currentDmcaAppealId = id;
        const modal = document.getElementById('dmcaAppealModal');
        if (modal) modal.style.display = 'flex';

        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/prepare-appeal`, { method: 'POST' })
            .then(res => res.json())
            .then(data => {
                if (!data || !data.success || !data.notice) {
                    alert(data?.message || 'Kayıt detayları alınamadı.');
                    return;
                }
                const n = data.notice;
                const alertEl = document.getElementById('dmcaAppealRiskAlert');
                if (alertEl) {
                    if (!data.isSensitive) {
                        alertEl.className = 'dmca-risk-alert safe';
                        alertEl.innerHTML = '<i class="fas fa-shield-check"></i> <strong>GÜVENLİ KATALOG/LİSTE URL:</strong> Bu sayfada doğrudan video oynatma bulunmadığı için hem Web Formu hem de 512(g) e-posta karşı bildirimi düşük yasal risk taşır.';
                    } else {
                        alertEl.className = 'dmca-risk-alert sensitive';
                        alertEl.innerHTML = '<i class="fas fa-triangle-exclamation"></i> <strong>VİDEO / BÖLÜM URL UYARISI:</strong> 17 U.S.C. § 512(g) resmi karşı bildirimi gönderildiğinde adınız/adresiniz karşı tarafa iletilir ve dava açma süresi (10-14 iş günü) başlar. Bu sayfalar için öncelikle <em>Toplu Suistimal Raporu</em> veya manuel kontrol önerilir.';
                    }
                }

                const urlEl = document.getElementById('dmcaModalUrl');
                if (urlEl) {
                    urlEl.textContent = n.affectedUrl || '-';
                    urlEl.href = n.affectedUrl || '#';
                }
                const refEl = document.getElementById('dmcaModalRefId');
                if (refEl) refEl.textContent = n.referenceId || '-';

                const lumenEl = document.getElementById('dmcaModalLumen');
                if (lumenEl) {
                    lumenEl.textContent = n.lumenUrl || 'Lumen linki bulunamadı';
                    lumenEl.href = n.lumenUrl || '#';
                }

                const claimantEl = document.getElementById('dmcaModalClaimant');
                if (claimantEl) {
                    claimantEl.innerHTML = `<strong>${escapeHtml(n.claimant || '-')}</strong> &nbsp; <span class="dmca-pill ${n.fakeScore >= 50 ? 'danger' : ''}">${n.fakeScore || 0}/100</span>`;
                }

                const descEl = document.getElementById('dmcaModalDescription');
                if (descEl) descEl.textContent = n.claimDescription || '(Açıklama metni yok)';

                const reasonsEl = document.getElementById('dmcaModalFakeReasons');
                if (reasonsEl) reasonsEl.textContent = 'Tespit Edilen Bulgular: ' + (n.fakeReasons || '-');

                const webTa = document.getElementById('dmcaWebDefenseText');
                if (webTa) webTa.value = data.defenseText || '';

                const emailTa = document.getElementById('dmcaEmailBodyText');
                if (emailTa) emailTa.value = data.emailBody || '';

                const legalNoticeEl = document.getElementById('dmcaEmailLegalNotice');
                if (legalNoticeEl) {
                    if (data.legalProfileComplete) {
                        legalNoticeEl.innerHTML = `<span style="color:#34d399;"><i class="fas fa-check-circle"></i> Yasal profil hazır. Gönderen: <code>${escapeHtml(data.senderAccount || '')}</code> &rarr; Hedef: <code>${escapeHtml(data.emailTo || '')}</code></span>`;
                    } else {
                        legalNoticeEl.innerHTML = `<span style="color:#fbbf24;"><i class="fas fa-exclamation-circle"></i> Otomatik e-posta itirazı için önce <a href="#" onclick="event.preventDefault(); window.openDmcaSettingsModal();" style="color:#00f0ff; text-decoration:underline;">Yasal Bilgiler &amp; Ayarlar</a> alanlarını doldurmalısınız.</span>`;
                    }
                }

                const sensitiveWrap = document.getElementById('dmcaSensitiveConfirmWrap');
                const sensitiveCb = document.getElementById('dmcaSensitiveConfirmCheckbox');
                if (sensitiveCb) sensitiveCb.checked = false;
                if (sensitiveWrap) sensitiveWrap.style.display = data.isSensitive ? 'flex' : 'none';

                const statusSel = document.getElementById('dmcaModalStatusSelect');
                if (statusSel) statusSel.value = n.status || 'NEW';
                const notesTa = document.getElementById('dmcaModalNotesText');
                if (notesTa) notesTa.value = n.notes || '';
            })
            .catch(err => alert('Detay yüklenemedi: ' + err));
    };

    window.closeDmcaAppealModal = function () {
        const modal = document.getElementById('dmcaAppealModal');
        if (modal) modal.style.display = 'none';
    };

    window.copyDmcaRefId = function () {
        const txt = document.getElementById('dmcaModalRefId')?.textContent || '';
        if (!txt || txt === '-') return;
        navigator.clipboard?.writeText(txt).then(() => alert('Referans ID kopyalandı: ' + txt));
    };

    window.copyDmcaWebDefenseAndOpen = function () {
        const refId = document.getElementById('dmcaModalRefId')?.textContent || '';
        const txt = document.getElementById('dmcaWebDefenseText')?.value || '';
        if (navigator.clipboard && txt) {
            navigator.clipboard.writeText(txt).catch(() => {});
        }
        window.open('https://reportcontent.google.com/landing/counter_notice', '_blank', 'noopener');
        if (refId && refId !== '-') {
            alert('Savunma metni panoya kopyalandı! Açılan Google formunda Referans Kimliği alanına şunu yapıştırın:\n\n' + refId);
        }
    };

    window.markDmcaWebAppealed = function () {
        if (!currentDmcaAppealId) return;
        fetch(`/admin/api/dmca/${encodeURIComponent(currentDmcaAppealId)}/mark-web-appealed`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                notes: document.getElementById('dmcaModalNotesText')?.value || '',
                defenseText: document.getElementById('dmcaWebDefenseText')?.value || ''
            })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert('Kayıt "İtiraz Edildi (Web Form)" olarak işaretlendi ve 14 iş günü sayacı başlatıldı.');
                    window.closeDmcaAppealModal();
                    window.loadDmcaNotices();
                } else {
                    alert(data.message || 'Güncellenemedi.');
                }
            })
            .catch(err => alert('Hata: ' + err));
    };

    window.sendDmcaEmailAppeal = function () {
        if (!currentDmcaAppealId) return;
        const sensitiveWrap = document.getElementById('dmcaSensitiveConfirmWrap');
        const isSensitiveVisible = sensitiveWrap && sensitiveWrap.style.display !== 'none';
        const allowSensitive = isSensitiveVisible
            ? Boolean(document.getElementById('dmcaSensitiveConfirmCheckbox')?.checked)
            : false;

        if (isSensitiveVisible && !allowSensitive) {
            alert('Video/Bölüm URL\'si için 512(g) e-posta karşı bildirimi göndermeden önce onay kutusunu işaretlemelisiniz.');
            return;
        }
        if (!confirm('Google Copyright Agent (dmca-agent@google.com) adresine resmi 17 U.S.C. § 512(g) karşı bildirim e-postası gönderilsin mi?')) {
            return;
        }

        const btn = document.getElementById('dmcaSendEmailBtn');
        const orig = btn ? btn.innerHTML : '';
        if (btn) {
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Gönderiliyor...';
        }

        const customBody = document.getElementById('dmcaEmailBodyText')?.value || '';
        fetch(`/admin/api/dmca/${encodeURIComponent(currentDmcaAppealId)}/send-email-appeal`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ allowSensitive, customBody })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert(data.message || 'Karşı bildirim e-postası gönderildi ve 14 iş günü sayacı başlatıldı!');
                    window.closeDmcaAppealModal();
                    window.loadDmcaNotices();
                } else {
                    alert('Gönderilemedi: ' + (data.message || 'Bilinmeyen hata'));
                }
            })
            .catch(err => alert('Bağlantı hatası: ' + err))
            .finally(() => {
                if (btn) {
                    btn.disabled = false;
                    btn.innerHTML = orig;
                }
            });
    };

    window.saveDmcaModalStatus = function () {
        if (!currentDmcaAppealId) return;
        const status = document.getElementById('dmcaModalStatusSelect')?.value || 'NEW';
        const notes = document.getElementById('dmcaModalNotesText')?.value || '';

        fetch(`/admin/api/dmca/${encodeURIComponent(currentDmcaAppealId)}/status`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ status, notes })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    window.closeDmcaAppealModal();
                    window.loadDmcaNotices();
                } else {
                    alert(data.message || 'Kaydedilemedi.');
                }
            })
            .catch(err => alert('Hata: ' + err));
    };

    window.quickMarkDmcaReinstated = function (id) {
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}/status`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ status: 'REINSTATED' })
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) window.loadDmcaNotices();
            });
    };

    window.deleteDmcaNotice = function (id) {
        if (!confirm('Bu DMCA kaydını veritabanından silmek istediğinize emin misiniz?')) return;
        fetch(`/admin/api/dmca/${encodeURIComponent(id)}`, { method: 'DELETE' })
            .then(res => res.json())
            .then(data => {
                if (data.success) window.loadDmcaNotices();
            });
    };

    /* --- TOPLU SUİSTİMAL RAPORU --- */
    let lastAbuseIds = [];
    window.openDmcaBulkAbuseModal = function () {
        const selected = getSelectedDmcaIds();
        lastAbuseIds = selected;

        fetch('/admin/api/dmca/bulk-abuse-report', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ids: selected, markReported: false })
        })
            .then(res => res.json())
            .then(data => {
                if (!data.success) {
                    alert(data.message || 'Rapor oluşturulamadı.');
                    return;
                }
                const ta = document.getElementById('dmcaAbuseReportText');
                const cntEl = document.getElementById('dmcaAbuseCount');
                if (ta) ta.value = data.reportText || '';
                if (cntEl) cntEl.textContent = data.count || 0;
                const modal = document.getElementById('dmcaAbuseModal');
                if (modal) modal.style.display = 'flex';
            })
            .catch(err => alert('Hata: ' + err));
    };

    window.closeDmcaAbuseModal = function () {
        const modal = document.getElementById('dmcaAbuseModal');
        if (modal) modal.style.display = 'none';
    };

    window.copyDmcaAbuseReport = function (markReported) {
        const text = document.getElementById('dmcaAbuseReportText')?.value || '';
        if (navigator.clipboard && text) {
            navigator.clipboard.writeText(text).catch(() => {});
        }
        if (!markReported) {
            alert('Toplu suistimal raporu panoya kopyalandı.');
            return;
        }
        fetch('/admin/api/dmca/bulk-abuse-report', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ids: lastAbuseIds, markReported: true })
        })
            .then(res => res.json())
            .then(() => {
                alert('Rapor panoya kopyalandı ve seçili bekleyen bildirimler "Suistimal Raporlandı" olarak işaretlendi.');
                window.closeDmcaAbuseModal();
                window.loadDmcaNotices();
            });
    };

    /* --- YASAL PROFİL & AYARLAR --- */
    window.openDmcaSettingsModal = function () {
        fetch('/admin/api/dmca/settings')
            .then(res => res.json())
            .then(s => {
                document.getElementById('dmcaSetFullName').value = s.fullName || '';
                document.getElementById('dmcaSetTitle').value = s.title || '';
                document.getElementById('dmcaSetPhone').value = s.phone || '';
                document.getElementById('dmcaSetEmail').value = s.email || '';
                document.getElementById('dmcaSetCountry').value = s.country || 'Turkey';
                document.getElementById('dmcaSetSignature').value = s.signature || '';
                document.getElementById('dmcaSetAddress').value = s.address || '';
                document.getElementById('dmcaSetAutoSync').checked = s.autoSyncEnabled !== false;
                const modal = document.getElementById('dmcaSettingsModal');
                if (modal) modal.style.display = 'flex';
            })
            .catch(err => alert('Ayarlar yüklenemedi: ' + err));
    };

    window.closeDmcaSettingsModal = function () {
        const modal = document.getElementById('dmcaSettingsModal');
        if (modal) modal.style.display = 'none';
    };

    window.saveDmcaSettings = function () {
        const payload = {
            fullName: document.getElementById('dmcaSetFullName')?.value || '',
            title: document.getElementById('dmcaSetTitle')?.value || '',
            phone: document.getElementById('dmcaSetPhone')?.value || '',
            email: document.getElementById('dmcaSetEmail')?.value || '',
            country: document.getElementById('dmcaSetCountry')?.value || 'Turkey',
            signature: document.getElementById('dmcaSetSignature')?.value || '',
            address: document.getElementById('dmcaSetAddress')?.value || '',
            autoSyncEnabled: Boolean(document.getElementById('dmcaSetAutoSync')?.checked)
        };
        fetch('/admin/api/dmca/settings', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        })
            .then(res => res.json())
            .then(data => {
                if (data.success) {
                    alert('DMCA yasal profil ayarları kaydedildi ve onay bekleyen taslaklar güncellendi.');
                    window.closeDmcaSettingsModal();
                    window.loadDmcaNotices();
                } else {
                    alert('Ayarlar kaydedilemedi.');
                }
            })
            .catch(err => alert('Hata: ' + err));
    };

    // Panel açılışında sidebar DMCA rozetini güncelle
    fetch('/admin/api/dmca?site=ALL&status=PENDING_APPROVAL')
        .then(res => res.ok ? res.json() : null)
        .then(data => {
            if (data && data.stats) {
                const pending = data.stats.pendingApprovalCount !== undefined ? data.stats.pendingApprovalCount : (data.stats.pendingCount || 0);
                updateDmcaSidebarBadge(pending);
            }
        })
        .catch(() => {});

})();

/* ==========================================================================
   KULLANICI BAZLI ROZET YÖNETİMİ MODALI (ADMIN PANEL)
   ========================================================================== */
(function () {
    let modalInitialized = false;
    let activeBadgeUserId = null;
    let activeBadgePayload = null;
    let modalStatusFilter = 'ALL';
    let activeBadgePlatform = 'whodatidols';

    function esc(val) {
        if (val === null || val === undefined) return '';
        return String(val)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    function translateCategory(cat) {
        const map = {
            GENEL: 'Genel',
            IZLEME: 'İzleme',
            TOPLULUK: 'Topluluk',
            KESIF: 'Keşif',
            GIZEM: 'Gizem',
            OZEL: 'Özel'
        };
        return map[cat] || cat || '';
    }

    function translateRarity(rarity) {
        const map = {
            COMMON: 'Yaygın',
            RARE: 'Nadir',
            EPIC: 'Epik',
            LEGENDARY: 'Efsanevi',
            MYTHIC: 'Mitik'
        };
        return map[rarity] || rarity || '';
    }

    function initUserBadgesModalControls() {
        if (modalInitialized) return;
        modalInitialized = true;

        const modal = document.getElementById('userBadgesModal');
        if (modal) {
            modal.addEventListener('click', (e) => {
                if (e.target === modal) {
                    window.closeUserBadgesModal();
                }
            });
        }

        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && modal && modal.classList.contains('active')) {
                window.closeUserBadgesModal();
            }
        });

        document.querySelectorAll('#userBadgePlatformTabs .ubm-platform-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                const nextPlatform = tab.dataset.platform || 'whodatidols';
                if (nextPlatform === activeBadgePlatform) return;
                activeBadgePlatform = nextPlatform;
                document.querySelectorAll('#userBadgePlatformTabs .ubm-platform-tab').forEach(t => {
                    t.classList.toggle('active', t.dataset.platform === activeBadgePlatform);
                });
                if (activeBadgeUserId) {
                    loadUserBadges(activeBadgeUserId, activeBadgePlatform);
                }
            });
        });

        document.querySelectorAll('#userBadgeStatusTabs .ubm-status-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                document.querySelectorAll('#userBadgeStatusTabs .ubm-status-tab').forEach(t => t.classList.remove('active'));
                tab.classList.add('active');
                modalStatusFilter = tab.dataset.status || 'ALL';
                renderModalBadgesGrid();
            });
        });

        const textInput = document.getElementById('userBadgeFilterText');
        const catSelect = document.getElementById('userBadgeFilterCategory');
        if (textInput) textInput.addEventListener('input', renderModalBadgesGrid);
        if (catSelect) catSelect.addEventListener('change', renderModalBadgesGrid);
    }

    function showModalNotice(text, isError = false) {
        const box = document.getElementById('userBadgesModalNotice');
        if (!box) return;
        if (!text) {
            box.style.display = 'none';
            return;
        }
        box.className = `ubm-notice${isError ? ' error' : ''}`;
        box.innerHTML = `<i class="fas ${isError ? 'fa-circle-exclamation' : 'fa-circle-check'}"></i> <span>${esc(text)}</span>`;
        box.style.display = 'flex';
        clearTimeout(box._timer);
        box._timer = setTimeout(() => {
            box.style.display = 'none';
        }, 3800);
    }

    window.closeUserBadgesModal = function () {
        const modal = document.getElementById('userBadgesModal');
        if (modal) {
            modal.classList.remove('active');
            modal.style.display = 'none';
        }
    };

    async function loadUserBadges(userId, platform) {
        if (!userId) return;
        const heroEl = document.getElementById('userBadgesModalHero');
        const gridEl = document.getElementById('userBadgesModalGrid');
        const subEl = document.getElementById('userBadgesModalSubtitle');

        activeBadgePayload = null;
        showModalNotice('');
        if (subEl) subEl.textContent = 'Yükleniyor...';
        if (heroEl) heroEl.innerHTML = '<div style="color:var(--text-muted); font-size:0.88rem;"><i class="fas fa-spinner fa-spin"></i> Kullanıcı bilgileri getiriliyor...</div>';
        if (gridEl) gridEl.innerHTML = '<div class="ubm-empty-state"><i class="fas fa-spinner fa-spin"></i> Rozetler yükleniyor...</div>';

        try {
            const res = await fetch(`/admin/badges/user/${encodeURIComponent(userId)}?platform=${encodeURIComponent(platform || 'whodatidols')}`);
            const data = await res.json();
            if (!res.ok || !data.success) {
                if (gridEl) gridEl.innerHTML = '<div class="ubm-empty-state">Kullanıcı rozetleri yüklenemedi.</div>';
                showModalNotice(data.message || 'Rozet verileri alınamadı.', true);
                return;
            }
            activeBadgePayload = data;
            renderModalHero(data);
            renderModalBadgesGrid();
        } catch (err) {
            if (gridEl) gridEl.innerHTML = '<div class="ubm-empty-state">Sunucu ile bağlantı kurulamadı.</div>';
        }
    }

    window.openUserBadgesInAdmin = async function (userId) {
        if (!userId) return;
        initUserBadgesModalControls();
        activeBadgeUserId = userId;
        modalStatusFilter = 'ALL';
        activeBadgePlatform = 'whodatidols';

        document.querySelectorAll('#userBadgePlatformTabs .ubm-platform-tab').forEach(t => {
            t.classList.toggle('active', t.dataset.platform === 'whodatidols');
        });
        document.querySelectorAll('#userBadgeStatusTabs .ubm-status-tab').forEach(t => {
            t.classList.toggle('active', t.dataset.status === 'ALL');
        });
        const textInput = document.getElementById('userBadgeFilterText');
        const catSelect = document.getElementById('userBadgeFilterCategory');
        if (textInput) textInput.value = '';
        if (catSelect) catSelect.value = 'ALL';

        const modal = document.getElementById('userBadgesModal');
        if (modal) {
            modal.style.display = 'flex';
            modal.classList.add('active');
        }
        await loadUserBadges(userId, activeBadgePlatform);
    };

    function renderModalHero(data) {
        const heroEl = document.getElementById('userBadgesModalHero');
        const subEl = document.getElementById('userBadgesModalSubtitle');
        if (!heroEl || !data || !data.user) return;

        const u = data.user;
        const platform = data.platform || activeBadgePlatform;
        const platformLabel = platform === 'bldizi' ? 'BLD' : 'Who Dat Idols?';
        const profileUrl = platform === 'bldizi'
            ? `https://bldizi.com/profile/${encodeURIComponent(u.nickname)}`
            : `/profile/${encodeURIComponent(u.nickname)}`;
        const fullName = `${u.name || ''} ${u.surname || ''}`.trim();
        const frameName = u.avatarFrame && u.avatarFrame.name ? u.avatarFrame.name : 'Yok';
        const titleName = u.profileTitle && u.profileTitle.name ? u.profileTitle.name : 'Yok';
        const unlockedCount = data.unlockedCount ?? 0;
        const totalCount = data.totalCount ?? 43;
        const pct = data.completionPercent ?? 0;
        const userLevel = data.level ?? 1;
        const userXp = data.xp ?? 0;

        if (subEl) {
            subEl.textContent = `@${u.nickname} kullanıcısının ${platformLabel} rozetlerini verin, geri alın veya yeniden hesaplayın.`;
        }

        heroEl.innerHTML = `
            <div class="ubm-hero-left">
                <div class="ubm-hero-avatar">${esc((u.nickname || 'U').charAt(0).toUpperCase())}</div>
                <div class="ubm-hero-info">
                    <div class="ubm-hero-name">
                        <span>@${esc(u.nickname)}</span>
                        ${fullName ? `<span style="font-weight:500; font-size:0.86rem; color:var(--text-muted);">(${esc(fullName)})</span>` : ''}
                        <span class="ubm-pill">${esc(u.role || 'USER')}</span>
                        <span class="ubm-pill">${esc(platformLabel)}</span>
                    </div>
                    <div class="ubm-hero-sub">
                        Sv.${userLevel} (${userXp} XP) • Çerçeve: <strong style="color:#fff;">${esc(frameName)}</strong> • Unvan: <strong style="color:#fff;">${esc(titleName)}</strong>
                    </div>
                    <div class="ubm-hero-progress-wrap">
                        <div class="ubm-hero-progress-meta">
                            <span>${unlockedCount} / ${totalCount} Rozet</span>
                            <span>%${pct}</span>
                        </div>
                        <div class="ubm-hero-progress-track">
                            <div class="ubm-hero-progress-fill" style="width:${Math.min(100, Math.max(0, pct))}%"></div>
                        </div>
                    </div>
                </div>
            </div>
            <div class="ubm-hero-actions">
                <a href="${profileUrl}" target="_blank" class="btn btn-secondary" style="padding:9px 14px; font-size:0.82rem; text-decoration:none;">
                    <i class="fas fa-external-link-alt"></i> Profili Aç
                </a>
                <button type="button" class="btn btn-primary" id="ubmRecalculateBtn" style="padding:9px 14px; font-size:0.82rem;">
                    <i class="fas fa-sync-alt"></i> Yeniden Hesapla
                </button>
            </div>
        `;

        const recalcBtn = document.getElementById('ubmRecalculateBtn');
        if (recalcBtn) {
            recalcBtn.addEventListener('click', async () => {
                recalcBtn.disabled = true;
                try {
                    const res = await fetch(`/admin/badges/recalculate/${encodeURIComponent(u.id)}?platform=${encodeURIComponent(activeBadgePlatform)}`, { method: 'POST' });
                    const updated = await res.json();
                    if (res.ok && updated.success) {
                        activeBadgePayload = updated;
                        renderModalHero(updated);
                        renderModalBadgesGrid();
                        showModalNotice(updated.message || 'Başarım kuralları yeniden hesaplandı.');
                    } else {
                        showModalNotice(updated.message || 'Yeniden hesaplama başarısız.', true);
                    }
                } catch {
                    showModalNotice('Sunucu hatası oluştu.', true);
                } finally {
                    recalcBtn.disabled = false;
                }
            });
        }
    }

    function renderModalBadgesGrid() {
        const gridEl = document.getElementById('userBadgesModalGrid');
        if (!gridEl || !activeBadgePayload) return;

        const textQ = (document.getElementById('userBadgeFilterText')?.value || '').trim().toLowerCase();
        const catF = document.getElementById('userBadgeFilterCategory')?.value || 'ALL';
        const allItems = Array.isArray(activeBadgePayload.items) ? activeBadgePayload.items : [];

        const filtered = allItems.filter(b => {
            if (catF !== 'ALL' && b.category !== catF) return false;
            if (modalStatusFilter === 'UNLOCKED' && !b.unlocked) return false;
            if (modalStatusFilter === 'LOCKED' && b.unlocked) return false;
            if (modalStatusFilter === 'REVOKED' && !b.revokedByAdmin) return false;
            if (textQ) {
                const hay = `${b.name || ''} ${b.code || ''} ${b.description || ''}`.toLowerCase();
                if (!hay.includes(textQ)) return false;
            }
            return true;
        });

        if (!filtered.length) {
            gridEl.innerHTML = '<div class="ubm-empty-state">Seçilen filtrelere uygun rozet bulunamadı.</div>';
            return;
        }

        const uid = activeBadgeUserId;
        gridEl.innerHTML = filtered.map(b => {
            const accent = b.colorHex || '#1ed760';
            const cardCls = b.unlocked ? 'unlocked' : (b.revokedByAdmin ? 'revoked' : '');
            const tier = b.currentTier ?? (b.unlocked ? 1 : 0);
            const maxTier = b.maxTier ?? 1;
            const tierBadge = b.tiered
                ? `<span class="ubm-pill" style="border:1px solid ${esc(accent)}55;color:${esc(accent)};">Sv.${tier}/${maxTier}</span>`
                : '';
            const statusPill = b.unlocked
                ? `<span class="ubm-pill unlocked"><i class="fas fa-check"></i> Kazanıldı${b.showcased ? ' • Vitrinde' : ''}</span>`
                : (b.revokedByAdmin
                    ? `<span class="ubm-pill revoked"><i class="fas fa-ban"></i> Kaldırıldı</span>`
                    : `<span class="ubm-pill"><i class="fas fa-lock"></i> Kilitli</span>`);

            const upgradeBtn = b.unlocked && b.tiered && tier < maxTier
                ? `<button type="button" class="ubm-action-btn grant" data-action="grant" data-code="${esc(b.code)}"><i class="fas fa-arrow-up"></i> Sv.${tier + 1}</button>`
                : '';
            const actionBtn = b.unlocked
                ? `${upgradeBtn}<button type="button" class="ubm-action-btn revoke" data-action="revoke" data-code="${esc(b.code)}"><i class="fas fa-trash-alt"></i> Geri Al</button>`
                : `<button type="button" class="ubm-action-btn grant" data-action="grant" data-code="${esc(b.code)}"><i class="fas fa-plus"></i> Rozet Ver</button>`;

            return `
                <div class="ubm-badge-card ${cardCls}" style="--badge-accent: ${esc(accent)};">
                    <div>
                        <div class="ubm-card-top">
                            <div class="ubm-badge-icon" style="color:${esc(accent)}; border-color:${esc(accent)}44;">
                                <i class="fas ${esc(b.icon || 'fa-trophy')}"></i>
                            </div>
                            <div class="ubm-card-info">
                                <h4 class="ubm-card-title">${esc(b.name)}</h4>
                                <p class="ubm-card-desc">${esc(b.description)}</p>
                            </div>
                        </div>
                        <div class="ubm-pills">
                            ${statusPill}
                            ${tierBadge}
                            <span class="ubm-pill">${esc(translateCategory(b.category))}</span>
                            <span class="ubm-pill">${esc(translateRarity(b.rarity))}</span>
                        </div>
                    </div>
                    <div class="ubm-card-footer">
                        <span class="ubm-progress-text">İlerleme: ${b.currentValue ?? 0} / ${b.targetValue ?? 1}</span>
                        ${actionBtn}
                    </div>
                </div>
            `;
        }).join('');

        gridEl.querySelectorAll('.ubm-action-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const action = btn.dataset.action;
                const badgeCode = btn.dataset.code;
                const endpoint = action === 'revoke' ? '/admin/badges/revoke' : '/admin/badges/grant';
                btn.disabled = true;
                try {
                    const res = await fetch(endpoint, {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ userId: uid, badgeCode, platform: activeBadgePlatform })
                    });
                    const updated = await res.json();
                    if (res.ok && updated.success) {
                        activeBadgePayload = updated;
                        renderModalHero(updated);
                        renderModalBadgesGrid();
                        showModalNotice(updated.message || 'Rozet güncellendi.');
                    } else {
                        showModalNotice(updated.message || 'İşlem başarısız.', true);
                        btn.disabled = false;
                    }
                } catch {
                    showModalNotice('Sunucu hatası oluştu.', true);
                    btn.disabled = false;
                }
            });
        });
    }
})();
