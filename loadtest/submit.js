import http from 'k6/http';
import { check } from 'k6';

export const options = {
    scenarios: {
        submit: { executor: 'constant-vus', vus: 20, duration: '30s' },
    },
    thresholds: {
        http_req_failed: ['rate<0.01'],
        http_req_duration: ['p(95)<500'],
    },
};

export default function () {
    const base = __ENV.BASE_URL || 'http://localhost:8080';
    const res = http.post(
        `${base}/v1/jobs`,
        JSON.stringify({ queue: 'default', payload: { sleepMs: 0 } }),
        { headers: { 'Content-Type': 'application/json', 'X-API-Key': __ENV.KEY } }
    );
    check(res, { 'status is 201': (r) => r.status === 201 });
}