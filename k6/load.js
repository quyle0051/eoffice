import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';
const BASE=__ENV.BASE_URL || 'http://localhost:3000/api';
const completed=new Counter('completed_transfers');
export const options={stages:[{duration:'20s',target:20},{duration:'1m',target:20},{duration:'10s',target:0}],thresholds:{'http_req_duration{name:confirm}':['p(95)<3000'],http_req_failed:['rate<0.01']}};
export function setup(){
  const reset=http.post(`${BASE}/test/reset`); if(reset.status!==200) throw Error('Reset failed');
  const login=http.post(`${BASE}/login`,JSON.stringify({username:'customer02',password:'MiniBank02'}),{headers:{'Content-Type':'application/json'}});
  if(login.status!==200 || !login.json('token')) throw Error('Login failed');
  return {token:login.json('token')};
}
export default function(data){
  const params={headers:{'Content-Type':'application/json',Authorization:`Bearer ${data.token}`}};
  const draft=http.post(`${BASE}/transfers`,JSON.stringify({fromAccount:'1000000002',bank:'MiniBank',toAccount:'1000000001',amount:1000,content:'W13 load'}),params);
  // Known W13-01: API returns 200 instead of 201. Continue to measure confirm latency.
  if(!check(draft,{'draft created':r=>(r.status===201||r.status===200)&&r.json('status')==='Draft'&&!!r.json('id')})){sleep(1);return;}
  const id=draft.json('id');
  const submit=http.post(`${BASE}/transfers/${id}/submit`,'{}',params);
  if(!check(submit,{'OTP sent':r=>r.status===200&&r.json('status')==='Waiting OTP'})){sleep(1);return;}
  const confirm=http.post(`${BASE}/transfers/${id}/confirm`,JSON.stringify({otp:'123456'}),{...params,tags:{name:'confirm'}});
  if(check(confirm,{'transfer completed':r=>r.status===200&&r.json('status')==='Completed'})) completed.add(1);
  sleep(1);
}
