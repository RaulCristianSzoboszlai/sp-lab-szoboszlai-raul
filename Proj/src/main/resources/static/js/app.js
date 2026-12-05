// ShotBoard web interface: hash routing, the three screens (movies, movie tree, summary),
// add / edit dialogs and live updates through server-sent events.
// User text is always inserted with DOM APIs / textContent (see el()), never through innerHTML.

import {api} from './api.js';

const CAMERA_ANGLES = [
    ['WIDE', 'Wide'],
    ['MEDIUM', 'Medium'],
    ['CLOSE_UP', 'Close-up'],
    ['EXTREME_CLOSE_UP', 'Extreme close-up'],
    ['OVER_THE_SHOULDER', 'Over-the-shoulder'],
    ['POINT_OF_VIEW', 'Point of view'],
    ['LOW_ANGLE', 'Low angle'],
    ['HIGH_ANGLE', 'High angle'],
    ['AERIAL', 'Aerial'],
];
const TIMES_OF_DAY = [['DAY', 'Day'], ['NIGHT', 'Night']];
const GROUPING_TITLES = {
    location: 'Shots by location',
    cameraAngle: 'Shots by camera angle',
    timeOfDay: 'Shots by time of day',
};
const MAX_FRAME_BYTES = 5 * 1024 * 1024;
const MAX_DURATION_SECONDS = 24 * 60 * 60;

const app = document.getElementById('app');
const formDialog = document.getElementById('form-dialog');
const confirmDialog = document.getElementById('confirm-dialog');

// UI state that survives re-rendering
const state = {
    view: {kind: 'movies'},
    data: null,                // last data rendered by the current view
    selectedShotId: null,      // shot shown in the detail panel
    closedScenes: new Set(),   // scenes the user collapsed in the tree
    frameVersions: new Map(),  // shot id -> version, forces the browser to reload a replaced frame
};
let renderToken = 0;

/* ------------------------------------------------------------------ DOM helpers */

/**
 * Creates an element. props: class, on* listeners, boolean attributes (true / false), other attributes.
 * Children: nodes, strings (inserted as text, never parsed as HTML), arrays; null / false are skipped.
 */
function el(tag, props = {}, ...children) {
    const node = document.createElement(tag);
    for (const [key, value] of Object.entries(props)) {
        if (value === null || value === undefined || value === false) {
            continue;
        }
        if (key === 'class') {
            node.className = value;
        } else if (key.startsWith('on') && typeof value === 'function') {
            node.addEventListener(key.slice(2).toLowerCase(), value);
        } else {
            node.setAttribute(key, value === true ? '' : String(value));
        }
    }
    appendChildren(node, children);
    return node;
}

function appendChildren(node, children) {
    for (const child of children) {
        if (child === null || child === undefined || child === false) {
            continue;
        }
        if (Array.isArray(child)) {
            appendChildren(node, child);
        } else {
            node.append(child instanceof Node ? child : document.createTextNode(String(child)));
        }
    }
}

function fragment(...children) {
    const result = document.createDocumentFragment();
    appendChildren(result, children);
    return result;
}

function button(label, onClick, className = 'btn') {
    return el('button', {type: 'button', class: className, onclick: onClick}, label);
}

/* ------------------------------------------------------------------ formatting */

function plural(count, word) {
    return `${count} ${word}${count === 1 ? '' : 's'}`;
}

/** 8 -> "8s", 75 -> "1m 15s", 3725 -> "1h 02m 05s" */
function formatSeconds(total) {
    const hours = Math.floor(total / 3600);
    const minutes = Math.floor((total % 3600) / 60);
    const seconds = total % 60;
    if (hours > 0) {
        return `${hours}h ${String(minutes).padStart(2, '0')}m ${String(seconds).padStart(2, '0')}s`;
    }
    return minutes > 0 ? `${minutes}m ${String(seconds).padStart(2, '0')}s` : `${seconds}s`;
}

function sumDurations(shots) {
    return shots.reduce((sum, shot) => sum + (shot.details.durationSeconds || 0), 0);
}

/* ------------------------------------------------------------------ feedback */

