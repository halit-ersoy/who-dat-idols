import { initHeaderScroll } from './headerScroll.js?v=2';
import { initHeroCarousel } from './heroCarousel.js?v=6';
import { initHeroSnow } from './heroSnow.js?v=1';
import { initHeroHockeyLoader } from './heroHockeyLoader.js?v=1';
import { initContentCarousels } from './contentCarousel.js?v=2';
import { initNewSoapOperasSection } from './newSoapOperasSection.js?v=4';
import { initNewProgramsSection } from './newProgramsSection.js?v=4';
import { initNewMoviesSection } from './newMoviesSection.js?v=4';
import { initWeeklyBestSection } from './weeklyBestSection.js?v=20261229-1';
import { initLogin } from './login.js?v=2';
import { initRegister } from './register.js?v=2';
import { initForgotPass } from './forgot-pass.js?v=2';
import { initFeaturedContent } from "./featuredContent.js?v=5";
import { initLoadedEpisodesSection } from "./loadedEpisodesSection.js?v=5";
import { initHeaderInteractions, initSearchExpansion } from "./searchExpansion.js?v=2";
import { initCalendar } from "./calendar.js?v=2";
import { initNotifications } from "./notifications.js?v=2";
import { initFeedback } from "./feedback.js?v=2";
import { initMessagingManager } from "./messagingManager.js?v=20261216-4";
import { initAiSearch } from "./aiSearch.js?v=20261229-1";
import { initStreamLiveScheduleBadge } from "./streamLiveScheduleBadge.js?v=1";

let loadingScreenHidden = false;
function hideLoadingScreen() {
    if (loadingScreenHidden) return;
    loadingScreenHidden = true;
    const loadingScreen = document.getElementById('loading-screen');
    if (loadingScreen) {
        loadingScreen.classList.add('fade-out');
        // Optional: remove from DOM after transition
        setTimeout(() => {
            loadingScreen.remove();
        }, 800);
    }
}

window.addEventListener('load', hideLoadingScreen);

// Then add this to the DOMContentLoaded callback function
document.addEventListener('DOMContentLoaded', () => {
    initHeaderScroll();
    initSearchExpansion();
    initHeaderInteractions();
    const heroPromise = Promise.resolve(initHeroCarousel());
    initHeroSnow();
    initHeroHockeyLoader();
    const maxLoadingTimer = setTimeout(hideLoadingScreen, 1500);
    heroPromise.finally(() => {
        clearTimeout(maxLoadingTimer);
        requestAnimationFrame(hideLoadingScreen);
    });
    initContentCarousels();
    initFeaturedContent();
    initNewSoapOperasSection();
    initNewProgramsSection();
    initNewMoviesSection();
    initWeeklyBestSection();
    initLoadedEpisodesSection(); // Add this line
    initLogin();
    initRegister();
    initForgotPass();
    initCalendar();
    initNotifications();
    initFeedback();
    initMessagingManager();
    initAnnouncement();
    initAiSearch();
    initStreamLiveScheduleBadge();
});

function initAnnouncement() {
    const bar = document.getElementById('announcement-bar');
    const textSpan = document.getElementById('announcement-text');

    if (!bar || !textSpan) return;

    const cachedData = sessionStorage.getItem('announcementData');
    if (cachedData) {
        try {
            const data = JSON.parse(cachedData);
            if (data.active && data.text) {
                textSpan.textContent = data.text;
                bar.style.display = 'block';
                return;
            }
        } catch (e) {
            console.error('Cached announcement parse error:', e);
        }
    }

    fetch('/api/announcements/active')
        .then(res => {
            if (!res.ok) throw new Error('No active announcement');
            return res.json();
        })
        .then(data => {
            if (data && data.text) {
                textSpan.textContent = data.text;
                bar.style.display = 'block';
                sessionStorage.setItem('announcementData', JSON.stringify({ active: true, text: data.text }));
            } else {
                bar.style.display = 'none';
                sessionStorage.setItem('announcementData', JSON.stringify({ active: false }));
            }
        })
        .catch(err => {
            bar.style.display = 'none';
            sessionStorage.setItem('announcementData', JSON.stringify({ active: false }));
        });
}
