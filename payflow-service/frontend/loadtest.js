import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = 'http://localhost:8080/api/v1';

export const options = {
  vus: 500,
  duration: '60s'
};

// export const options = {
//   stages: [
//     { duration: '10s', target: 100 },
//     { duration: '10s', target: 250 },
//     { duration: '10s', target: 500 },
//     { duration: '30s', target: 500 }
//   ]
// };
//
// export default function () {
//   const res = http.get(`${BASE_URL}/wallets/09faf226-f997-4777-a037-8847337a5cc4/balance`, {
//     headers: { Authorization: `Bearer eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiI4MzYyMTUyNC1mNjFlLTRiYjUtYTQ5Ny00Yzc0NGNhNDJiYTIiLCJlbWFpbCI6ImFkaXR5YUBwYXlmbG93LmNvbSIsInJvbGUiOiJVU0VSIiwiaWF0IjoxNzg0ODI2MzE4LCJleHAiOjE3ODQ4Mjk5MTh9.UuCPtueEb27sYIDhwJcjaIXJqoVGbT1AMrjj1IKtdSQz40sSYQ6XtNvdWxeyY5H2Pd81qZQJzULK8IuxFjYgPQ` }
//   });
//
//   check(res, {
//     'status is 200': (r) => r.status === 200
//   });
//
//   sleep(1);
// }

export default function () {
  const res = http.get(`${BASE_URL}/wallets/09faf226-f997-4777-a037-8847337a5cc4/balance`, {
    headers: { Authorization: `Bearer eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiI4MzYyMTUyNC1mNjFlLTRiYjUtYTQ5Ny00Yzc0NGNhNDJiYTIiLCJlbWFpbCI6ImFkaXR5YUBwYXlmbG93LmNvbSIsInJvbGUiOiJVU0VSIiwiaWF0IjoxNzg0ODcxMDM1LCJleHAiOjE3ODQ4NzQ2MzV9.CEI8z1VWPdVDD8p8QbLznvDRIgayMpf6muaz3Kw9dLem4ScIk9cTUGhQHBKWLzq4yDu2_yW98vNcH-c7voUoCw` }
  });

  if (!res || res.status !== 200) {
    console.log(JSON.stringify({
      status: res?.status,
      error: res?.error,
      error_code: res?.error_code,
      duration: res?.timings?.duration,
    }));
  }

  check(res, { 'status is 200': (r) => r.status === 200 });
  sleep(1);
}