function toast(message, kind = 'error') {
    const item = el('div', {class: `toast toast-${kind}`, role: kind === 'error' ? 'alert' : 'status'}, message);
    document.getElementById('toasts').append(item);
    setTimeout(() => item.classList.add('toast-hide'), 4500);
    setTimeout(() => item.remove(), 5000);
}

/** Runs an action, showing its error (if any) as a toast; returns true on success. */
async function run(action, successMessage) {
    try {
        await action();
        if (successMessage) {
            toast(successMessage, 'success');
        }
        return true;
    } catch (error) {
        toast(error.message || 'Something went wrong');
        return false;
    }
}

/* ------------------------------------------------------------------ dialogs */

function createInput(field, id) {
    const common = {id, name: field.name, required: field.required};
    switch (field.type) {
        case 'textarea':
            return el('textarea', {...common, rows: field.rows || 3, maxlength: field.maxLength}, field.value ?? '');
        case 'select':
            return el('select', common,
                el('option', {value: ''}, field.emptyLabel || '—'),
                field.options.map(([value, label]) =>
                    el('option', {value, selected: value === field.value}, label)));
        case 'file':
            return el('input', {...common, type: 'file', accept: field.accept});
        default:
            return el('input', {
                ...common,
                type: field.type || 'text',
                value: field.value ?? '',
                min: field.min,
                max: field.max,
                step: field.type === 'number' ? 1 : null,
                maxlength: field.maxLength,
                placeholder: field.placeholder,
                list: field.suggestions ? `${id}-list` : null,
            });
    }
}

function readValue(field, input) {
    if (field.type === 'file') {
        return input.files.length ? input.files[0] : null;
    }
    const value = input.value.trim();
    if (value === '') {
        return null;
    }
    return field.type === 'number' ? Number(value) : value;
}

/**
 * Opens the form dialog. onSubmit(values) may throw: the message is shown inside the dialog,
 * which stays open so the user can correct the data.
 */
function openForm({title, fields, submitLabel = 'Save', onSubmit}) {
    const inputs = new Map();
    const errorBox = el('p', {class: 'form-error', role: 'alert', hidden: true});
    const rows = fields.map(field => {
        const id = `field-${field.name}`;
        const input = createInput(field, id);
        inputs.set(field, input);
        return el('div', {class: `field${field.wide ? ' field-wide' : ''}`},
            el('label', {for: id}, field.label, field.required && el('span', {class: 'required', 'aria-hidden': 'true'}, ' *')),
            input,
            field.suggestions && el('datalist', {id: `${id}-list`},
                field.suggestions.map(suggestion => el('option', {value: suggestion}))),
            field.hint && el('small', {class: 'hint'}, field.hint));
    });
    const submit = el('button', {type: 'submit', class: 'btn btn-primary'}, submitLabel);
    const form = el('form', {class: 'dialog-form'},
        el('h2', {id: 'form-dialog-title'}, title),
        errorBox,
        el('div', {class: 'fields'}, rows),
        el('div', {class: 'dialog-actions'}, button('Cancel', () => formDialog.close()), submit));

    form.addEventListener('submit', async event => {
        event.preventDefault();
        errorBox.hidden = true;
        submit.disabled = true;
        try {
            const values = {};
            for (const [field, input] of inputs) {
                values[field.name] = readValue(field, input);
            }
            await onSubmit(values);
            formDialog.close();
        } catch (error) {
            errorBox.textContent = error.message || 'Something went wrong';
            errorBox.hidden = false;
        } finally {
            submit.disabled = false;
        }
    });

    formDialog.replaceChildren(form);
    formDialog.showModal();
    form.querySelector('input, textarea, select')?.focus();
}

/** Asks for confirmation; resolves to true only when the user confirms. */
function confirmAction(title, message, confirmLabel = 'Delete') {
    return new Promise(resolve => {
        let answered = false;
        const answer = result => {
            if (!answered) {
                answered = true;
                resolve(result);
            }
            confirmDialog.close();
        };
        confirmDialog.onclose = () => answer(false); // Esc or programmatic close
        const confirm = button(confirmLabel, () => answer(true), 'btn btn-danger-solid');
        confirmDialog.replaceChildren(el('div', {class: 'dialog-form'},
            el('h2', {id: 'confirm-dialog-title'}, title),
            el('p', {class: 'confirm-message'}, message),
            el('div', {class: 'dialog-actions'}, button('Cancel', () => answer(false)), confirm)));
        confirmDialog.showModal();
        confirm.focus();
    });
}

