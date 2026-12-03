import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const USER_POOL_SIZE = 5;

const rateLimit429Count = new Counter('rate_limit_429_hits');
const workspaceErrors = new Rate('workspace_error_rate');

export const options = {
  teardownTimeout: '120s',
  scenarios: {
    workspace_load: {
      executor: 'ramping-vus',
      exec: 'workspaceFlow',
      startVUs: 0,
      stages: [
        { duration: '20s', target: 10 },
        { duration: '45s', target: 30 },
        { duration: '20s', target: 50 },
        { duration: '15s', target: 0 },
      ],
    },
    auth_rate_limit_check: {
      executor: 'shared-iterations',
      exec: 'verifyAuthRateLimiter',
      vus: 5,          
      iterations: 30,
      startTime: '10s',
    },
    health_probe: {
      executor: 'constant-arrival-rate',
      exec: 'checkHealth',
      rate: 2,
      timeUnit: '1s',
      duration: '1m30s',
      preAllocatedVUs: 4,
      maxVUs: 10,      
    },
  },
  thresholds: {
    workspace_error_rate: ['rate<0.01'],
    'http_req_duration{scenario:workspace_load}': ['p(95)<500', 'p(99)<1000'],
    'http_req_duration{scenario:health_probe}': ['p(95)<150'],
    rate_limit_429_hits: ['count>=5'],
  },
};

export function setup() {
    const tokens = [];
    const runId = Date.now();

    // Register 5 separate users (stays well below 20/min IP auth rate limit)
    for (let i = 1; i <= USER_POOL_SIZE; i++) {
        const email = `k6_user_${i}_${runId}@omnibusai.com`;
        const res = http.post(
            `${BASE_URL}/api/auth/register`,
            JSON.stringify({
                name: `Load User ${i}`,
                email,
                password: 'LoadTestPassword@123',
            }),
            {
                headers: {
                    'Content-Type': 'application/json',
                    'X-Forwarded-For': `10.10.0.${i}`,
                },
            }
        );

        const ok = check(res, { 'setup user registered (200)': (r) => r.status === 200 });
        if (!ok) {
            throw new Error(`Setup failed for ${email}: status=${res.status} body=${res.body}`);
        }
        tokens.push(res.json('token'));
    }

    return { tokens };
}

export function workspaceFlow(data) {
    const token = data.tokens[__VU % data.tokens.length];
    const headers = {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
        'X-Request-ID': `k6-${__VU}-${__ITER}`,
    };

    group('Dashboard & Analytics Reads', () => {
        const statsRes = http.get(`${BASE_URL}/api/dashboard/stats`, { headers });
        const statsOk = check(statsRes, {
            'stats 200': (r) => r.status === 200,
            'stats echoes X-Request-ID': (r) => r.headers['X-Request-Id'] === `k6-${__VU}-${__ITER}`,
        });
        workspaceErrors.add(!statsOk);

        const analyticsRes = http.get(`${BASE_URL}/api/analytics`, { headers });
        const analyticsOk = check(analyticsRes, {
            'analytics 200': (r) => r.status === 200,
            'analytics has 7-day chart': (r) => r.json('tokenData').length === 7,
        });
        workspaceErrors.add(!analyticsOk);

        const promptsRes = http.get(`${BASE_URL}/api/prompts`, { headers });
        workspaceErrors.add(!check(promptsRes, { 'prompts 200': (r) => r.status === 200 }));
    });

    group('Bookmark Create + Read + Delete Lifecycle', () => {
        const createRes = http.post(
            `${BASE_URL}/api/bookmarks`,
            JSON.stringify({
                title: `k6 Bookmark ${__VU}-${__ITER}`,
                url: 'https://spring.io/projects/spring-boot',
                description: 'Concurrent load test entry',
            }),
            { headers }
        );
        const created = check(createRes, { 'bookmark created 200': (r) => r.status === 200 });
        workspaceErrors.add(!created);

        if (created) {
            const id = createRes.json('id');
            const delRes = http.del(`${BASE_URL}/api/bookmarks/${id}`, null, { headers });
            workspaceErrors.add(!check(delRes, { 'bookmark deleted 204': (r) => r.status === 204 }));
        }
    });

    group('Document Create + Update + Delete Lifecycle', () => {
        const createDoc = http.post(
            `${BASE_URL}/api/documents`,
            JSON.stringify({
                title: `Spec ${__VU}-${__ITER}`,
                content: '# Load Test\nTesting JPA connection pooling.',
            }),
            { headers }
        );
        const docOk = check(createDoc, { 'doc created 200': (r) => r.status === 200 });
        workspaceErrors.add(!docOk);

        if (docOk) {
            const docId = createDoc.json('id');
            const updateDoc = http.post(
                `${BASE_URL}/api/documents`,
                JSON.stringify({
                    id: docId,
                    title: `Spec Updated ${__VU}-${__ITER}`,
                    content: '# Updated content',
                }),
                { headers }
            );
            workspaceErrors.add(!check(updateDoc, { 'doc updated 200': (r) => r.status === 200 }));

            const delDoc = http.del(`${BASE_URL}/api/documents/${docId}`, null, { headers });
            workspaceErrors.add(!check(delDoc, { 'doc deleted 204': (r) => r.status === 204 }));
        }
    });

    sleep(0.5);
}

export function verifyAuthRateLimiter() {
  const res = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ email: 'ratelimit_probe@omnibusai.com', password: 'WrongPassword123' }),
    {
      headers: {
        'Content-Type': 'application/json',
        'X-Forwarded-For': '203.0.113.99',
      },
      responseCallback: http.expectedStatuses(401, 429),
    }
  );

  if (res.status === 429) {
    rateLimit429Count.add(1);
    check(res, {
      '429 includes Retry-After header': (r) => Boolean(r.headers['Retry-After']),
    });
  }
}

export function checkHealth() {
    const res = http.get(`${BASE_URL}/actuator/health`);
    check(res, {
        'health 200 UP': (r) => r.status === 200 && r.json('status') === 'UP',
    });
}

export function teardown(data) {
  sleep(2); // Let queued @Async analytics writes finish before deleting test users
  for (const token of data.tokens) {
    http.del(`${BASE_URL}/api/user/account`, null, {
      headers: { Authorization: `Bearer ${token}` },
    });
  }
}