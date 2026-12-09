import http from 'k6/http';
import {check,sleep} from 'k6';
import {Rate} from 'k6/metrics';
const base=__ENV.BASE_URL;
if(!base||(!__ENV.ALLOW_PRODUCTION && /(^|\.)kynetra\.in$/i.test(new URL(base).hostname))) throw Error('Provide an isolated staging BASE_URL; production requires explicit ALLOW_PRODUCTION.');
const vus=Number(__ENV.VUS||20);
const hit=new Rate('cdn_hit');
export const options={stages:[{duration:'1m',target:vus},{duration:'3m',target:vus},{duration:'1m',target:0}],thresholds:{http_req_duration:['p(95)<500'],http_req_failed:['rate<0.01'],checks:['rate>0.99'],cdn_hit:['rate>0.95']}};
const paths=['?kind=phd','?kind=project','?kind=central','?kind=state','?view=terms'];
export default function(){
 const r=http.get(base+'/api/public-notices'+paths[Math.floor(Math.random()*paths.length)],{tags:{name:'public_notices'}});
 hit.add(/HIT|STALE/i.test(r.headers['X-Vercel-Cache']||''));
 check(r,{'200':x=>x.status===200,'valid API':x=>{try{return x.json('version')===1}catch{return false}}});
 sleep(1+Math.random()*4);
}
