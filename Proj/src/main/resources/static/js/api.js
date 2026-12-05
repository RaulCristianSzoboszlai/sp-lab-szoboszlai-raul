// Thin wrapper around fetch() for the ShotBoard REST API.
// Every function returns the parsed JSON (null for 204) or throws an ApiError with a readable message.

export class ApiError extends Error {
    constructor(message, status) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
    }
}

async function request(method, path, body) {
    const options = {method, headers: {Accept: 'application/json'}};
    if (body instanceof FormData) {
        options.body = body; // the browser sets the multipart boundary itself
    } else if (body !== undefined) {
        options.headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(body);
    }

    let response;
    try {
        response = await fetch(path, options);
    } catch {
        throw new ApiError('Cannot reach the ShotBoard server. Is it running?', 0);
    }

    const text = response.status === 204 ? '' : await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = null;
        }
    }
    if (!response.ok) {
        // the API answers {"error": "..."}; Spring's default errors also carry an "error" field
        const message = data && typeof data.error === 'string' && data.error
            ? data.error
            : `Request failed (${response.status})`;
        throw new ApiError(message, response.status);
    }
    return data;
}

export const api = {
    movies: () => request('GET', '/api/movies'),
    createMovie: movie => request('POST', '/api/movies', movie),
    updateMovie: (id, movie) => request('PUT', `/api/movies/${id}`, movie),
    deleteMovie: id => request('DELETE', `/api/movies/${id}`),
    tree: id => request('GET', `/api/movies/${id}/tree`),
    summary: id => request('GET', `/api/movies/${id}/summary`),

    createScene: (movieId, scene) => request('POST', `/api/movies/${movieId}/scenes`, scene),
    updateScene: (id, scene) => request('PUT', `/api/scenes/${id}`, scene),
    deleteScene: id => request('DELETE', `/api/scenes/${id}`),

    createShot: (sceneId, shot) => request('POST', `/api/scenes/${sceneId}/shots`, shot),
    updateShot: (id, shot) => request('PUT', `/api/shots/${id}`, shot),
    deleteShot: id => request('DELETE', `/api/shots/${id}`),

    uploadFrame: (shotId, file) => {
        const form = new FormData();
        form.append('file', file);
        return request('POST', `/api/shots/${shotId}/frame`, form);
    },
    deleteFrame: shotId => request('DELETE', `/api/shots/${shotId}/frame`),
};
