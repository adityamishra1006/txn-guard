import http from 'k6/http';
import { check } from 'k6';
import { SharedArray } from 'k6/data';

const users = new SharedArray('users', function () {
  return JSON.parse(open('./users.json')).users;
});

export const options = {
  vus: 10,
  duration: '5s',
};

export default function () {

  // Pick a random user
  const user = users[(__VU - 1) % users.length];

  const payload = JSON.stringify({
    walletId: user.walletId,
    amount: 1,
    currency: 'INR',
    source: 'UPI'
  });

  const res = http.post(
    'http://localhost:8080/api/v1/transactions/topup',
    payload,
    {
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${user.token}`,
        'Idempotency-Key': `${__VU}-${__ITER}-${Date.now()}`
      }
    }
  );

  check(res, {
    'status is 201': (r) => r.status === 201,
  });

  if (res.status !== 201) {
    console.log(`VU ${__VU} -> Wallet: ${user.walletId}`);
    console.log(`${res.status}: ${res.body}`);
  }
}