/* ------------------------------------------------------------------ storyboard frames */

function frameProblem(file) {
    const name = file.name.toLowerCase();
    const typeOk = file.type === 'image/png' || file.type === 'image/jpeg';
    const extensionOk = /\.(png|jpe?g)$/.test(name);
    if (!typeOk || !extensionOk) {
        return 'The storyboard frame must be a PNG or JPG image';
    }
    if (file.size > MAX_FRAME_BYTES) {
        return 'The storyboard frame must be at most 5 MB';
    }
    return null;
}

function frameSrc(shot) {
    const version = state.frameVersions.get(shot.id);
    return version ? `${shot.details.frameUrl}?v=${version}` : shot.details.frameUrl;
}

async function uploadFrame(shotId, file) {
    const problem = frameProblem(file);
    if (problem) {
        throw new Error(problem);
    }
    await api.uploadFrame(shotId, file);
    state.frameVersions.set(shotId, Date.now());
}

/* ------------------------------------------------------------------ movie actions */

function movieBody(values) {
    return {title: values.title, genre: values.genre, director: values.director, description: values.description};
}

function openMovieForm(movie) {
    openForm({
        title: movie ? 'Edit movie' : 'New movie',
        submitLabel: movie ? 'Save changes' : 'Create movie',
        fields: [
            {name: 'title', label: 'Title', required: true, value: movie?.title, maxLength: 255, wide: true},
            {name: 'genre', label: 'Genre', value: movie?.genre, maxLength: 255, placeholder: 'Drama, Thriller, ...'},
            {name: 'director', label: 'Director', value: movie?.director, maxLength: 255},
            {name: 'description', label: 'Description', type: 'textarea', value: movie?.description, maxLength: 2000, wide: true},
        ],
        onSubmit: async values => {
            if (movie) {
                await api.updateMovie(movie.id, movieBody(values));
                toast('Movie saved', 'success');
                await refresh();
            } else {
                const created = await api.createMovie(movieBody(values));
                toast('Movie created', 'success');
                location.hash = `#/movies/${created.id}`;
            }
        },
    });
}

async function deleteMovie(movie) {
    const ok = await confirmAction(`Delete “${movie.title}”?`,
        'All its scenes, shots and storyboard frames will be deleted as well.');
    if (ok && await run(() => api.deleteMovie(movie.id), 'Movie deleted')) {
        if (state.view.kind === 'movies') {
            await refresh();
        } else {
            location.hash = '#/movies';
        }
    }
}

/* ------------------------------------------------------------------ scene actions */

function openSceneForm(movieId, scene) {
    const d = scene?.details;
    openForm({
        title: scene ? `Edit scene ${d.number}` : 'New scene',
        submitLabel: scene ? 'Save changes' : 'Add scene',
        fields: [
            {name: 'title', label: 'Title', required: true, value: d?.title, maxLength: 255, wide: true,
                placeholder: 'Train station'},
            {name: 'number', label: 'Scene number', type: 'number', value: d?.number, min: 1,
                placeholder: 'next free number', hint: scene ? null : 'Leave empty to add it at the end'},
            {name: 'timeOfDay', label: 'Time of day', type: 'select', options: TIMES_OF_DAY, value: d?.timeOfDay},
            {name: 'description', label: 'Description', type: 'textarea', value: d?.description, maxLength: 2000, wide: true},
        ],
        onSubmit: async values => {
            const body = {number: values.number, title: values.title, timeOfDay: values.timeOfDay,
                description: values.description};
            if (scene) {
                await api.updateScene(scene.id, body);
                toast('Scene saved', 'success');
            } else {
                await api.createScene(movieId, body);
                toast('Scene added', 'success');
            }
            await refresh();
        },
    });
}

async function deleteScene(scene) {
    const ok = await confirmAction(`Delete ${scene.label}?`,
        `Its ${plural(scene.children.length, 'shot')} and their storyboard frames will be deleted as well.`);
    if (ok && await run(() => api.deleteScene(scene.id), 'Scene deleted')) {
        await refresh();
    }
}

