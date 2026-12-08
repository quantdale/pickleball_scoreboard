// Browser logic only: load the exact embedded script against a fake DOM and
// fake responses. There is no socket, serial, firmware package or real credential.
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {join} = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

const source = readFileSync(join(__dirname, '../firmware/include/ota_web.h'), 'utf8');
const html = source.match(/R"html\(([\s\S]*?)\)html"/)[1];
const script = source.match(/R"js\(([\s\S]*?)\)js"/)[1];

function setup({phase = 'session', confirm = true, fail = '', responseLost = ''} = {}) {
    const calls = [];
    let focused = null;
    const elements = Object.fromEntries([...html.matchAll(/id="([^"]+)"/g)].map(([, id]) => [id, {
        hidden: id === 'maintenance', disabled: id === 'install', files: [],
        focus() { focused = id; },
        addEventListener(type, callback) { this[type] = callback; },
    }]));
    const context = vm.createContext({
        document: {getElementById: (id) => elements[id]},
        window: {confirm: (copy) => { calls.push(['confirm', copy]); return confirm; }},
        async fetch(path, {method}) {
            calls.push([method, path]);
            if (path === responseLost) throw new Error('Connection interrupted');
            const bodies = {
                '/api/info': {build: 'test'}, '/api/session': {token: 'fixture', nonce: 'fixture'},
                '/api/status': {phase, nonce: 'fixture'},
                '/api/close': {closed: true}, '/api/install': {installing: true},
            };
            assert.ok(Object.hasOwn(bodies, path));
            return {ok: path !== fail, json: async () => path === fail ? {error: 'Session unavailable'} : bodies[path]};
        },
    });
    vm.runInContext(script, context);
    async function login() {
        elements.admin.value = 'test only';
        await elements.login.submit({preventDefault() {}});
    }
    return {elements, login, calls, focus: () => focused, refresh: () => vm.runInContext('status()', context)};
}

test('login keyboard destination and progress have accessible names', async () => {
    assert.match(html, /<label for="firmware">/);
    assert.match(html, /<progress[^>]*aria-label="Upload progress"/);
    assert.match(html, /0–0, Left serving, server 1, Doubles, with empty Undo history/);
    assert.doesNotMatch(html + script, /0–0–2/);
    const app = setup();
    await app.login();
    assert.equal(app.elements.login.hidden, true);
    assert.equal(app.elements.maintenance.hidden, false);
    assert.equal(app.elements.admin.value, '');
    assert.equal(app.focus(), 'firmware');
});

test('failed authentication keeps the retry and returns focus to the key', async () => {
    const app = setup({fail: '/api/session'});
    await app.login();
    assert.equal(app.focus(), 'admin');
    assert.equal(app.elements['sign-in'].disabled, false);
    assert.equal(app.elements.maintenance.hidden, true);
    assert.match(app.elements.message.textContent, /Session unavailable/);
});

test('install requires confirmation and does not claim a verified boot', async () => {
    for (const confirm of [false, true]) {
        const app = setup({phase: 'staged', confirm});
        await app.login();
        await app.refresh();
        await app.elements.install.onclick();
        assert.equal(app.calls.filter(([method, path]) => method === 'POST' && path === '/api/install').length,
            confirm ? 1 : 0);
        assert.match(app.calls.find(([type]) => type === 'confirm')[1], /Left serving, server 1, Doubles/);
        if (confirm) {
            assert.match(app.elements.message.textContent, /Boot not yet verified/);
            assert.equal(app.focus(), 'message');
        }
    }
});

test('close acknowledgement retains separate network and BLE checks', async () => {
    const app = setup();
    await app.login();
    await Promise.all([app.elements.close.onclick(), app.elements.close.onclick()]);
    assert.equal(app.calls.filter(([, path]) => path === '/api/close').length, 1);
    assert.match(app.elements.message.textContent, /request accepted.*network to disappear.*controller reconnects/);
    assert.equal(app.focus(), 'message');
});

test('a lost install or close reply is never presented as proof or replayed', async () => {
    for (const action of ['install', 'close']) {
        const path = `/api/${action}`;
        const app = setup({phase: 'staged', responseLost: path});
        await app.login();
        await app.refresh();
        await app.elements[action].onclick();
        await app.elements[action].onclick();
        assert.equal(app.calls.filter(([, observed]) => observed === path).length, 1);
        assert.match(app.elements.message.textContent, /not verified/);
        assert.equal(app.elements[action].disabled, true);
    }
});
