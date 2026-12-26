'use strict';
const modes = {
    OFF: {
        label: 'OFF',
        description: 'Без дополнительной коррекции.',
        offsets: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
        segments: 0
    },
    SOFT: {
        label: 'SOFT',
        description: 'Мягкая коррекция высоких частот.',
        offsets: [0, .5, .5, 0, 0, -.5, -2, -3.5, -2.5, -1.5],
        segments: 1
    },
    STRICT: {
        label: 'STRICT',
        description: 'Более глубокая коррекция области 2–8 кГц.',
        offsets: [-.5, 1, 1, .5, 0, -1.5, -4.5, -7.5, -6, -3.5],
        segments: 2
    },
    LIBRARY: {
        label: 'LIBRARY',
        description: 'Самая сильная коррекция. Результат зависит от наушников.',
        offsets: [-1.5, 1, 1.5, 1, 0, -3, -7, -11, -9.5, -6],
        segments: 3
    }
};
const presets = {
    'ANTI-LEAK': [1.5, 2, 1, 0, 0, -1, -3, -4.5, -3.5, -2],
    VOICE: [-4, -2.5, -1, 1.5, 3, 3.5, 1.5, -1, -2.5, -3],
    NIGHT: [1, 1.5, .5, 0, .5, 0, -2, -4, -5, -4],
    FLAT: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
};
const frequencies = [31, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000];
const tabs = [
    ['home', 'Главная', 'circle'],
    ['buds', 'Наушники', 'headphones'],
    ['dsp', 'Звук', 'sliders'],
    ['mask', 'Фон', 'wave'],
    ['tools', 'Тесты', 'tool']
];
const state = {
    tab: 'home',
    mode: 'STRICT',
    enabled: false,
    mask: 'OFF',
    volume: .2,
    preset: 'ANTI-LEAK',
    gains: presets['ANTI-LEAK'].slice()
};
let context, source, gain, analyser, filters = [],
    tones = [],
    timer, playing = false,
    audioRevision = 0;
const content = document.querySelector('#content');
const icons = {
    circle: '<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/>',
    headphones: '<path d="M4 13v-2a8 8 0 0 1 16 0v2M4 12h3v8H4zM17 12h3v8h-3z"/>',
    sliders: '<path d="M6 3v18M12 3v18M18 3v18M3 8h6M9 16h6M15 7h6"/>',
    wave: '<path d="M4 9v6M8 5v14M12 2v20M16 5v14M20 9v6"/>',
    tool: '<path d="m14 4 3 3 4-1a7 7 0 0 1-9 8l-7 7-3-3 7-7a7 7 0 0 1 5-9z"/>'
};
const svg = name => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true">${icons[name]}</svg>`;

function nav() {
    document.querySelector('nav').innerHTML = tabs.map(([id, label, icon]) => `<button class="nav-button" data-tab="${id}" ${state.tab===id?'aria-current="page"':''}>${svg(icon)}${label}</button>`).join('');
}

function intro(title, text) {
    return `<div class="intro"><h1>${title}</h1><p>${text}</p></div>`;
}

function device() {
    return '<div class="device"><div class="device-icon" aria-hidden="true">◉</div><div><strong>Браузерный аудиовыход</strong><small>Устройство выбирается в настройках системы</small></div></div>';
}

function curve() {
    const y = n => 80 - n * 3.4;
    const points = state.gains.map((g, i) => `${i*40},${y(state.enabled?Math.max(-15,Math.min(12,g+modes[state.mode].offsets[i])):0)}`).join(' ');
    return `<svg class="curve" viewBox="-4 0 368 160" role="img" aria-label="Целевая кривая коррекции, не измерение"><path d="M0 80H360" stroke="#444" stroke-dasharray="3 5"/><polyline points="${state.gains.map((g,i)=>`${i*40},${y(g)}`).join(' ')}" fill="none" stroke="#76766e" stroke-dasharray="4 6"/><polyline points="${points}" fill="none" stroke="#efefea" stroke-width="2"/>${points.split(' ').map((p,i)=>`<circle cx="${p.split(',')[0]}" cy="${p.split(',')[1]}" r="3" fill="${i>5&&i<9?'#f04443':'#efefea'}"/>`).join('')}</svg><div class="axis">${frequencies.map(f=>`<span>${f>=1000?f/1000+'k':f}</span>`).join('')}</div>`;
}