/* ------------------------------------------------------------------ shot actions */

function openShotForm(scene, shot, locations) {
    const d = shot?.details;
    const fields = [
        {name: 'description', label: 'Description', required: true, value: d?.description, maxLength: 2000, wide: true,
            placeholder: 'Wide shot of empty platform'},
        {name: 'cameraAngle', label: 'Camera angle', type: 'select', options: CAMERA_ANGLES, value: d?.cameraAngle},
        {name: 'durationSeconds', label: 'Duration (seconds)', type: 'number', required: true, min: 1,
            max: MAX_DURATION_SECONDS, value: d?.durationSeconds},
        {name: 'location', label: 'Location', value: d?.location, maxLength: 255, suggestions: locations,
            placeholder: 'Gara de Nord'},
        {name: 'number', label: 'Shot number', type: 'number', min: 1, value: d?.number,
            placeholder: 'next free number'},
        {name: 'dialogue', label: 'Dialogue', type: 'textarea', value: d?.dialogue, maxLength: 4000, wide: true},
    ];
    if (!shot) {
        fields.push({name: 'frame', label: 'Storyboard frame (optional)', type: 'file', accept: 'image/png,image/jpeg',
            hint: 'PNG or JPG, at most 5 MB', wide: true});
    }
    openForm({
        title: shot ? `Edit shot ${d.code}` : `New shot in scene ${scene.details.number}`,
        submitLabel: shot ? 'Save changes' : 'Add shot',
        fields,
        onSubmit: async values => {
            const body = {number: values.number, description: values.description, cameraAngle: values.cameraAngle,
                durationSeconds: values.durationSeconds, location: values.location, dialogue: values.dialogue};
            if (shot) {
                await api.updateShot(shot.id, body);
                toast('Shot saved', 'success');
            } else {
                if (values.frame) {
                    const problem = frameProblem(values.frame);
                    if (problem) {
                        throw new Error(problem); // checked before creating the shot
                    }
                }
                const created = await api.createShot(scene.id, body);
                state.selectedShotId = created.id;
                if (values.frame) {
                    await run(() => uploadFrame(created.id, values.frame));
                }
                toast(`Shot ${created.code} added`, 'success');
            }
            await refresh();
        },
    });
}

async function deleteShot(shot) {
    const ok = await confirmAction(`Delete shot ${shot.details.code}?`,
        `“${shot.details.description}”${shot.details.hasFrame ? ' and its storyboard frame' : ''} will be deleted.`);
    if (ok && await run(() => api.deleteShot(shot.id), 'Shot deleted')) {
        if (state.selectedShotId === shot.id) {
            state.selectedShotId = null;
        }
        await refresh();
    }
}

async function replaceFrame(shot, file) {
    if (await run(() => uploadFrame(shot.id, file), 'Storyboard frame uploaded')) {
        await refresh();
    }
}

async function removeFrame(shot) {
    const ok = await confirmAction(`Remove the frame of shot ${shot.details.code}?`,
        'The image file is deleted; the shot is kept.', 'Remove');
    if (ok && await run(() => api.deleteFrame(shot.id), 'Storyboard frame removed')) {
        state.frameVersions.set(shot.id, Date.now());
        await refresh();
    }
}

/* ------------------------------------------------------------------ shared view parts */

function pageHeader({crumbs = [], title, subtitle, actions = []}) {
    return el('header', {class: 'page-header'},
        el('div', {class: 'page-heading'},
            crumbs.length > 0 && el('nav', {class: 'breadcrumbs', 'aria-label': 'Breadcrumb'},
                crumbs.map(([label, href]) => [el('a', {href}, label), el('span', {'aria-hidden': 'true'}, ' / ')])),
            el('h1', {}, title),
            subtitle && el('p', {class: 'subtitle'}, subtitle)),
        actions.length > 0 && el('div', {class: 'page-actions'}, actions));
}

function emptyState(title, text, action) {
    return el('div', {class: 'empty-state'}, el('div', {class: 'empty-icon', 'aria-hidden': 'true'}),
        el('h2', {}, title), el('p', {}, text), action);
}

