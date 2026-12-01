import http from 'k6/http';
import { check, sleep } from 'k6';
const base = __ENV.BASE_URL || 'http://localhost:8080';
const email = __ENV.CLERK_EMAIL || 'vanthu@eoffice.com';
const password = __ENV.CLERK_PASSWORD || '123456';
const keyword = __ENV.KEYWORD || 'quyết định';
export const options = { vus: 1, iterations: 5, thresholds: {
  'http_req_duration{name:search}': ['p(95)<500'],
  http_req_failed: ['rate<0.01'], checks: ['rate==1'],
} };
export function setup() {
  const r = http.post(`${base}/api/auth/login`, JSON.stringify({email,password}), {headers:{'Content-Type':'application/json'}, tags:{name:'login'}});
  if (r.status !== 200 || !r.cookies.JSESSIONID || !r.cookies.JSESSIONID.length || r.json('email') !== email) throw new Error('Login failed; verify local test account and backend.');
  return {sid:r.cookies.JSESSIONID[0].value};
}
export default function (data) {
  const r = http.get(`${base}/api/incoming-documents?keyword=${encodeURIComponent(keyword)}&page=0&size=10`, {cookies:{JSESSIONID:{value:data.sid,replace:true}}, tags:{name:'search'}});
  let b = null; try { b = r.json(); } catch(e) {}
  check(r, {'search HTTP 200':x=>x.status===200, 'valid page with matching data':()=>!!b && Array.isArray(b.content) && b.content.length>0 && b.content.every(d=>[d.subject,d.codeNumber,d.codeNotation].some(v=>String(v||'').toLowerCase().includes(keyword.toLowerCase()))) });
  sleep(1);
}
export function teardown(data) { if(data && data.sid) http.post(`${base}/api/auth/logout`, null, {cookies:{JSESSIONID:{value:data.sid,replace:true}},tags:{name:'logout'}}); }