function ring() {
    return `<button class="ring" id="cycle" aria-label="Сменить режим коррекции"><svg viewBox="0 0 200 200"><circle class="track" cx="100" cy="100" r="82"/>${[0,1,2].map((n)=>`<circle class="arc" cx="100" cy="100" r="82" pathLength="100" style="transform:rotate(${n*120}deg);transform-origin:center;opacity:${state.enabled&&n<modes[state.mode].segments?1:.08}"/>`).join('')}</svg><span class="ring-copy"><small>${state.enabled?'Коррекция':'Звук остановлен'}</small><b>${state.enabled?state.mode:'OFF'}</b><small>Нажмите для переключения</small></span></button>`;
}

function modeButtons() {
    return `<div class="modes" aria-label="Режим коррекции">${Object.keys(modes).map(m=>`<button data-mode="${m}" aria-pressed="${state.enabled&&m===state.mode}">${m}</button>`).join('')}</div>`;
}

function maskButtons() {
    return `<div class="chip-row" aria-label="Фоновый шум">${['OFF','BROWN','PINK','CABIN','RAIN'].map(m=>`<button class="chip" data-mask="${m}" aria-pressed="${state.mask===m}">${m==='OFF'?'Выключен':m}</button>`).join('')}</div>`;
}

function volume() {
    return `<div class="slider-head"><label for="volume">Уровень фона</label><output id="volume-value">${Math.round(state.volume*100)}%</output></div><input id="volume" type="range" min="0" max="100" value="${state.volume*100}">`;
}

function render() {
    const active = document.activeElement;
    const key = active?.id ? '#' + CSS.escape(active.id) : ['tab', 'mode', 'mask', 'preset'].map(k => active?.dataset?.[k] ? `[data-${k}="${CSS.escape(active.dataset[k])}"]` : null).find(Boolean);
    nav();
    const pages = {
        home: () => intro('Тише вокруг.', 'Настройте звук для себя и тех, кто рядом.') + `<div class="layout"><section class="panel">${device()}${ring()}${modeButtons()}<p class="explanation">${modes[state.mode].description}</p></section><div class="stack"><section class="panel"><div class="card-heading"><h2>Своя атмосфера</h2><span class="round-icon" aria-hidden="true">≋</span></div><p>Мягкий фон для сосредоточенной работы. Начните с небольшого уровня.</p>${maskButtons()}${volume()}</section><section class="panel"><div class="card-heading"><h2>Ваш звук</h2><span class="round-icon" aria-hidden="true">≡</span></div>${curve()}<p class="curve-note">Кривая применяется только к фоновому шуму в этом прототипе.</p><button class="quiet" data-tab="dsp">Настроить эквалайзер</button></section></div></div>`,
        dsp: () => intro('Ваш звук', 'Коррекция для браузерного фона. В Android поддержка эффектов зависит от плеера.') + `<div class="layout"><section class="panel">${curve()}${modeButtons()}<div class="chip-row">${Object.keys(presets).map(p=>`<button class="chip" data-preset="${p}" aria-pressed="${state.preset===p}">${p}</button>`).join('')}</div><p class="note">Пунктир: ваш EQ. Линия: целевая коррекция. Это не измерение уровня звука и не гарантия отсутствия утечки.</p></section><section class="panel"><h2>Эквалайзер</h2>${frequencies.map((f,i)=>`<div class="eq-row"><label for="eq-${i}">${f>=1000?f/1000+'k':f}</label><input id="eq-${i}" data-eq="${i}" type="range" min="-12" max="12" step=".5" value="${state.gains[i]}"><output id="gain-${i}">${state.gains[i]}</output></div>`).join('')}</section></div>`,
        mask: () => intro('Своя атмосфера', 'Фоновый шум маскирует окружение, но не создаёт активного шумоподавления.') + `<div class="form-grid"><section class="panel"><h2>Выберите фон</h2>${maskButtons()}${volume()}<p class="android-note note">Воспроизведение запускается только по нажатию. Уровень при первом запуске невысокий.</p></section><section class="panel"><h2>Слышать рядом</h2><div class="feature-row"><label for="hear">Микрофон</label><button id="hear" class="switch" role="switch" aria-checked="false" disabled aria-describedby="mic-reason"></button></div><p id="mic-reason">Эта функция доступна в Android-приложении после подключения наушников и разрешения микрофона. Веб-прототип её не имитирует.</p><div class="android-note"><h3>Приглушать при звуке</h3><p>В Android микрофон отслеживает уровень окружающего звука. При превышении порога громкость временно снижается.</p></div></section></div>`,
        buds: () => intro('Ваши наушники', 'Настройки, которые действительно относятся к устройству.') + `<div class="wide stack"><section class="panel">${device()}<p>Браузер не определяет модель, кодек, батарею или режим ANC. В прототипе нет вымышленных показаний.</p></section><section class="panel info-list"><div><h2>В Android-приложении</h2><p>Подключение наушников определяется через аудиоустройства Android. EQ и порог лимитера сохраняются для конкретного устройства.</p></div><div><h3>Аппаратный ANC</h3><p>Переключается на самих наушниках или в приложении производителя. Непроверенные команды прошивке не отправляются.</p></div><div><h3>Приватность по умолчанию</h3><p>При отключении наушников звук и микрофон останавливаются. Микрофон и маскировка не запускаются после переподключения сами.</p></div></section></div>`,
        tools: () => intro('Проверка наушников', 'Короткие сигналы для проверки каналов. Сначала установите небольшую системную громкость.') + `<div class="form-grid"><section class="panel"><h2>Левый и правый</h2><p>Поочерёдные сигналы слева, справа и в центре. В браузере проверяется текущий системный аудиовыход.</p><button class="primary" id="channels">Проверить каналы</button></section><section class="panel"><h2>Без лишних обещаний</h2><p>Приложение не измеряет акустическую утечку, не гарантирует защиту слуха и не создаёт ANC на пассивных наушниках. Непроверенная «звуковая очистка» удалена.</p></section></div>`
    };
    content.innerHTML = pages[state.tab]();
    if (key) document.querySelector(key)?.focus({
        preventScroll: true
    });
    updateStatus();
}