function chip(text, className = '') {
    return el('span', {class: `chip ${className}`.trim()}, text);
}

/* ------------------------------------------------------------------ screen: movies */

function moviesView(movies) {
    document.title = 'Movies · ShotBoard';
    const newMovie = button('+ New movie', () => openMovieForm(null), 'btn btn-primary');
    const header = pageHeader({
        title: 'Movies',
        subtitle: 'Plan every shot before the camera rolls.',
        actions: movies.length ? [newMovie] : [],
    });
    if (!movies.length) {
        return fragment(header, emptyState('No movies yet',
            'Create your first movie, then add its scenes and shots.', newMovie));
    }
    return fragment(header, el('div', {class: 'card-grid'}, movies.map(movieCard)));
}

function movieCard(movie) {
    const meta = [movie.genre, movie.director && `Directed by ${movie.director}`].filter(Boolean).join(' · ');
    return el('article', {class: 'card movie-card'},
        el('div', {class: 'card-strip', 'aria-hidden': 'true'}),
        el('h2', {class: 'card-title'}, el('a', {href: `#/movies/${movie.id}`}, movie.title)),
        meta && el('p', {class: 'muted'}, meta),
        movie.description && el('p', {class: 'card-description'}, movie.description),
        el('div', {class: 'card-footer'},
            chip(plural(movie.sceneCount, 'scene')),
            el('div', {class: 'card-actions'},
                el('a', {class: 'btn btn-small', href: `#/movies/${movie.id}/summary`}, 'Summary'),
                button('Edit', () => openMovieForm(movie), 'btn btn-small'),
                button('Delete', () => deleteMovie(movie), 'btn btn-small btn-danger'))));
}

/* ------------------------------------------------------------------ screen: movie tree */

function movieView(tree) {
    const movie = {id: tree.id, ...tree.details};
    document.title = `${movie.title} · ShotBoard`;
    const scenes = tree.children;
    const shots = scenes.flatMap(scene => scene.children);
    if (!shots.some(shot => shot.id === state.selectedShotId)) {
        state.selectedShotId = null;
    }
    const locations = [...new Set(shots.map(shot => shot.details.location).filter(Boolean))].sort();
    const meta = [movie.genre, movie.director && `Directed by ${movie.director}`].filter(Boolean).join(' · ');

    const header = pageHeader({
        crumbs: [['Movies', '#/movies']],
        title: movie.title,
        subtitle: meta,
        actions: [
            el('a', {class: 'btn', href: `#/movies/${movie.id}/summary`}, 'Summary'),
            button('Edit', () => openMovieForm(movie)),
            button('Delete', () => deleteMovie(movie), 'btn btn-danger'),
        ],
    });
    const stats = el('div', {class: 'inline-stats'},
        chip(plural(scenes.length, 'scene')), chip(plural(shots.length, 'shot')),
        chip(`Runtime ${formatSeconds(sumDurations(shots))}`));

    const addScene = button('+ Add scene', () => openSceneForm(movie.id, null), 'btn btn-primary');
    const treeSection = el('section', {class: 'tree', 'aria-label': 'Storyboard'},
        el('div', {class: 'tree-header'}, el('h2', {}, 'Storyboard'), scenes.length > 0 && addScene),
        scenes.length
            ? scenes.map(scene => sceneNode(movie, scene, locations))
            : emptyState('No scenes yet', 'A scene is a continuous moment of the story in one place and time.', addScene));

    const selected = shots.find(shot => shot.id === state.selectedShotId);
    const selectedScene = selected && scenes.find(scene => scene.children.includes(selected));
    return fragment(header,
        movie.description && el('p', {class: 'movie-description'}, movie.description),
        stats,
        el('div', {class: 'movie-layout'}, treeSection, shotPanel(selected, selectedScene, locations)));
}

