/**
 * EFSS Unified Reverse Proxy Gateway (HTTP + WebSocket)
 * Exposes both Next.js Frontend (:3000) and Spring Boot Backend (:3001) on ONE port (:8080)
 * so a single public HTTPS tunnel (Cloudflare Tunnel / ngrok) works with zero CORS/Mixed-Content issues.
 *
 * Routing:
 *   /api/*, /ws/*, /actuator/*, /swagger-ui*  -> http://127.0.0.1:3001 (Spring Boot Backend)
 *   Everything else                           -> http://127.0.0.1:3000 (Next.js Frontend)
 */
import http from 'node:http';
import net from 'node:net';

const GATEWAY_PORT = Number(process.env.GATEWAY_PORT || 8080);
const FRONTEND_HOST = process.env.FRONTEND_HOST || '127.0.0.1';
const FRONTEND_PORT = Number(process.env.FRONTEND_PORT || 3000);
const BACKEND_HOST = process.env.BACKEND_HOST || '127.0.0.1';
const BACKEND_PORT = Number(process.env.BACKEND_PORT || 3001);

function isBackendPath(url = '/') {
    return (
        url.startsWith('/api/') ||
        url === '/api' ||
        url.startsWith('/ws/') ||
        url === '/ws' ||
        url.startsWith('/actuator/') ||
        url === '/actuator' ||
        url.startsWith('/swagger-ui')
    );
}

function getTarget(url) {
    return isBackendPath(url)
        ? { host: BACKEND_HOST, port: BACKEND_PORT }
        : { host: FRONTEND_HOST, port: FRONTEND_PORT };
}

function isSameOriginProxyRequest(clientReq) {
    const origin = clientReq.headers.origin;
    const host = clientReq.headers.host;
    if (!origin || !host) return false;
    try {
        const parsed = new URL(origin);
        return parsed.host.toLowerCase() === host.toLowerCase();
    } catch {
        return false;
    }
}

const server = http.createServer((clientReq, clientRes) => {
    const target = getTarget(clientReq.url);
    const sameOrigin = isSameOriginProxyRequest(clientReq);
    const headers = {
        ...clientReq.headers,
        host: `${target.host}:${target.port}`,
        'x-forwarded-host': clientReq.headers.host || '',
        'x-forwarded-proto': clientReq.headers['x-forwarded-proto'] || 'https',
        'x-forwarded-for': clientReq.headers['x-forwarded-for'] || clientReq.socket.remoteAddress || '',
    };
    // For legitimate same-origin requests arriving via the public reverse proxy,
    // strip Origin so upstream (Spring Boot / Next.js dev) does not misclassify them as cross-origin CORS (HTTP 403).
    if (sameOrigin) {
        delete headers.origin;
    }

    const proxyReq = http.request(
        {
            hostname: target.host,
            port: target.port,
            path: clientReq.url,
            method: clientReq.method,
            headers,
        },
        (proxyRes) => {
            clientRes.writeHead(proxyRes.statusCode || 502, proxyRes.headers);
            proxyRes.pipe(clientRes, { end: true });
        }
    );

    proxyReq.on('error', (err) => {
        if (!clientRes.headersSent) {
            clientRes.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' });
        }
        clientRes.end(
            JSON.stringify({
                statusCode: 502,
                error: 'Bad Gateway',
                message: `Upstream ${target.host}:${target.port} unavailable: ${err.message}`,
            })
        );
    });

    clientReq.pipe(proxyReq, { end: true });
});

// Raw TCP Upgrade forwarding for WebSocket (/ws/events -> Backend :3001, Next.js HMR -> Frontend :3000)
server.on('upgrade', (req, socket, head) => {
    const target = getTarget(req.url);
    const upstream = net.connect(target.port, target.host, () => {
        const rawHeaders = [`${req.method} ${req.url} HTTP/${req.httpVersion}`];
        for (let i = 0; i < req.rawHeaders.length; i += 2) {
            const name = req.rawHeaders[i];
            const val = req.rawHeaders[i + 1];
            if (name.toLowerCase() === 'host') {
                rawHeaders.push(`Host: ${target.host}:${target.port}`);
            } else {
                rawHeaders.push(`${name}: ${val}`);
            }
        }
        rawHeaders.push('', '');
        upstream.write(rawHeaders.join('\r\n'));
        if (head && head.length > 0) {
            upstream.write(head);
        }
        upstream.pipe(socket);
        socket.pipe(upstream);
    });

    upstream.on('error', () => {
        socket.destroy();
    });
    socket.on('error', () => {
        upstream.destroy();
    });
});

server.listen(GATEWAY_PORT, '0.0.0.0', () => {
    console.log(
        `[EFSS Gateway] Listening on http://127.0.0.1:${GATEWAY_PORT} ` +
            `(Frontend -> :${FRONTEND_PORT}, Backend /api & /ws -> :${BACKEND_PORT})`
    );
});