function updateStatus() {
    document.body.dataset.playing = String(playing);
    document.querySelector('#runtime').textContent = playing ? `Воспроизводится ${state.mask==='OFF'?'тест каналов':state.mask.toLowerCase()}` : 'Звук остановлен';
}

function notify(text) {
    const t = document.querySelector('#toast');
    t.textContent = text;
    t.hidden = false;
    clearTimeout(timer);
    timer = setTimeout(() => t.hidden = true, 3200);
}
async function ensureAudio() {
    context ??= new(window.AudioContext || window.webkitAudioContext)();
    if (context.state !== 'running') await context.resume();
    if (context.state !== 'running') throw Error('Браузер не разрешил воспроизведение');
}

function updateFilters() {
    filters.forEach((f, i) => {
        const value = state.enabled ? Math.max(-15, Math.min(12, state.gains[i] + modes[state.mode].offsets[i])) : 0;
        f.gain.setTargetAtTime(value, context.currentTime, .03);
    });
}

function stopAudio() {
    audioRevision++;
    if (analyser) {
        analyser.disconnect();
        analyser = null;
    }
    if (source) {
        try {
            source.stop();
        } catch {}
        source.disconnect();
        source = null;
    }
    if (gain) {
        gain.disconnect();
        gain = null;
    }
    filters.forEach(f => f.disconnect());
    filters = [];
    tones.forEach(n => {
        try {
            n.stop();
        } catch {}
        n.disconnect();
    });
    tones = [];
    playing = false;
    updateStatus();
}
async function startMask(kind) {
    stopAudio();
    const revision = audioRevision;
    if (kind === 'OFF') return;
    try {
        await ensureAudio();
        if (revision !== audioRevision) return;
        const length = context.sampleRate * 5;
        const buffer = context.createBuffer(2, length, context.sampleRate);
        for (let c = 0; c < 2; c++) {
            let brown = 0,
                lp = 0,
                b0 = 0,
                b1 = 0,
                b2 = 0;
            const data = buffer.getChannelData(c);
            for (let i = 0; i < length; i++) {
                const w = Math.random() * 2 - 1;
                let x;
                if (kind === 'BROWN' || kind === 'CABIN') {
                    brown = (brown + .02 * w) / 1.02;
                    x = brown * 3.2;
                    if (kind === 'CABIN') x += Math.sin(i / context.sampleRate * 2 * Math.PI * 92) * .06;
                } else if (kind === 'PINK') {
                    b0 = .997 * b0 + w * .029;
                    b1 = .985 * b1 + w * .032;
                    b2 = .95 * b2 + w * .048;
                    x = (b0 + b1 + b2 + w * .12) * .5;
                } else {
                    lp = lp * .86 + w * .14;
                    x = lp * .65;
                }
                const fade = Math.min(1, i / 1000, (length - 1 - i) / 1000);
                data[i] = x * fade;
            }
        }
        source = context.createBufferSource();
        source.buffer = buffer;
        source.loop = true;
        gain = context.createGain();
        gain.gain.setValueAtTime(0, context.currentTime);
        gain.gain.linearRampToValueAtTime(state.volume * .2, context.currentTime + .12);
        let previous = source;
        filters = frequencies.map(frequency => {
            const f = context.createBiquadFilter();
            f.type = 'peaking';
            f.frequency.value = Math.min(frequency, context.sampleRate * .45);
            f.Q.value = 1;
            previous.connect(f);
            previous = f;
            return f;
        });
        previous.connect(gain);
        analyser = context.createAnalyser();
        gain.connect(analyser);
        analyser.connect(context.destination);
        updateFilters();
        source.start();
        playing = true;
        updateStatus();
    } catch (e) {
        stopAudio();
        state.mask = 'OFF';
        notify('Не удалось воспроизвести звук: ' + e.message);
        render();
    }
}
async function channelCheck() {
    stopAudio();
    const revision = audioRevision;
    state.mask = 'OFF';
    try {
        await ensureAudio();
        if (revision !== audioRevision) return;
        const now = context.currentTime;
        [
            [440, -1, 0],
            [523.25, 1, .8],
            [659.25, 0, 1.6]
        ].forEach(([f, pan, offset], index) => {
            const o = context.createOscillator(),
                g = context.createGain(),
                p = context.createStereoPanner();
            o.frequency.value = f;
            p.pan.value = pan;
            g.gain.setValueAtTime(0, now + offset);
            g.gain.linearRampToValueAtTime(.035, now + offset + .03);
            g.gain.linearRampToValueAtTime(0, now + offset + .6);
            o.connect(g);
            g.connect(p);
            p.connect(context.destination);
            tones.push(o);
            o.start(now + offset);
            o.stop(now + offset + .62);
            o.onended = () => {
                g.disconnect();
                p.disconnect();
                if (index === 2 && revision === audioRevision) {
                    tones = [];
                    playing = false;
                    updateStatus();
                }
            };
        });
        playing = true;
        render();
        notify('Слева, справа, затем в центре');
    } catch (e) {
        notify('Не удалось начать тест: ' + e.message);
    }
}
document.addEventListener('click', e => {
    const b = e.target.closest('button');
    if (!b) return;
    if (b.dataset.tab) {
        state.tab = b.dataset.tab;
        render();
        window.scrollTo(0, 0);
    }
    if (b.dataset.mode) {
        state.mode = b.dataset.mode;
        state.enabled = true;
        updateFilters();
        render();
    }
    if (b.dataset.mask) {
        state.mask = b.dataset.mask;
        state.enabled = true;
        render();
        startMask(state.mask);
    }
    if (b.dataset.preset) {
        state.preset = b.dataset.preset;
        state.gains = presets[state.preset].slice();
        updateFilters();
        render();
    }
    if (b.id === 'cycle') {
        const order = Object.keys(modes);
        state.mode = order[(order.indexOf(state.mode) + 1) % order.length];
        state.enabled = true;
        updateFilters();
        render();
    }
    if (b.id === 'stop') {
        state.enabled = false;
        state.mask = 'OFF';
        stopAudio();
        render();
        notify('Весь звук остановлен');
    }
    if (b.id === 'channels') channelCheck();
});
document.addEventListener('input', e => {
    if (e.target.id === 'volume') {
        state.volume = Number(e.target.value) / 100;
        document.querySelector('#volume-value').textContent = Math.round(state.volume * 100) + '%';
        if (gain) gain.gain.setTargetAtTime(state.volume * .2, context.currentTime, .04);
    }
    if (e.target.dataset.eq !== undefined) {
        const i = Number(e.target.dataset.eq);
        state.gains[i] = Number(e.target.value);
        state.preset = 'CUSTOM';
        document.querySelector('#gain-' + i).textContent = state.gains[i];
        updateFilters();
        const svg = document.querySelector('.curve');
        if (svg) {
            const holder = document.createElement('div');
            holder.innerHTML = curve();
            svg.replaceWith(holder.firstElementChild);
        }
        document.querySelectorAll('[data-preset]').forEach(b => b.setAttribute('aria-pressed', 'false'));
    }
});
window.addEventListener('pagehide', stopAudio);
window.addEventListener('keydown', e => {
    if (e.key === 'Escape') {
        state.mask = 'OFF';
        state.enabled = false;
        stopAudio();
        render();
    }
});
window.silentGlyph = {
    state,
    signal() {
        if (!analyser) return 0;
        const data = new Float32Array(analyser.fftSize);
        analyser.getFloatTimeDomainData(data);
        return Math.sqrt(data.reduce((sum, n) => sum + n * n, 0) / data.length);
    },
    get audio() {
        return {
            playing,
            sourceActive: !!source,
            tones: tones.length,
            filters: filters.length,
            gains: filters.map(f => f.gain.value)
        };
    }
};
render();