function sceneNode(movie, scene, locations) {
    const d = scene.details;
    const node = el('details', {class: 'scene', open: !state.closedScenes.has(scene.id)},
        el('summary', {},
            el('span', {class: 'scene-label'}, scene.label),
            el('span', {class: 'scene-meta'},
                `${plural(scene.children.length, 'shot')} · ${formatSeconds(sumDurations(scene.children))}`)),
        el('div', {class: 'scene-body'},
            d.description && el('p', {class: 'scene-description'}, d.description),
            el('div', {class: 'scene-toolbar'},
                button('+ Add shot', () => openShotForm(scene, null, locations), 'btn btn-small btn-primary'),
                button('Edit scene', () => openSceneForm(movie.id, scene), 'btn btn-small'),
                button('Delete scene', () => deleteScene(scene), 'btn btn-small btn-danger')),
            scene.children.length
                ? el('ol', {class: 'shot-list'}, scene.children.map(shotRow))
                : el('p', {class: 'muted small'}, 'No shots yet.')));
    node.addEventListener('toggle', () => {
        if (node.open) {
            state.closedScenes.delete(scene.id);
        } else {
            state.closedScenes.add(scene.id);
        }
    });
    return node;
}

function shotRow(shot) {
    const d = shot.details;
    const selected = shot.id === state.selectedShotId;
    return el('li', {},
        el('button', {
                type: 'button',
                class: `shot-row${selected ? ' selected' : ''}`,
                'aria-pressed': String(selected),
                onclick: () => selectShot(shot.id),
            },
            el('span', {class: 'shot-code'}, d.code),
            el('span', {class: 'shot-text'}, d.description),
            el('span', {class: 'shot-tags'},
                d.cameraAngleLabel && chip(d.cameraAngleLabel),
                chip(formatSeconds(d.durationSeconds), 'chip-time'),
                d.location && chip(d.location, 'chip-location'),
                d.hasFrame && chip('Frame', 'chip-frame'))));
}

function selectShot(shotId) {
    state.selectedShotId = state.selectedShotId === shotId ? null : shotId;
    render(); // from the data already loaded
    if (state.selectedShotId && window.matchMedia('(max-width: 900px)').matches) {
        document.querySelector('.shot-panel')?.scrollIntoView({behavior: 'smooth', block: 'start'});
    }
}

function shotPanel(shot, scene, locations) {
    if (!shot) {
        return el('aside', {class: 'shot-panel shot-panel-empty', 'aria-label': 'Shot details'},
            el('div', {class: 'frame frame-placeholder', 'aria-hidden': 'true'}),
            el('p', {class: 'muted'}, 'Select a shot to see its details and storyboard frame.'));
    }
    const d = shot.details;
    const fileInput = el('input', {type: 'file', accept: 'image/png,image/jpeg', class: 'visually-hidden',
        id: 'frame-input', 'aria-label': 'Choose a storyboard frame image'});
    fileInput.addEventListener('change', () => {
        if (fileInput.files.length) {
            replaceFrame(shot, fileInput.files[0]);
        }
    });

    const facts = [
        ['Scene', scene.label],
        ['Camera angle', d.cameraAngleLabel || '—'],
        ['Duration', `${formatSeconds(d.durationSeconds)} (${d.durationSeconds} s)`],
        ['Location', d.location || '—'],
    ];
    return el('aside', {class: 'shot-panel', 'aria-label': `Shot ${d.code} details`},
        el('div', {class: 'panel-heading'},
            el('span', {class: 'shot-code shot-code-large'}, d.code),
            el('h2', {}, d.description)),
        d.hasFrame
            ? el('img', {class: 'frame', src: frameSrc(shot), alt: `Storyboard frame of shot ${d.code}`})
            : el('div', {class: 'frame frame-placeholder'}, el('span', {}, 'No storyboard frame yet')),
        el('div', {class: 'frame-actions'},
            el('label', {class: 'btn btn-small', for: 'frame-input'}, d.hasFrame ? 'Replace frame' : 'Upload frame'),
            fileInput,
            d.hasFrame && button('Remove frame', () => removeFrame(shot), 'btn btn-small btn-danger'),
            el('small', {class: 'hint'}, 'PNG or JPG, max 5 MB')),
        el('dl', {class: 'facts'}, facts.map(([term, value]) => [el('dt', {}, term), el('dd', {}, value)])),
        d.dialogue
            ? el('figure', {class: 'dialogue'}, el('figcaption', {}, 'Dialogue'), el('blockquote', {}, d.dialogue))
            : el('p', {class: 'muted small'}, 'No dialogue.'),
        el('div', {class: 'panel-actions'},
            button('Edit shot', () => openShotForm(scene, shot, locations), 'btn btn-small'),
            button('Delete shot', () => deleteShot(shot), 'btn btn-small btn-danger')));
}

