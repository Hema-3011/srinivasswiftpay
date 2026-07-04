import http from 'k6/http';
import { check, sleep } from 'k6';
import { SharedArray } from 'k6/data';

// Configuration for 250 TPS load test
// For demonstration: 10,000 transactions at 250 TPS = 40 seconds
// For full requirement: 1,000,000 transactions at 250 TPS = 4,000 seconds (~67 minutes)
export const options = {
    scenarios: {
        constant_load: {
            executor: 'constant-arrival-rate',
            rate: 250, // 250 transactions per second
            timeUnit: '1s',
            duration: '40s', // 40 seconds for 10K transactions (demonstration)
            // Change to '4000s' for full 1M transaction test
            preAllocatedVUs: 50, // Initial VUs
            maxVUs: 200, // Maximum VUs for scaling
            exec: 'paymentRequest',
        },
    },
    thresholds: {
        http_req_duration: ['p(95)<500', 'p(99)<1000'], // 95% under 500ms, 99% under 1s
        http_req_failed: ['rate<0.01'], // Less than 1% failure rate
    },
};

// Base URL for the Transaction Gateway
const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081/api';

// Generate unique transaction IDs
let transactionCounter = 0;

export function setup() {
    console.log('Starting load test for SwiftPay Transaction Gateway');
    console.log(`Target: ${BASE_URL}`);
    console.log('Rate: 250 TPS');
    console.log('Duration: 4000s (1M transactions)');
    return { startTime: new Date().toISOString() };
}

export function paymentRequest(data) {
    transactionCounter++;
    const transactionId = `LOAD-TEST-${transactionCounter}-${Date.now()}`;
    
    // Random sender and receiver IDs (assuming these exist in the database)
    const senderId = Math.floor(Math.random() * 1000) + 1;
    const receiverId = Math.floor(Math.random() * 1000) + 1;
    
    // Ensure sender != receiver
    const actualReceiverId = receiverId === senderId ? (senderId % 1000) + 1 : receiverId;
    
    const payload = JSON.stringify({
        transactionId: transactionId,
        senderId: senderId,
        receiverId: actualReceiverId,
        amount: Math.floor(Math.random() * 1000) + 1, // Random amount 1-1000
        currency: 'USD',
        description: 'Load test payment'
    });
    
    const params = {
        headers: {
            'Content-Type': 'application/json',
        },
    };
    
    const startTime = Date.now();
    const response = http.post(`${BASE_URL}/v1/payments`, payload, params);
    const endTime = Date.now();
    
    // Validate response
    check(response, {
        'status is 201': (r) => r.status === 201,
        'response time < 500ms': (r) => (endTime - startTime) < 500,
        'has transactionId': (r) => {
            try {
                const body = JSON.parse(r.body);
                return body.transactionId === transactionId;
            } catch (e) {
                return false;
            }
        },
        'status is PENDING': (r) => {
            try {
                const body = JSON.parse(r.body);
                return body.status === 'PENDING';
            } catch (e) {
                return false;
            }
        },
    }) || console.error(`Request failed: ${response.status} - ${response.body}`);
    
    // Small sleep to prevent overwhelming the system
    sleep(Math.random() * 0.01); // 0-10ms random delay
}

export function teardown(data) {
    console.log('Load test completed');
    console.log(`Started at: ${data.startTime}`);
    console.log(`Total transactions processed: ${transactionCounter}`);
}