/* ------------------------------------------------------------------ screen: summary */

function summaryView(summary) {
    document.title = `Summary · ${summary.title} · ShotBoard`;
    const header = pageHeader({
        crumbs: [['Movies', '#/movies'], [summary.title, `#/movies/${summary.movieId}`]],
        title: 'Production summary',
        subtitle: summary.title,
        actions: [el('a', {class: 'btn', href: `#/movies/${summary.movieId}`}, 'Open storyboard')],
    });
    const longest = summary.longestScene;
    const tiles = el('div', {class: 'tiles'},
        tile('Total runtime', summary.totalRuntimeFormatted, `${summary.totalRuntimeSeconds} seconds`),
        tile('Scenes', summary.sceneCount),
        tile('Shots', summary.shotCount),
        tile('Average shot', `${summary.averageShotDurationSeconds} s`),
        tile('Longest scene', longest ? `Scene ${longest.number}` : '—',
            longest ? `${longest.title} · ${formatSeconds(longest.durationSeconds)}` : 'no scenes yet'));

    if (summary.shotCount === 0) {
        return fragment(header, tiles, emptyState('Nothing to summarize yet',
            'Add scenes and shots to the movie to see its runtime and groupings.',
            el('a', {class: 'btn btn-primary', href: `#/movies/${summary.movieId}`}, 'Open storyboard')));
    }

    const maxSceneDuration = Math.max(...summary.scenes.map(scene => scene.durationSeconds), 1);
    const scenesTable = panel('Shots per scene', table(
        ['#', 'Scene', 'Shots', 'Duration', ''],
        summary.scenes.map(scene => [
            scene.number,
            scene.title,
            scene.shotCount,
            formatSeconds(scene.durationSeconds),
            bar(scene.durationSeconds, maxSceneDuration, longest && scene.number === longest.number),
        ]),
        ['num', '', 'num', 'num', 'bar-cell']));

    const groupings = Object.entries(summary.groupings).map(([name, groups]) => {
        const maxCount = Math.max(...groups.map(group => group.shotCount), 1);
        return panel(GROUPING_TITLES[name] || `Shots by ${name}`, table(
            ['Group', 'Shots', 'Duration', ''],
            groups.map(group => [
                // the shot codes are listed under the group name, so the table fits in a narrow column
                fragment(el('span', {class: 'group-key'}, group.key),
                    el('span', {class: 'codes', 'aria-label': 'Shots'},
                        group.shots.map(code => el('span', {class: 'shot-code'}, code)))),
                group.shotCount,
                formatSeconds(group.totalDurationSeconds),
                bar(group.shotCount, maxCount, false),
            ]),
            ['', 'num', 'num', 'bar-cell']));
    });

    return fragment(header, tiles, scenesTable, el('div', {class: 'grouping-grid'}, groupings));
}

function tile(label, value, note) {
    return el('div', {class: 'tile'},
        el('span', {class: 'tile-label'}, label),
        el('span', {class: 'tile-value'}, String(value)),
        note && el('span', {class: 'tile-note'}, note));
}

function panel(title, content) {
    return el('section', {class: 'panel'}, el('h2', {}, title), content);
}

function table(headers, rows, columnClasses) {
    return el('div', {class: 'table-wrap'}, el('table', {},
        el('thead', {}, el('tr', {}, headers.map((header, i) =>
            el('th', {scope: 'col', class: columnClasses[i] || null}, header)))),
        el('tbody', {}, rows.map(cells => el('tr', {}, cells.map((cell, i) =>
            el('td', {class: columnClasses[i] || null}, cell)))))));
}

function bar(value, max, highlight) {
    const percent = Math.max(2, Math.round((value / max) * 100));
    const fill = el('span', {class: `bar-fill${highlight ? ' bar-highlight' : ''}`});
    fill.style.width = `${percent}%`;
    return el('span', {class: 'bar', role: 'presentation'}, fill);
}

/* ------------------------------------------------------------------ routing */

function parseRoute() {
    const hash = location.hash.replace(/^#/, '');
    if (hash === '' || hash === '/' || hash === '/movies') {
        return {kind: 'movies'};
    }
    let match = hash.match(/^\/movies\/(\d+)$/);
    if (match) {
        return {kind: 'movie', id: Number(match[1])};
    }
    match = hash.match(/^\/movies\/(\d+)\/summary$/);
    if (match) {
        return {kind: 'summary', id: Number(match[1])};
    }
    return {kind: 'notFound'};
}

function onRouteChange() {
    const view = parseRoute();
    if (view.kind !== state.view.kind || view.id !== state.view.id) {
        state.selectedShotId = view.id === state.view.id ? state.selectedShotId : null;
        state.closedScenes.clear();
    }
    state.view = view;
    state.data = null;
    document.querySelectorAll('[data-nav]').forEach(link =>
        link.classList.toggle('active', view.kind === 'movies'));
    refresh(true);
    app.focus({preventScroll: true});
    window.scrollTo(0, 0);
}

function loadData(view) {
    switch (view.kind) {
        case 'movies':
            return api.movies();
        case 'movie':
            return api.tree(view.id);
        case 'summary':
            return api.summary(view.id);
        default:
            return Promise.resolve(null);
    }
}

/** Loads the data of the current view and renders it; stale answers (the user navigated away) are dropped. */
async function refresh(showLoading = false) {
    const token = ++renderToken;
    const view = state.view;
    if (showLoading) {
        app.replaceChildren(el('p', {class: 'loading'}, 'Loading…'));
    }
    try {
        const data = await loadData(view);
        if (token !== renderToken) {
            return;
        }
        state.data = data;
        render();
    } catch (error) {
        if (token !== renderToken) {
            return;
        }
        app.replaceChildren(error.status === 404
            ? notFoundView('This movie does not exist. It may have been deleted.')
            : errorView(error.message));
    }
}

/** Renders the current view from state.data (no request). */
function render() {
    const {view, data} = state;
    let content;
    switch (view.kind) {
        case 'movies':
            content = moviesView(data);
            break;
        case 'movie':
            content = movieView(data);
            break;
        case 'summary':
            content = summaryView(data);
            break;
        default:
            content = notFoundView('This page does not exist.');
    }
    app.replaceChildren(content);
}

function notFoundView(message) {
    document.title = 'Not found · ShotBoard';
    return emptyState('Not found', message, el('a', {class: 'btn btn-primary', href: '#/movies'}, 'Back to movies'));
}

function errorView(message) {
    document.title = 'Error · ShotBoard';
    return emptyState('Something went wrong', message, button('Try again', () => refresh(true), 'btn btn-primary'));
}

/* ------------------------------------------------------------------ live updates (Observer on the server) */

let refreshTimer = null;

function scheduleRefresh() {
    clearTimeout(refreshTimer);
    refreshTimer = setTimeout(() => refresh(), 150); // one refresh for a burst of changes
}

function onStoryboardChange(change) {
    if (change.entityType === 'frame') {
        state.frameVersions.set(change.entityId, Date.now());
    }
    const view = state.view;
    if (view.kind === 'movies') {
        scheduleRefresh(); // titles and scene counts
    } else if ((view.kind === 'movie' || view.kind === 'summary') && change.movieId === view.id) {
        if (change.entityType === 'movie' && change.action === 'deleted') {
            toast('This movie has been deleted.', 'info');
            location.hash = '#/movies';
        } else {
            scheduleRefresh();
        }
    }
}

function connectLiveUpdates() {
    const status = document.getElementById('live-status');
    const setStatus = (live) => {
        status.textContent = live ? 'Live' : 'Reconnecting…';
        status.classList.toggle('is-live', live);
    };
    if (!('EventSource' in window)) {
        status.textContent = 'No live updates';
        return;
    }
    const events = new EventSource('/api/events');
    events.onopen = () => setStatus(true);
    events.onerror = () => setStatus(false); // the browser reconnects by itself
    events.onmessage = event => {
        try {
            onStoryboardChange(JSON.parse(event.data));
        } catch {
            // ignore malformed events
        }
    };
}

window.addEventListener('hashchange', onRouteChange);
connectLiveUpdates();
onRouteChange();
